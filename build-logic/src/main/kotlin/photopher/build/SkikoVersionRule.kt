package photopher.build

import java.io.Serializable

/**
 * One request for a Skiko module on a resolved classpath: who asked, for which module, at which
 * version, and which version Gradle picked in the end. Serializable because it is a task input.
 */
data class SkikoRequest(
    val requestedBy: String,
    val module: String,
    val requestedVersion: String,
    val selectedVersion: String,
) : Serializable

/** Decides whether every Skiko request on a classpath is for the one pinned Skiko version. */
object SkikoVersionRule {
    /**
     * One line per request whose requested or selected version differs from [pinned]; empty means
     * the classpath is fine. An empty [requests] list fails too, because every edition draws with
     * Skiko, so "no Skiko module found" means the check is looking at the wrong classpath.
     */
    fun violations(requests: List<SkikoRequest>, pinned: String): List<String> {
        if (requests.isEmpty()) return listOf("No Skiko module was found on the runtime classpath (expected version $pinned).")
        return requests.filter { it.requestedVersion != pinned || it.selectedVersion != pinned }.map {
            "${it.requestedBy} → ${it.module}:${it.requestedVersion} (selected ${it.selectedVersion}), but the pinned version is $pinned"
        }
    }
}
