package photopher.build

import org.gradle.api.GradleException

/** Checks an edition's install folder name: jpackage's per-user installer takes one folder name only. */
object InstallFolderName {
    /**
     * Returns [name] when it is one non-blank folder name; otherwise throws a [GradleException].
     * Called by the edition plugin at configuration, so a bad name fails the build before any installer is made.
     */
    fun require(name: String): String {
        if (name.isBlank() || '\\' in name || '/' in name) {
            throw GradleException("installFolder must be one folder name with no path separator: '$name'")
        }
        return name
    }
}
