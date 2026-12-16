package photopher.build

/** The JVM options an edition runs with, taken from its settings in one place so no run task ever copies them. */
object EditionJvmArgs {
    /** The heap limit, native access for the foreign function calls, and no performance data file. */
    fun of(maxHeap: String): List<String> = listOf("-Xmx$maxHeap", "--enable-native-access=ALL-UNNAMED", "-XX:-UsePerfData")
}
