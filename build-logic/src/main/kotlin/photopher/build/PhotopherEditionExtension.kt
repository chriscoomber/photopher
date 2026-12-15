package photopher.build

import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.Property

/**
 * What differs between the two editions (`photopherEdition { ... }` in an edition's build file).
 * Everything else about packaging is the same and lives in the `photopher.edition` plugin.
 */
abstract class PhotopherEditionExtension {
    /** `standard` or `ai`. */
    abstract val edition: Property<String>

    /** The class holding the edition's `main`. */
    abstract val mainClass: Property<String>

    /** The name shown to the user: the installer, the Start menu entry and the install folder's name. */
    abstract val packageName: Property<String>

    /** Identifies the product across versions, so a new installer replaces an older one of the same edition. */
    abstract val upgradeUuid: Property<String>

    /** The Java heap limit, for example `1g`. */
    abstract val maxHeap: Property<String>

    /**
     * jpackage's install folder: one folder name (no path separator) directly under `%LOCALAPPDATA%` for a
     * per-user install. Required; checked by [InstallFolderName].
     */
    abstract val installFolder: Property<String>

    /** The Java runtime modules the app needs: the output of Compose's `suggestRuntimeModules`, written out. */
    abstract val runtimeModules: ListProperty<String>
}
