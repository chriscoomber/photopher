package photopher.build

/** Writes the text of `THIRD-PARTY-NOTICES.txt` that ships beside each edition. */
object ThirdPartyNotice {
    /** Lists the dependencies (name, version, licence, URL) and then the curated parts for [edition]. */
    fun render(dependencies: List<ReportedDependency>, parts: List<BundledPart>, edition: String): String = buildString {
        appendLine("Photopher uses the following third-party software.")
        appendLine()
        appendLine("Libraries")
        appendLine("---------")
        dependencies.sortedBy { it.module }.forEach { dependency ->
            appendLine("${dependency.module} ${dependency.version}")
            appendLine("  Licence: ${dependency.licenceNames.ifEmpty { listOf("not stated") }.joinToString("; ")}")
            dependency.licenceUrls.forEach { appendLine("  $it") }
        }
        appendLine()
        appendLine("Bundled parts")
        appendLine("-------------")
        parts.filter { edition in it.editions }.sortedBy { it.path }.forEach { part ->
            appendLine("${part.name}${part.version?.let { " $it" } ?: ""}")
            appendLine("  Licence: ${part.licence}")
            appendLine("  Source: ${part.source}")
        }
    }
}
