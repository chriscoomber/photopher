package photopher.tools.perfdata

import photopher.core.photo.Camera
import photopher.core.photo.ImageFormat
import photopher.core.photo.PixelSize
import photopher.platform.files.RawAttributeReader
import photopher.tools.perfdata.files.LibraryMarker
import photopher.tools.perfdata.files.ManifestEntry
import photopher.tools.perfdata.files.ManifestFile
import photopher.tools.perfdata.files.MarkerFile
import photopher.tools.perfdata.files.MarkerRead
import photopher.tools.perfdata.files.RoundRecord
import photopher.tools.perfdata.guard.FreeSpace
import photopher.tools.perfdata.guard.Refusal
import photopher.tools.perfdata.guard.SpaceEstimate
import photopher.tools.perfdata.guard.TargetGuard
import photopher.tools.perfdata.make.LibraryWriter
import photopher.tools.perfdata.make.HeicTemplate
import photopher.tools.perfdata.make.PictureMakers
import photopher.tools.perfdata.plan.FileKind
import photopher.tools.perfdata.plan.LibraryPlan
import photopher.tools.perfdata.plan.MutationPlan
import photopher.tools.perfdata.plan.MutationRound
import photopher.tools.perfdata.plan.PictureKind
import photopher.tools.perfdata.plan.PlannedFile
import java.nio.file.Files
import java.nio.file.Path

/** What to make: the target folder, how many files, which seed. */
data class LibraryRequest(val target: Path, val count: Int, val seed: Long)

/** A finished generated library. */
data class GeneratedLibrary(
    val target: Path,
    val libraryDir: Path,
    val runsDir: Path,
    val seed: Long,
    val count: Int,
    val generatorVersion: Int,
    val manifest: List<ManifestEntry>,
)

/** What [PerfLibraries.prepare] gave. */
sealed interface PrepareResult {
    /** [made] files written now; [restored] files put back from earlier mutation rounds. */
    data class Ready(val library: GeneratedLibrary, val made: Int, val restored: Int) : PrepareResult

    /** The target was refused and nothing was written. */
    data class Refused(val refusal: Refusal) : PrepareResult
}

/** An existing finished library, for mutating from the command line. */
sealed interface ExistingResult {
    /** The matching library. */
    data class Found(val library: GeneratedLibrary) : ExistingResult

    /** No marker, an unfinished library, or another version, seed or count; [reason] says which. */
    data class NotMatching(val reason: String) : ExistingResult

    /** The target was refused. */
    data class Refused(val refusal: Refusal) : ExistingResult
}

/**
 * Makes, reuses and restores generated libraries. Blocking; uses up to [parallelism] threads. Every file is a
 * pure function of its plan entry, so a file made now is identical to one made on an earlier run.
 */
class PerfLibraries(
    repoRoot: Path,
    attributes: RawAttributeReader,
    environment: (String) -> String?,
    private val parallelism: Int,
    private val log: (String) -> Unit,
    private val photoSize: PixelSize = PixelSize(4000, 3000),
    private val freeSpace: FreeSpace = FreeSpace.ON_DISK,
    private val heicBytes: () -> Long = { HeicTemplate.bytes().size.toLong() },
) {
    private val guard = TargetGuard(repoRoot, attributes, environment)

    /** The space the whole library of [request] needs, from the plan alone; nothing is written. */
    fun estimatedBytes(request: LibraryRequest): Long {
        val plan = LibraryPlan(request.seed, photoSize)
        return SpaceEstimate.bytesFor((0 until request.count).map(plan::file), photoSize, heicBytes())
    }

    /** Makes the library, or reuses (restoring and repairing) the one already there. */
    fun prepare(request: LibraryRequest): PrepareResult {
        guard.check(request.target)?.let { return PrepareResult.Refused(it) }
        val target = request.target.toAbsolutePath().normalize()
        val plan = LibraryPlan(request.seed, photoSize)
        val libraryDir = target.resolve(LIBRARY)
        val writer = LibraryWriter(libraryDir, PictureMakers(photoSize), parallelism)
        val marker = when (val read = MarkerFile.read(target)) {
            is MarkerRead.Unreadable -> return PrepareResult.Refused(Refusal.HoldsOtherFiles(listOf(MarkerFile.NAME)))
            is MarkerRead.Missing -> null
            is MarkerRead.Found -> read.marker
        }
        val sameLibrary = marker != null && marker.generatorVersion == LibraryPlan.GENERATOR_VERSION && marker.seed == request.seed && marker.count == request.count
        if (marker != null && !sameLibrary) deleteLibrary(target)
        if (sameLibrary && marker!!.finished) {
            Files.createDirectories(target.resolve(RUNS))
            return reuse(request, target, plan, writer, marker)
        }

        // Only the files still to be made need room. Nothing has been created yet, so a refusal leaves nothing behind.
        val missing = (0 until request.count).map(plan::file).filter { !Files.exists(libraryDir.resolve(it.relativePath)) }
        val needed = SpaceEstimate.bytesFor(missing, photoSize, heicBytes())
        val free = freeSpace.of(target)
        if (free < needed) return PrepareResult.Refused(Refusal.NotEnoughSpace(needed, free))
        Files.createDirectories(target.resolve(RUNS))
        Files.createDirectories(libraryDir)

        val unfinished = LibraryMarker(LibraryPlan.GENERATOR_VERSION, request.seed, request.count, finished = false, rounds = emptyList())
        MarkerFile.write(target, unfinished)
        log("Making ${missing.size} of ${request.count} files in $libraryDir")
        writer.write(missing, ::logProgress)
        val manifest = writeManifest(target, plan, request.count)
        MarkerFile.write(target, unfinished.copy(finished = true))
        return PrepareResult.Ready(library(target, plan, request.count, manifest), made = missing.size, restored = 0)
    }

    /** The finished library matching [request], without writing anything. */
    fun existing(request: LibraryRequest): ExistingResult {
        guard.check(request.target)?.let { return ExistingResult.Refused(it) }
        val target = request.target.toAbsolutePath().normalize()
        val marker = when (val read = MarkerFile.read(target)) {
            is MarkerRead.Missing -> return ExistingResult.NotMatching("There is no generated library in $target.")
            is MarkerRead.Unreadable -> return ExistingResult.NotMatching("The library marker in $target cannot be read.")
            is MarkerRead.Found -> read.marker
        }
        val reason = when {
            marker.generatorVersion != LibraryPlan.GENERATOR_VERSION -> "The library in $target was made by another version of the generator."
            marker.seed != request.seed -> "The library in $target was made with seed ${marker.seed}, not ${request.seed}."
            marker.count != request.count -> "The library in $target has ${marker.count} files, not ${request.count}."
            !marker.finished -> "The library in $target was not finished; run the generator without --mutate first."
            else -> null
        }
        if (reason != null) return ExistingResult.NotMatching(reason)
        val manifest = ManifestFile.read(target.resolve(ManifestFile.NAME))
            ?: return ExistingResult.NotMatching("The manifest in $target cannot be read; run the generator without --mutate first.")
        return ExistingResult.Found(library(target, LibraryPlan(request.seed, photoSize), request.count, manifest))
    }

    /** Bytes under the target folder (library and runs). */
    fun sizeOnDisk(library: GeneratedLibrary): Long =
        Files.walk(library.target).use { stream -> stream.filter { Files.isRegularFile(it) }.mapToLong { Files.size(it) }.sum() }

    private fun reuse(request: LibraryRequest, target: Path, plan: LibraryPlan, writer: LibraryWriter, marker: LibraryMarker): PrepareResult {
        // 1. Restore: every file an earlier round touched is made again from the plan, unconditionally.
        val earlier = mutableListOf<MutationRound>()
        for (record in marker.rounds) earlier += MutationPlan.round(plan, request.count, record.round, record.sharePercent, earlier.toList())
        val touched = earlier.flatMap { it.changed + it.replaced + it.deleted }.toSortedSet()
        writer.write(touched.map(plan::file))
        if (marker.rounds.isNotEmpty()) MarkerFile.write(target, marker.copy(rounds = emptyList()))

        // 2. Check: every other listed file must exist with its recorded size.
        val manifest = ManifestFile.read(target.resolve(ManifestFile.NAME))
        val libraryDir = target.resolve(LIBRARY)
        val repair = (0 until request.count).filter { it !in touched }.map(plan::file).filter { file ->
            val path = libraryDir.resolve(file.relativePath)
            val expected = manifest?.getOrNull(file.index)?.sizeBytes
            !Files.exists(path) || (expected != null && Files.size(path) != expected)
        }
        writer.write(repair)
        val finalManifest = if (manifest == null || repair.isNotEmpty() && manifest.size != request.count) writeManifest(target, plan, request.count) else manifest
        return PrepareResult.Ready(library(target, plan, request.count, finalManifest), made = repair.size, restored = touched.size)
    }

    private fun logProgress(done: Int) {
        if (done % LOG_EVERY == 0) log("Made $done files")
    }

    private fun library(target: Path, plan: LibraryPlan, count: Int, manifest: List<ManifestEntry>) =
        GeneratedLibrary(target, target.resolve(LIBRARY), target.resolve(RUNS), plan.seed, count, LibraryPlan.GENERATOR_VERSION, manifest)

    /** Writes the manifest from the plan and the sizes of the files on disk. */
    private fun writeManifest(target: Path, plan: LibraryPlan, count: Int): List<ManifestEntry> {
        val entries = (0 until count).map { entryOf(plan.file(it), Files.size(target.resolve(LIBRARY).resolve(plan.file(it).relativePath))) }
        ManifestFile.write(target.resolve(ManifestFile.NAME), entries)
        return entries
    }

    /** Deletes the library, manifest and marker; never the runs folder. */
    private fun deleteLibrary(target: Path) {
        val libraryDir = target.resolve(LIBRARY)
        if (Files.exists(libraryDir)) Files.walk(libraryDir).use { stream -> stream.sorted(Comparator.reverseOrder()).forEach { Files.delete(it) } }
        Files.deleteIfExists(target.resolve(ManifestFile.NAME))
        Files.deleteIfExists(target.resolve(MarkerFile.NAME))
    }

    internal companion object {
        const val LIBRARY = "library"
        const val RUNS = "runs"
        private const val LOG_EVERY = 500

        /** What the manifest records for a planned file whose bytes are [size] long. */
        fun entryOf(file: PlannedFile, size: Long) = ManifestEntry(
            file.relativePath, file.kind,
            when (file.picture) {
                PictureKind.HEIC_PHOTO -> ImageFormat.HEIC
                PictureKind.ICON_PNG, PictureKind.SCREENSHOT_PNG, PictureKind.GRAPHIC_PNG -> ImageFormat.PNG
                else -> ImageFormat.JPEG
            },
            file.details.takenAt, if (file.kind == FileKind.PHOTO) file.details.camera else Camera.NOT_RECORDED,
            file.details.orientation, file.details.gps, size, file.modifiedAtMillis,
        )
    }
}

/** Applies one mutation round to a finished library and records it in the marker. Blocking. */
class LibraryMutator(private val parallelism: Int, private val log: (String) -> Unit, private val photoSize: PixelSize = PixelSize(4000, 3000)) {
    /** Changes, replaces, deletes and restores files as the next round says; the manifest is left as it was. */
    fun mutate(library: GeneratedLibrary, sharePercent: Double): MutationSummary {
        val marker = (MarkerFile.read(library.target) as? MarkerRead.Found)?.marker ?: error("The library marker in ${library.target} cannot be read")
        val plan = LibraryPlan(library.seed, photoSize)
        val earlier = mutableListOf<MutationRound>()
        for (record in marker.rounds) earlier += MutationPlan.round(plan, library.count, record.round, record.sharePercent, earlier.toList())
        val round = marker.rounds.size + 1
        val decided = MutationPlan.round(plan, library.count, round, sharePercent, earlier)
        val writer = LibraryWriter(library.libraryDir, PictureMakers(photoSize), parallelism)
        log("Round $round: ${decided.changed.size} changed, ${decided.replaced.size} replaced, ${decided.deleted.size} deleted, ${decided.restored.size} put back")
        writer.write(decided.changed.map { MutationPlan.mutated(plan.file(it), round, replaced = false) })
        writer.write(decided.replaced.map { MutationPlan.mutated(plan.file(it), round, replaced = true) })
        decided.deleted.forEach { Files.deleteIfExists(library.libraryDir.resolve(plan.file(it).relativePath)) }
        writer.write(decided.restored.map(plan::file))
        MarkerFile.write(library.target, marker.copy(rounds = marker.rounds + RoundRecord(round, sharePercent)))
        return MutationSummary(round, decided.changed.size, decided.replaced.size, decided.deleted.size, decided.restored.size)
    }
}

/** What one mutation round did. */
data class MutationSummary(val round: Int, val changed: Int, val replaced: Int, val deleted: Int, val restored: Int)
