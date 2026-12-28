package photopher.data

import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths

/**
 * Where Photopher's own files are. Paths only; creates nothing.
 *
 * @property appData the per-user app data folder (catalog, previews and settings live here)
 * @property resources the app's bundled files folder (`natives`, `models`, `licences`)
 */
data class AppDirs(val appData: Path, val resources: Path) {
    val catalogFile: Path get() = appData.resolve("catalog.db")
    val previewFile: Path get() = appData.resolve("previews.db")
    val settingsFile: Path get() = appData.resolve("settings.json")
    val nativeDir: Path get() = resources.resolve("natives")
    val modelDir: Path get() = resources.resolve("models")

    companion object {
        private const val RESOURCES_PROPERTY = "compose.application.resources.dir"

        /** Reads `compose.application.resources.dir` through [property]; null when unset or not a folder. */
        fun of(appData: Path, property: (String) -> String?): AppDirs? {
            val resources = property(RESOURCES_PROPERTY)?.takeIf { it.isNotBlank() }?.let { Paths.get(it) }
            return resources?.takeIf { Files.isDirectory(it) }?.let { AppDirs(appData, it) }
        }
    }
}

/** Why an existing store file was replaced by an empty one on open. */
enum class Replacement { NONE, OTHER_GENERATION, OTHER_CATALOG }

/** The outcome of opening a store file (catalog or previews). */
sealed interface StoreOpenResult<out T> {
    /** [replacement] is NONE for a kept file and for a first creation. */
    data class Opened<out T>(val store: T, val replacement: Replacement) : StoreOpenResult<T>

    /** SQLITE_CORRUPT or SQLITE_NOTADB. The file is left as it is. */
    data class Damaged(val cause: Exception) : StoreOpenResult<Nothing>

    /** Any other failure to open or create the file. */
    data class Failed(val cause: Exception) : StoreOpenResult<Nothing>
}
