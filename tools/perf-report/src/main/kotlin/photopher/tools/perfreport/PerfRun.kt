package photopher.tools.perfreport

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.Codec
import org.jetbrains.skia.Data
import photopher.app.EditionContext
import photopher.app.EditionFeatures
import photopher.app.NativeLibraryPaths
import photopher.app.ProductionDispatchers
import photopher.app.ProductionOpeners
import photopher.app.RootParts
import photopher.app.RootPartsResult
import photopher.app.ScanAssembly
import photopher.app.ScanWiring
import photopher.core.photo.Fingerprint
import photopher.core.photo.ImageFormat
import photopher.core.photo.PhotoId
import photopher.core.place.DriveIdentity
import photopher.core.place.ImageLocation
import photopher.core.place.PathKeyPolicy
import photopher.core.place.PlaceList
import photopher.core.place.UnchangedPathKeys
import photopher.core.place.UpperCaseUtf16PathKeys
import photopher.core.ports.AnalyzerReadiness
import photopher.core.concurrency.AppDispatchers
import photopher.core.ports.DecodeResult
import photopher.core.files.FileResult
import photopher.core.ports.DriveDetails
import photopher.core.ports.DriveInfo
import photopher.core.ports.LockProgress
import photopher.core.ports.MetadataResult
import photopher.core.ports.SaveResult
import photopher.core.ports.StoredFile
import photopher.core.scan.ScanResult
import photopher.core.tracking.NameRules
import photopher.core.tracking.NewTrackedFolder
import photopher.core.ports.RenderResult
import photopher.core.ports.TargetSize
import photopher.data.AppDirs
import photopher.media.decode.PictureDecoder
import photopher.media.thumb.PreviewSpec
import photopher.platform.OsFamily
import photopher.platform.PlatformPorts
import photopher.platform.files.PlatformFiles
import photopher.platform.files.RawAttributeReader
import photopher.services.scan.PendingFile
import photopher.services.scan.PendingReason
import photopher.services.scan.ScanRoot
import photopher.services.scan.ScanScope
import photopher.tools.perfdata.ExistingResult
import photopher.tools.perfdata.GeneratedLibrary
import photopher.tools.perfdata.LibraryMutator
import photopher.tools.perfdata.LibraryRequest
import photopher.tools.perfdata.PerfLibraries
import photopher.tools.perfdata.PrepareResult
import photopher.tools.perfdata.files.ManifestEntry
import photopher.tools.perfdata.plan.FileKind
import photopher.tools.perfdata.plan.LibraryPlan
import photopher.tools.texture.PhotoTexture
import photopher.tools.twocores.ProcessAffinity
import photopher.tools.twocores.ProcessorName
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.concurrent.atomic.AtomicInteger
import kotlin.io.path.name

/** Why a run stopped before the end; the report still holds what was measured so far. */
private class Stopped(val reason: String) : Exception(reason)

/**
 * The harness's steps for one edition, in the order the design lists them. Everything it measures is the app's
 * own scan, wired the way the app wires it; nothing here is a copy of app logic. Blocking: [run] returns the
 * process exit code.
 */
internal class PerfRun(
    private val args: PerfArgs,
    private val edition: Edition,
    private val buildFeatures: (EditionContext) -> EditionFeatures,
    private val out: (String) -> Unit,
) {
    private val measurements = Measurements()
    private val meter = ProcessMeter()
    // Set from the real drive before any step runs; a value class cannot be lateinit.
    private var drive = DriveIdentity("not read yet")
    private val os = OsFamily.of(System.getProperty("os.name"))
    private val pathKeys: PathKeyPolicy = if (os == OsFamily.WINDOWS) UpperCaseUtf16PathKeys else UnchangedPathKeys
    private val attributes: RawAttributeReader = PlatformFiles.rawAttributeReader(os)

    private var header: List<String> = emptyList()
    private var qualityLines: List<String> = emptyList()
    private var routeLines: List<String> = emptyList()
    private var endLines: List<String> = emptyList()

    /** Runs the steps; 0 done, 2 invalid arguments or a refused target, 3 could not start or stopped. */
    fun run(): Int = runBlocking { runSteps() }

    private suspend fun runSteps(): Int {
        val repoRoot = Paths.get(requireNotNull(System.getProperty("photopher.repoRoot")) { "photopher.repoRoot is not set" })
        val parallelism = Runtime.getRuntime().availableProcessors()
        val libraries = PerfLibraries(repoRoot, attributes, System::getenv, parallelism, out)
        val request = LibraryRequest(args.library.target, args.library.count, args.library.seed)
        out("Estimated library size: about ${String.format(java.util.Locale.ROOT, "%.1f", libraries.estimatedBytes(request) / 1e9)} GB (the whole library, before any is reused).")
        val ready = when (val prepared = libraries.prepare(request)) {
            is PrepareResult.Refused -> { out("The target was refused: ${prepared.refusal}"); return 2 }
            is PrepareResult.Ready -> prepared
        }
        val library = ready.library
        val runFolder = library.runsDir.resolve("${LocalDateTime.now().format(RUN_STAMP)}-${edition.folderName}")
        val appData = Files.createDirectories(runFolder.resolve("appdata"))
        val dirs = AppDirs.of(appData, System::getProperty)
        if (dirs == null) { out("The edition's prepared files were not found"); return 3 }
        NativeLibraryPaths.configure(dirs.nativeDir)

        val dispatchers = ProductionDispatchers.create()
        val workers = ProductionDispatchers.workerCounts()
        val openers = ProductionOpeners(pathKeys, dispatchers)
        val firstParts = when (val opened = RootParts.open(dirs, openers)) {
            is RootPartsResult.Failed -> { out("Photopher could not start: ${opened.problem}"); return 3 }
            is RootPartsResult.Opened -> opened.parts
        }
        val features = buildFeatures(EditionContext(dirs, dispatchers))
        for (analyzer in features.analyzers) {
            val readiness = analyzer.prepare()
            if (readiness is AnalyzerReadiness.Unavailable) { out("The AI model could not be prepared: ${readiness.reason}"); firstParts.close(); return 3 }
        }
        // The library is tracked as a folder, with its real drive, so the scan runs as the app runs it.
        val drives = PlatformPorts.drives(os, dispatchers.io)
        val driveDetails = drives.driveAt(library.libraryDir)
        if (driveDetails == null) { out("The drive of the generated library could not be read"); firstParts.close(); return 3 }
        drive = driveDetails.identity
        val trackedId = when (val added = firstParts.catalog.addTrackedFolders(listOf(trackedLibrary(driveDetails, library)), completingWelcome = false)) {
            is SaveResult.Ok -> added.value.single()
            SaveResult.DiskFull -> { out("The disk is full: the library could not be recorded"); firstParts.close(); return 3 }
        }
        val files = CountingFiles(PlatformFiles.forOs(os, dispatchers.io, PlaceList(listOf(library.libraryDir), pathKeys)))
        var open = OpenStores(firstParts, ScanWiring.build(firstParts, files, drives, features, pathKeys, dispatchers, workers))
        val scope = ScanScope(listOf(ScanRoot(library.libraryDir, drive, trackedId)))

        val conditions = conditions(library, workers.cpu, workers.io)
        header = RunConditionsText.lines(conditions)
        header.forEach(out)

        var exit = 0
        try {
            val photos = library.manifest.filter { it.kind == FileKind.PHOTO }
            val firstScanMsPerFile: Double?
            if (args.preChecks) {
                firstScanMsPerFile = null
            } else {
                firstScanMsPerFile = firstScanSteps(library, open, scope, photos, files)
                // The stores are closed and opened again, so what follows starts cold; the new ones replace the old.
                open.parts.close()
                open = reopen(dirs, openers, files, drives, features, dispatchers)
                laterSteps(library, open, scope, dispatchers, photos, parallelism, runFolder, files)
            }
            val times = scaledDecodingTimes(open.parts)
            val averages = qualitySweep(library, open.assembly)
            qualityLines = ReportText.qualityLines(averages, PreviewSpec.JPEG_QUALITY)
            routeLines = JpegRouteSection.lines(times, PictureDecoder.SCALED_JPEG_OFFERED, PictureDecoder.SCALED_JPEG_IN_USE, firstScanMsPerFile, wallTarget())
            endLines = ReportText.endLines(library.target, libraries.sizeOnDisk(library), conditions.antivirus, conditions.libraryNotIndexed)
        } catch (stopped: Stopped) {
            out("The disk is full: the run stopped at ${stopped.reason}")
            exit = 3
        } finally {
            // Whichever stores are current: the first ones, or the reopened ones when a step failed after that.
            open.parts.close()
            features.analyzers.forEach { it.close() }
        }
        val file = ReportFile.write(runFolder, ReportText.assemble(header, measurements.lines, qualityLines, routeLines, endLines))
        // The header was printed at the start; every later line is wrapped on its own, so the rest is assembled without it.
        ReportText.assemble(emptyList(), measurements.lines, qualityLines, routeLines, endLines).forEach(out)
        out("")
        out("Report saved to $file")
        return exit
    }

    /** The open stores and the scan wired over them. */
    private class OpenStores(val parts: RootParts, val assembly: ScanAssembly)

    private fun reopen(
        dirs: AppDirs, openers: ProductionOpeners, files: photopher.core.ports.FileSystemPort, drives: DriveInfo,
        features: EditionFeatures, dispatchers: AppDispatchers,
    ): OpenStores {
        val opened = (RootParts.open(dirs, openers) as? RootPartsResult.Opened)?.parts ?: throw IllegalStateException("The stores could not be opened again")
        return OpenStores(opened, ScanWiring.build(opened, files, drives, features, pathKeys, dispatchers, ProductionDispatchers.workerCounts()))
    }

    /** The generated library as the one tracked folder the harness scans. */
    private fun trackedLibrary(driveDetails: DriveDetails, library: GeneratedLibrary) = NewTrackedFolder(
        drive = driveDetails, path = library.libraryDir.toString(), name = LIBRARY_NAME, nameKey = NameRules.nameKey(LIBRARY_NAME),
        reachedByOuter = false, addedAtMillis = System.currentTimeMillis(),
    )

    private fun wallTarget() = if (edition == Edition.STANDARD) 144.0 else 288.0

    private fun conditions(library: GeneratedLibrary, cpuWorkers: Int, ioWorkers: Int): RunConditions {
        val readings = MachineReadings(attributes)
        val mask = System.getProperty("photopher.twoCores.mask")?.takeIf { it.isNotBlank() }
        return RunConditions(
            edition = edition,
            logicalProcessorsSeen = Runtime.getRuntime().availableProcessors(),
            affinityProcessors = ProcessAffinity.currentProcessorCount(),
            launcherMask = mask,
            cpuWorkers = cpuWorkers,
            ioWorkers = ioWorkers,
            heapLimitBytes = Runtime.getRuntime().maxMemory(),
            javaVersion = System.getProperty("java.version"),
            processorName = System.getProperty("photopher.twoCores.processorName")?.takeIf { it.isNotBlank() } ?: ProcessorName.read(),
            seed = library.seed,
            count = library.count,
            generatorVersion = library.generatorVersion,
            scaledJpegOffered = PictureDecoder.SCALED_JPEG_OFFERED,
            scaledJpegUsed = PictureDecoder.SCALED_JPEG_IN_USE,
            libraryNotIndexed = readings.notIndexed(library.libraryDir),
            antivirus = readings.antivirus(library.target),
            preChecks = args.preChecks,
        )
    }

    private fun pending(library: GeneratedLibrary, entry: ManifestEntry): PendingFile {
        val path = library.libraryDir.resolve(entry.relativePath)
        return PendingFile(path, ImageLocation(drive, path.parent.toString(), path.name), Fingerprint(entry.sizeBytes, entry.modifiedAtMillis), PendingReason.NEW)
    }

    /** One scan through the scanner, as the app runs it: how it ended, what it cost, the files it found and the files it read. */
    private class ScanRun(val finished: ScanResult.Finished, val metered: Metered, val found: Int, val read: Int)

    private suspend fun scan(assembly: ScanAssembly, scope: ScanScope, files: CountingFiles, step: String): ScanRun {
        val readsBefore = files.reads
        val found = AtomicInteger()
        // The progress total is every file the walk found, changed or not.
        val progress = LockProgress { _, total -> found.set(total) }
        val (result, metered) = meter.measure { assembly.scanner.reconcile(scope, progress) }
        val finished = when (result) {
            is ScanResult.Finished -> result
            ScanResult.StoppedDiskFull -> throw Stopped(step)
        }
        return ScanRun(finished, metered, found.get(), files.reads - readsBefore)
    }

    /** Steps 6 to 9, on the first stores. Returns the first scan's wall time per file. */
    private suspend fun firstScanSteps(library: GeneratedLibrary, open: OpenStores, scope: ScanScope, photos: List<ManifestEntry>, files: CountingFiles): Double {
        val assembly = open.assembly
        val parts = open.parts
        val count = library.count
        val standard = edition == Edition.STANDARD
        val note = Scaling.workedOutNote(count)

        // 6. Walk alone.
        val (walk, walkMeter) = meter.measure { assembly.pipeline.walkOnly(scope) }
        measurements.plain("Walk alone, ${walk.found} files listed", walkMeter.wallMs, "ms")
        measurements.plain("Walk alone, total scaled to 50,000", Scaling.toFiftyThousand(walkMeter.wallMs, count) / 1000, "s", 1)

        // 7. First scan.
        val firstScan = scan(assembly, scope, files, "the first scan")
        val first = firstScan.metered
        val processed = maxOf(1, firstScan.read)
        val wallPerFile = first.wallMs / processed
        val verdicts = storedOf(library.manifest, parts, library).mapValues { (_, stored) -> stored.verdict }
        measurements.text("First scan: ${firstScan.found} files found, ${firstScan.read} read, ${firstScan.finished.newPhotos} new photos, ${firstScan.finished.skippedItems} skipped")
        measurements.text(FilterCheck.line(library.manifest) { verdicts[it] })
        measurements.againstBoth("First scan, wall time per file", wallPerFile, "ms", wallTarget(), if (standard) Estimate.about(80.0) else Estimate.range(115.0, 135.0), 1)
        measurements.againstEstimate("First scan, process CPU per file", first.cpuMs / processed, "ms", if (standard) Estimate.about(185.0) else Estimate.range(265.0, 310.0), 1)
        measurements.againstTarget(
            "First scan, total scaled to 50,000", Scaling.toFiftyThousand(first.wallMs, count) / 1000, "s", if (standard) 7200.0 else 14400.0, note = note,
        )
        measurements.againstTarget("Peak heap", first.peakHeapBytes / MB, "MB", Runtime.getRuntime().maxMemory() / MB)
        measurements.plain("Peak committed memory", first.peakCommittedBytes / MB, "MB")

        // 8. Processors alone, per format.
        for ((format, label, estimate) in listOf(
            Triple(ImageFormat.JPEG, "JPEG", if (standard) Estimate.about(150.0) else Estimate.range(230.0, 275.0)),
            Triple(ImageFormat.HEIC, "HEIC", if (standard) Estimate.about(500.0) else Estimate.range(580.0, 625.0)),
        )) {
            val sample = Samples.ofFormat(library.manifest, format).map { pending(library, it) }
            if (sample.isEmpty()) continue
            val (summary, metered) = meter.measure { assembly.pipeline.processOnly(sample) }
            measurements.againstEstimate("$label processors alone, CPU per photo", metered.cpuMs / sample.size, "ms", estimate, 1)
            measurements.plain("$label processors alone, wall time per photo", metered.wallMs / sample.size, "ms", 1)
            measurements.text("$label routes: ${summary.routes.entries.joinToString(", ") { "${it.key} ${it.value}" }.ifEmpty { "none" }}")
        }

        // 9. Average stored preview.
        val ids = idsOf(photos, parts, library)
        val sizes = ids.values.mapNotNull { id -> parts.previews.get(id)?.jpeg?.size }
        if (sizes.isNotEmpty()) measurements.againstTarget("Average stored preview", sizes.average(), "bytes", 19_000.0)

        return wallPerFile
    }

    /** Steps 10 to 15, on stores opened again. */
    private suspend fun laterSteps(
        library: GeneratedLibrary, open: OpenStores, scope: ScanScope, dispatchers: AppDispatchers,
        photos: List<ManifestEntry>, parallelism: Int, runFolder: Path, files: CountingFiles,
    ) {
        val newParts = open.parts
        val count = library.count
        val note = Scaling.workedOutNote(count)
        // 10. Previews screenful, cold (stores just opened) then warm.
        val screenful = Samples.screenful(library.manifest)
        val screenIds = idsOf(screenful, newParts, library)
        val cold = timeScreenful(screenful, screenIds, newParts, dispatchers)
        val warm = timeScreenful(screenful, screenIds, newParts, dispatchers)
        measurements.againstBoth("Previews screenful, cold (${screenful.size} previews)", cold, "ms", 5000.0, Estimate.under(100.0), 1)
        measurements.againstBoth("Previews screenful, warm", warm, "ms", 5000.0, Estimate.under(100.0), 1)

        // 11. Startup safety work.
        val check = measureSuspend { newParts.catalog.quickCheck() }
        val compactFile = runFolder.resolve("compact-copy.db")
        val copy = measureSuspend { newParts.catalog.compactCopy(compactFile) }
        measurements.againstEstimate("Start-up check plus compact copy", check + copy, "ms", Estimate.under(1000.0), 1)
        measurements.plain("Compact copy size", (if (Files.exists(compactFile)) Files.size(compactFile) else 0L) / MB, "MB", 1)

        // 12. Rescan with no changes.
        val rescan = scan(open.assembly, scope, files, "the rescan with no changes")
        measurements.againstBoth(
            "Rescan with no changes, total scaled to 50,000", Scaling.toFiftyThousand(rescan.metered.wallMs, count) / 1000, "s", 300.0, Estimate.range(15.0, 45.0), 1, note,
        )
        measurements.text("Rescan with no changes: ${rescan.found} files found, ${rescan.read} read again")

        // 13. Change 1% of the files.
        val summary = LibraryMutator(parallelism, out).mutate(library, 1.0)
        measurements.text("Changed for the next rescan: ${summary.changed} changed, ${summary.replaced} replaced, ${summary.deleted} deleted, ${summary.restored} put back")

        // 14. Rescan after the changes.
        val changed = scan(open.assembly, scope, files, "the rescan after changes")
        val read = changed.read
        val extra = 0.1 * read * (50_000.0 / count)
        measurements.againstBoth(
            "Rescan after changes, total scaled to 50,000", Scaling.toFiftyThousand(changed.metered.wallMs, count) / 1000, "s", 300.0,
            Estimate.range(15.0 + extra, 45.0 + extra), 1, note,
        )
        measurements.text(
            "Rescan after changes: ${changed.found} files found, $read read again, ${changed.finished.newPhotos} new photos, " +
                "${changed.finished.replaced} replaced, ${changed.finished.madeMissing} marked missing",
        )

        // 15. Photo open.
        for ((format, label, estimate) in listOf(
            Triple(ImageFormat.JPEG, "JPEG", Estimate.under(500.0)),
            Triple(ImageFormat.HEIC, "HEIC", Estimate.under(1500.0)),
        )) {
            val entry = photos.firstOrNull { it.format == format } ?: continue
            val timings = (0 until 6).map { openPhoto(library.libraryDir.resolve(entry.relativePath), open.assembly) }
            measurements.againstBoth("Photo open $label, cold", timings.first(), "ms", 10_000.0, estimate, 1)
            measurements.plain("Photo open $label, median of the next five", timings.drop(1).sorted()[2], "ms", 1)
        }
    }

    private suspend fun idsOf(entries: List<ManifestEntry>, parts: RootParts, library: GeneratedLibrary): Map<ManifestEntry, PhotoId> =
        storedOf(entries, parts, library).mapValues { (_, stored) -> stored.id }

    /** What the catalog holds for each of [entries]; those it has no row for are left out. */
    private suspend fun storedOf(entries: List<ManifestEntry>, parts: RootParts, library: GeneratedLibrary): Map<ManifestEntry, StoredFile> {
        val result = mutableMapOf<ManifestEntry, StoredFile>()
        for ((folder, group) in entries.groupBy { library.libraryDir.resolve(it.relativePath).parent.toString() }) {
            val stored = parts.catalog.storedFilesIn(drive, folder).associateBy { it.nameKey }
            for (entry in group) {
                stored[pathKeys.keyOf(Paths.get(entry.relativePath).name)]?.let { result[entry] = it }
            }
        }
        return result
    }

    /** One pass over the screenful: each preview fetched and decoded to pixels, one after another on the IO context. */
    private suspend fun timeScreenful(entries: List<ManifestEntry>, ids: Map<ManifestEntry, PhotoId>, parts: RootParts, dispatchers: AppDispatchers): Double {
        val start = System.nanoTime()
        withContext(dispatchers.io) {
            for (entry in entries) {
                val preview = ids[entry]?.let { parts.previews.get(it) } ?: continue
                Codec.makeFromData(Data.makeFromBytes(preview.jpeg)).use { codec ->
                    Bitmap().use { bitmap ->
                        bitmap.allocPixels(codec.imageInfo)
                        codec.readPixels(bitmap)
                    }
                }
            }
        }
        return (System.nanoTime() - start) / 1e6
    }

    private suspend fun <T> measureSuspend(block: suspend () -> T): Double {
        val start = System.nanoTime()
        block()
        return (System.nanoTime() - start) / 1e6
    }

    private suspend fun openPhoto(path: Path, assembly: ScanAssembly): Double = measureSuspend {
        val bytes = (assembly.files.read(path) as? FileResult.Ok)?.value ?: error("Could not read $path")
        val details = (assembly.metadata.read(bytes) as MetadataResult.Read).details
        check(assembly.decoder.decode(bytes, details.orientation, TargetSize.FitWithin(1920, 1080)) is DecodeResult.Decoded) { "Could not decode $path" }
    }

    /** Step 16: median decode times of a 12 MP and a 48 MP JPEG, full and (when offered) scaled. */
    private suspend fun scaledDecodingTimes(parts: RootParts): DecodeTimes {
        fun jpeg(width: Int, height: Int, seed: Long) = PhotoTexture.draw(width, height, seed).use { it.encodeToData(org.jetbrains.skia.EncodedImageFormat.JPEG, 90)!!.bytes }
        val twelve = jpeg(4000, 3000, 1)
        val fortyEight = jpeg(8000, 6000, 2)
        val full = PictureDecoder(parts.heic, Dispatchers.Default, scaledJpeg = false)
        val scaled = if (PictureDecoder.SCALED_JPEG_OFFERED) PictureDecoder(parts.heic, Dispatchers.Default, scaledJpeg = true) else null

        suspend fun median(decoder: PictureDecoder, bytes: ByteArray): Double {
            val target = TargetSize.Cover(PreviewSpec.EDGE_PX)
            decoder.decode(bytes, photopher.core.photo.Orientation.NORMAL, target)
            return (0 until 5).map { measureSuspend { decoder.decode(bytes, photopher.core.photo.Orientation.NORMAL, target) } }.sorted()[2]
        }
        return DecodeTimes(median(full, twelve), median(full, fortyEight), scaled?.let { median(it, twelve) }, scaled?.let { median(it, fortyEight) })
    }

    /** Step 17: mean preview size at each quality from 70 to 95 over the sample. */
    private suspend fun qualitySweep(library: GeneratedLibrary, assembly: ScanAssembly): Map<Int, Double> {
        val sample = Samples.forQualitySweep(library.manifest)
        val totals = (70..95).associateWith { 0L }.toMutableMap()
        var decoded = 0
        for (entry in sample) {
            val bytes = (assembly.files.read(library.libraryDir.resolve(entry.relativePath)) as? FileResult.Ok)?.value ?: continue
            val details = (assembly.metadata.read(bytes) as? MetadataResult.Read)?.details ?: continue
            val picture = (assembly.decoder.decode(bytes, details.orientation, TargetSize.Cover(PreviewSpec.EDGE_PX)) as? DecodeResult.Decoded)?.picture ?: continue
            decoded++
            for (quality in 70..95) {
                val rendered = assembly.previewMaker.renderAtQuality(picture, quality) as? RenderResult.Rendered ?: continue
                totals[quality] = totals.getValue(quality) + rendered.jpeg.size
            }
        }
        return totals.mapValues { if (decoded == 0) 0.0 else it.value.toDouble() / decoded }
    }

    private companion object {
        val RUN_STAMP: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")
        const val MB = 1024.0 * 1024.0
        const val LIBRARY_NAME = "Generated library"
    }
}
