package photopher.build

/** One runtime dependency as gradle-license-report's JSON lists it. */
data class ReportedDependency(
    val module: String,
    val version: String,
    val licenceNames: List<String>,
    val licenceUrls: List<String>,
)

/** The one place that decides whether a dependency's licence is allowed (ADR 0003). */
object DependencyLicenceRule {
    /**
     * Each offending dependency as a readable line; empty means all pass.
     *
     * @param normalizer licence name or URL (as a POM writes it) to SPDX id
     * @param allowed the allowed SPDX ids
     *
     * A dependency passes when any of its licences normalises to an allowed id (dual licensing).
     * A name that already is an allowed SPDX id passes as it is.
     */
    fun violations(
        dependencies: List<ReportedDependency>,
        normalizer: Map<String, String>,
        allowed: Set<String>,
    ): List<String> {
        val lookup = normalizer.mapKeys { (key, _) -> simplify(key) }
        return dependencies.mapNotNull { dependency ->
            val texts = dependency.licenceNames + dependency.licenceUrls
            val ids = texts.map { lookup[simplify(it)] ?: it.trim() }
            val label = "${dependency.module}:${dependency.version}"
            when {
                texts.isEmpty() -> "$label has no licence."
                ids.none { it in allowed } ->
                    "$label has no allowed licence (found: ${texts.joinToString("; ")})."
                else -> null
            }
        }
    }

    // Case, surrounding spaces and the http/https difference never change which licence a text names.
    private fun simplify(text: String): String =
        text.trim().lowercase().removePrefix("https://").removePrefix("http://")
}
