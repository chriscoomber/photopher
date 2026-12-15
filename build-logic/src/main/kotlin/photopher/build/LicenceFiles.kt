package photopher.build

import groovy.json.JsonSlurper

/** Readers for the curated files under `licences/` and for the licence report. Pure: text in, values out. */
object LicenceFiles {
    /** Parses `bundled-parts.json`. */
    fun bundledParts(json: String): List<BundledPart> =
        asList(JsonSlurper().parseText(json)).map { entry ->
            val map = entry as Map<*, *>
            BundledPart(
                path = map["path"] as String,
                editions = asList(map["editions"]).map { it as String }.toSet(),
                name = map["name"] as String,
                version = map["version"] as String?,
                licence = map["licence"] as String,
                source = map["source"] as String,
                sha256 = map["sha256"] as String?,
            )
        }

    /** Parses `allowed-spdx.txt`: one id per line; blank lines and `#` comments are skipped. */
    fun allowedSpdx(text: String): Set<String> =
        text.lines().map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") }.toSet()

    /** Parses `licence-normalizer.json`: an object of licence name or URL to SPDX id. */
    fun normalizer(json: String): Map<String, String> =
        (JsonSlurper().parseText(json) as Map<*, *>).entries.associate { (k, v) -> k as String to v as String }

    /**
     * Parses gradle-license-report's JSON. Both the single-licence form (`moduleLicense`,
     * `moduleLicenseUrl`) and the list form (`moduleLicenses`) are read.
     */
    fun licenceReport(json: String): List<ReportedDependency> {
        val root = JsonSlurper().parseText(json) as Map<*, *>
        return asList(root["dependencies"]).map { entry ->
            val dependency = entry as Map<*, *>
            val names = mutableListOf<String>()
            val urls = mutableListOf<String>()
            fun add(name: Any?, url: Any?) {
                (name as String?)?.takeIf { it.isNotBlank() }?.let(names::add)
                (url as String?)?.takeIf { it.isNotBlank() }?.let(urls::add)
            }
            add(dependency["moduleLicense"], dependency["moduleLicenseUrl"])
            asList(dependency["moduleLicenses"]).forEach { add((it as Map<*, *>)["moduleLicense"], it["moduleLicenseUrl"]) }
            ReportedDependency(
                module = dependency["moduleName"] as String,
                version = (dependency["moduleVersion"] as String?) ?: "unknown",
                licenceNames = names.distinct(),
                licenceUrls = urls.distinct(),
            )
        }
    }

    private fun asList(value: Any?): List<*> = (value as List<*>?) ?: emptyList<Any?>()
}
