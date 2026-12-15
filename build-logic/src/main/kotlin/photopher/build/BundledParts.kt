package photopher.build

/**
 * One entry of `licences/bundled-parts.json`: a part that ships inside an edition without being a
 * Gradle dependency (a native library, the model, a sample image, the Java runtime).
 *
 * [path] is `natives/<file>`, `models/<file>`, `classpath:<resource path>` or `runtime`.
 */
data class BundledPart(
    val path: String,
    val editions: Set<String>,
    val name: String,
    val version: String?,
    val licence: String,
    val source: String,
    val sha256: String?,
)

/** Pure comparison rules over the curated list; the check tasks only read files and call these. */
object BundledPartsRules {
    /** Entries for [edition] whose licence is not in [allowed]. */
    fun disallowed(parts: List<BundledPart>, edition: String, allowed: Set<String>): List<BundledPart> =
        parts.filter { edition in it.editions && it.licence !in allowed }

    /** Bundled paths (natives/..., models/..., classpath:...) with no entry for [edition]. */
    fun unlisted(parts: List<BundledPart>, edition: String, bundled: Set<String>): Set<String> {
        val listed = parts.filter { edition in it.editions }.map { it.path }.toSet()
        return bundled - listed
    }

    /**
     * Each entry for [edition] with a `sha256` whose bundled file is missing or has another SHA-256, as a
     * readable line; empty means it passes. [actualSha256] maps a bundled path to its file's SHA-256.
     */
    fun checksumProblems(parts: List<BundledPart>, edition: String, actualSha256: Map<String, String>): List<String> =
        parts.filter { edition in it.editions && it.sha256 != null }.mapNotNull { part ->
            val actual = actualSha256[part.path]
            when {
                actual == null -> "${part.path} has a checksum but the file is not bundled."
                !actual.equals(part.sha256, ignoreCase = true) -> "${part.path} does not match its curated checksum."
                else -> null
            }
        }
}

/** What differs between two sets of file names. */
data class FileSetDifference(val missing: Set<String>, val extra: Set<String>) {
    val matches: Boolean get() = missing.isEmpty() && extra.isEmpty()
}

/** The native file set check: the shipped DLLs must be exactly the curated ones. */
object NativeFileSet {
    /** Exact, case-sensitive comparison. */
    fun compare(expected: Set<String>, actual: Set<String>): FileSetDifference =
        FileSetDifference(missing = expected - actual, extra = actual - expected)
}
