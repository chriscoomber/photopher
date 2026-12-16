package photopher.tools.perfreport

/** What the machine and the run were like: the report prints it so a figure is never read without its conditions. */
data class RunConditions(
    val edition: Edition,
    val logicalProcessorsSeen: Int,
    /** From the process's affinity; null when it could not be read. */
    val affinityProcessors: Int?,
    /** The launcher's mask (system property); null when not started by the launcher. */
    val launcherMask: String?,
    val cpuWorkers: Int,
    val ioWorkers: Int,
    val heapLimitBytes: Long,
    val javaVersion: String,
    val processorName: String?,
    val seed: Long,
    val count: Int,
    val generatorVersion: Int,
    val scaledJpegOffered: Boolean,
    val scaledJpegUsed: Boolean,
    /** Whether the library folder is left out of search indexing; null when unknown. */
    val libraryNotIndexed: Boolean?,
    val antivirus: AntivirusExclusion,
    /** True for the implementer's pre-checks, which run without the two-core limit on purpose. */
    val preChecks: Boolean = false,
)

/** The report's header lines. Pure. */
object RunConditionsText {
    private const val MOST_LOGICAL_PROCESSORS = 4

    /** True only when the launcher's mask is present, the affinity is known and at most 4, and at most 4 processors are seen. */
    fun limitedToTwoCores(conditions: RunConditions): Boolean =
        !conditions.launcherMask.isNullOrBlank() &&
            conditions.affinityProcessors != null && conditions.affinityProcessors <= MOST_LOGICAL_PROCESSORS &&
            conditions.logicalProcessorsSeen <= MOST_LOGICAL_PROCESSORS

    /** Warnings first, then the `Run conditions` section with one `label: value` line each. */
    fun lines(conditions: RunConditions): List<String> {
        val limited = limitedToTwoCores(conditions)
        val warnings = buildList {
            if (conditions.preChecks) add("Pre-checks, not limited to 2 cores: only the preview quality and the JPEG decoding route are measured.")
            else if (!limited) add("NOT LIMITED TO 2 CORES: these timings do not stand for the reference computer.")
            else if (conditions.affinityProcessors == 2) add("The chosen cores have no hyper-threading: 2 logical processors instead of the reference computer's 4.")
        }
        val scaling = when {
            !conditions.scaledJpegOffered -> "not offered"
            conditions.scaledJpegUsed -> "offered and used"
            else -> "offered, not used"
        }
        val indexed = when (conditions.libraryNotIndexed) {
            true -> "no"
            false -> "yes"
            null -> "unknown"
        }
        val antivirus = when (conditions.antivirus) {
            AntivirusExclusion.EXCLUDED -> "excluded"
            AntivirusExclusion.NOT_EXCLUDED -> "not excluded"
            AntivirusExclusion.UNKNOWN -> "unknown (reading the exclusion list needs administrator rights)"
        }
        val body = listOf(
            "Edition: ${conditions.edition.folderName}",
            "Logical processors seen: ${conditions.logicalProcessorsSeen}",
            "Logical processors in this process's affinity: ${conditions.affinityProcessors ?: "unknown"}",
            "Launcher mask: ${conditions.launcherMask ?: "none"}",
            "CPU workers: ${conditions.cpuWorkers}",
            "IO workers: ${conditions.ioWorkers}",
            "Heap limit: ${conditions.heapLimitBytes / (1024 * 1024)} MB",
            "Java version: ${conditions.javaVersion}",
            "Processor: ${conditions.processorName ?: "unknown"}",
            "Library seed: ${conditions.seed}",
            "File count: ${conditions.count}",
            "Generator version: ${conditions.generatorVersion}",
            "Scaled JPEG decoding: $scaling",
            "Library folder indexed: $indexed",
            "Antivirus real-time scanning of the target: $antivirus",
        )
        return warnings + listOf("", "Run conditions") + body
    }
}
