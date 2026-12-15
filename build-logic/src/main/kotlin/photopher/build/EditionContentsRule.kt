package photopher.build

/** The standard edition must contain nothing of the AI edition (no ONNX Runtime, no model). */
object EditionContentsRule {
    private const val ONNX_RUNTIME_GROUP = "com.microsoft.onnxruntime"
    private const val AI_PROJECT = ":ai"

    /**
     * Each violation as a readable line; empty means the edition is clean.
     *
     * @param projectPaths Gradle project paths on the runtime classpath
     * @param artifactGroups groups of the external artifacts on the runtime classpath
     * @param classpathFileNames names of the files on the runtime classpath (inside folders too)
     * @param bundledRelativePaths files under the bundled-files folder, relative to it, `/` separated
     */
    fun violations(
        projectPaths: Set<String>,
        artifactGroups: Set<String>,
        classpathFileNames: Set<String>,
        bundledRelativePaths: Set<String>,
    ): List<String> = buildList {
        if (AI_PROJECT in projectPaths) add("The runtime classpath contains project $AI_PROJECT.")
        if (ONNX_RUNTIME_GROUP in artifactGroups) add("The runtime classpath contains an artifact of group $ONNX_RUNTIME_GROUP.")
        classpathFileNames.filter { it.endsWith(".onnx") }.sorted()
            .forEach { add("The runtime classpath contains the model file $it.") }
        bundledRelativePaths.sorted().forEach { path ->
            val segments = path.split('/')
            val name = segments.last()
            when {
                segments.dropLast(1).contains("models") -> add("The bundled files contain a models folder entry: $path.")
                name.endsWith(".onnx") -> add("The bundled files contain the model file $path.")
                name.startsWith("onnxruntime") -> add("The bundled files contain the ONNX Runtime file $path.")
            }
        }
    }
}
