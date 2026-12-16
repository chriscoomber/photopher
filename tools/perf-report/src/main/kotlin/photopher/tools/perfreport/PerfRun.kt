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
import photopher.core.files.EntryKind
import photopher.core.photo.Fingerprint
import photopher.core.photo.ImageFormat
import photopher.core.photo.PhotoId
import photopher.core.place.DriveIdentity
import photopher.core.place.ImageLocation
import photopher.core.place.PathKeyPolicy
import photopher.core.place.UnchangedPathKeys
import photopher.core.place.UpperCaseUtf16PathKeys
import photopher.core.ports.AnalyzerReadiness
import photopher.core.concurrency.AppDispatchers
import photopher.core.ports.DecodeResult
import photopher.core.files.FileResult
import photopher.core.ports.MetadataResult
import photopher.core.ports.RenderResult
import photopher.core.ports.TargetSize
import photopher.data.AppDirs
import photopher.media.decode.PictureDecoder
import photopher.media.thumb.PreviewSpec
import photopher.platform.OsFamily
import photopher.platform.files.PlatformFiles
import photopher.platform.files.RawAttributeReader
import photopher.services.scan.PendingFile
import photopher.services.scan.PendingReason
import photopher.services.scan.PipelineResult
import photopher.services.scan.PipelineSummary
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
    private val drive = DriveIdentity("generated-library")
    private val os = OsFamily.of(System.getProperty("os.name"))
    private val pathKeys: PathKeyPolicy = if (os == OsFamily.WINDOWS) UpperCaseUtf16PathKeys else UnchangedPathKeys
    private val attributes: RawAttributeReader = PlatformFiles.rawAttributeReader(os)

    private var header: List<String> = emptyList()
    private var qualityLines: List<String> = emptyList()
    private var routeLines: List<String> = emptyList()
    private var endLines: List<String> = emptyList()

    /** Runs the steps; 0 done, 2 invalid arguments or a refused target, 3 could not start or stopped. */
    fun run(): Int = runBlocking(Dispatchers.Default) { runSteps() }

    private suspend fun runSteps(): Int {
        val repoRoot = Paths.get(requireNotNull(System.getProperty("photopher.repoRoot")) { "photopher.repoRoot is not set" })
        val parallelism = Runtime.getRuntime().availableProcessors()
        val libraries = PerfLibraries(repoRoot, attributes, System::getenv, parallelism, out)
        val request = LibraryRequest(args.library.target, args.library.count, args.library.seed)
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
        var parts = when (val opened = RootParts.open(dirs, openers)) {
            is RootPartsResult.Failed -> { out("Photopher could not start: ${opened.problem}"); return 3 }
            is RootPartsResult.Opened -> opened.parts
        }
        val features = buildFeatures(EditionContext(dirs, dispatchers))
        for (analyzer in features.analyzers) {
            val readiness = analyzer.prepare()
            if (readiness is AnalyzerReadiness.Unavailable) { out("The AI model could not be prepared: ${readiness.reason}"); parts.close(); return 3 }
        }
        val files = PlatformFiles.forOs(os, dispatchers.io)
        var assembly = ScanWiring.build(parts, files, features, pathKeys, dispatchers, workers)
        val scope = ScanScope(listOf(ScanRoot(library.libraryDir, drive)))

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
                firstScanMsPerFile = scanSteps(library, libraries, assembly, scope, dispatchers, photos, parallelism, runFolder, parts, features)
                // The screenful step reopens the stores, so the parts and assembly are taken from it.
                parts = reopened ?: parts
                assembly = reopenedAssembly ?: assembly
            }
            val times = scaledDecodingTimes(parts)
            val averages = qualitySweep(library, assembly, dispatchers)
            qualityLines = ReportText.qualityLines(averages, PreviewSpec.JPEG_QUALITY)
            routeLines = JpegRouteSection.lines(times, PictureDecoder.SCALED_JPEG_OFFERED, PictureDecoder.SCALED_JPEG_IN_USE, firstScanMsPerFile, wallTarget())
            endLines = ReportText.endLines(library.target, libraries.sizeOnDisk(library), conditions.antivirus, conditions.libraryNotIndexed)
        } catch (stopped: Stopped) {
            out("The disk is full: the run stopped at ${stopped.reason}")
            exit = 3
        } finally {
            parts.close()
            features.analyzers.forEach { it.close() }
        }
        val report = ReportText.assemble(header, measurements.lines, qualityLines, routeLines, endLines)
        val file = ReportFile.write(runFolder, report)
        report.drop(header.size).forEach(out)
        out("")
        out("Report saved to $file")
        return exit
    }

    private var reopened: RootParts? = null
    private var reopenedAssembly: ScanAssembly? = null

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

    private fun requireFinished(result: PipelineResult, step: String): PipelineSummary = when (result) {
        is PipelineResult.Finished -> result.summary
        is PipelineResult.StoppedDiskFull -> throw Stopped(step)
    }

    /** Steps 6 to 15. Returns the first scan's wall time per file. */
    private suspend fun scanSteps(
        library: GeneratedLibrary, libraries: PerfLibraries, assembly: ScanAssembly, scope: ScanScope, dispatchers: AppDispatchers,
        photos: List<ManifestEntry>, parallelism: Int, runFolder: Path, parts: RootParts, features: EditionFeatures,
    ): Double {
        val count = library.count
        val standard = edition == Edition.STANDARD
        val note = Scaling.workedOutNote(count)

        // 6. Walk alone.
        val (walk, walkMeter) = meter.measure { assembly.pipeline.walkOnly(scope) }
        measurements.plain("Walk alone, ${walk.found} files listed", walkMeter.wallMs, "ms")
        measurements.plain("Walk alone, total scaled to 50,000", Scaling.toFiftyThousand(walkMeter.wallMs, count) / 1000, "s", 1)

        // 7. First scan.
        val (firstResult, first) = meter.measure { assembly.pipeline.run(scope) }
        val firstSummary = requireFinished(firstResult, "the first scan")
        val processed = maxOf(1, firstSummary.process.processed + firstSummary.process.damaged)
        val wallPerFile = first.wallMs / processed
        measurements.text("First scan: ${firstSummary.walk.found} files found, ${firstSummary.process.processed} processed, ${firstSummary.process.damaged} damaged, ${firstSummary.rowsWritten} rows and ${firstSummary.previewsWritten} previews written")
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

        // 10. Previews screenful, cold (stores reopened) then warm.
        parts.close()
        val newParts = (RootParts.open(AppDirs(runFolder.resolve("appdata"), appResources(parts)), ProductionOpeners(pathKeys, dispatchers)) as? RootPartsResult.Opened)?.parts
            ?: throw IllegalStateException("The stores could not be opened again")
        reopened = newParts
        reopenedAssembly = ScanWiring.build(newParts, assembly.files, features, pathKeys, dispatchers, ProductionDispatchers.workerCounts())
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
        val (rescanResult, rescan) = meter.measure { reopenedAssembly!!.pipeline.run(scope) }
        val rescanSummary = requireFinished(rescanResult, "the rescan with no changes")
        measurements.againstBoth(
            "Rescan with no changes, total scaled to 50,000", Scaling.toFiftyThousand(rescan.wallMs, count) / 1000, "s", 300.0, Estimate.range(15.0, 45.0), 1, note,
        )
        measurements.text("Rescan with no changes: ${rescanSummary.walk.unchanged} unchanged, ${rescanSummary.process.processed + rescanSummary.process.damaged} read again")

        // 13. Change 1% of the files.
        val summary = LibraryMutator(parallelism, out).mutate(library, 1.0)
        measurements.text("Changed for the next rescan: ${summary.changed} changed, ${summary.replaced} replaced, ${summary.deleted} deleted, ${summary.restored} put back")

        // 14. Rescan after the changes.
        val (changedResult, changed) = meter.measure { reopenedAssembly!!.pipeline.run(scope) }
        val changedSummary = requireFinished(changedResult, "the rescan after changes")
        val read = changedSummary.process.processed + changedSummary.process.damaged
        val extra = 0.1 * read * (50_000.0 / count)
        measurements.againstBoth(
            "Rescan after changes, total scaled to 50,000", Scaling.toFiftyThousand(changed.wallMs, count) / 1000, "s", 300.0,
            Estimate.range(15.0 + extra, 45.0 + extra), 1, note,
        )
        measurements.text("Rescan after changes: $read files read again, ${changedSummary.walk.unchanged} unchanged")

        // 15. Photo open.
        for ((format, label, estimate) in listOf(
            Triple(ImageFormat.JPEG, "JPEG", Estimate.under(500.0)),
            Triple(ImageFormat.HEIC, "HEIC", Estimate.under(1500.0)),
        )) {
            val entry = photos.firstOrNull { it.format == format } ?: continue
            val timings = (0 until 6).map { openPhoto(library.libraryDir.resolve(entry.relativePath), reopenedAssembly!!) }
            measurements.againstBoth("Photo open $label, cold", timings.first(), "ms", 10_000.0, estimate, 1)
            measurements.plain("Photo open $label, median of the next five", timings.drop(1).sorted()[2], "ms", 1)
        }
        return wallPerFile
    }

    private fun appResources(parts: RootParts): Path = Paths.get(System.getProperty("compose.application.resources.dir"))

    private suspend fun idsOf(entries: List<ManifestEntry>, parts: RootParts, library: GeneratedLibrary): Map<ManifestEntry, PhotoId> {
        val result = mutableMapOf<ManifestEntry, PhotoId>()
        for ((folder, group) in entries.groupBy { library.libraryDir.resolve(it.relativePath).parent.toString() }) {
            val stored = parts.catalog.storedFilesIn(drive, folder).associateBy { it.nameKey }
            for (entry in group) {
                stored[pathKeys.keyOf(Paths.get(entry.relativePath).name)]?.let { result[entry] = it.id }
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
    private suspend fun qualitySweep(library: GeneratedLibrary, assembly: ScanAssembly, dispatchers: AppDispatchers): Map<Int, Double> {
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
    }
}
