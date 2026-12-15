package photopher.app

import photopher.app.skeleton.StartProblem
import photopher.core.ports.AppDataLocation
import photopher.core.ports.AppDataRoot
import photopher.data.AppDirs
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path

/** What [AppBootstrap.locate] found. */
sealed interface BootstrapResult {
    /** Both folders were found; the app data folder now exists. */
    data class Located(val dirs: AppDirs) : BootstrapResult

    /** Start-up cannot go on; the window shows [problem]. */
    data class Failed(val problem: StartProblem) : BootstrapResult
}

/** Finds the app data folder and the bundled files, and makes the app data folder. */
object AppBootstrap {
    /**
     * Blocking (touches the file system); call off the UI thread. A failure becomes a [StartProblem]
     * that the window shows, never an exception.
     *
     * @param property reads a system property (production: [System.getProperty])
     * @param createDirectories makes the app data folder; injected so tests can make it fail
     */
    fun locate(
        location: AppDataLocation,
        property: (String) -> String?,
        createDirectories: (Path) -> Unit = { Files.createDirectories(it) },
    ): BootstrapResult {
        val appData = when (val root = location.root()) {
            is AppDataRoot.Found -> root.path
            is AppDataRoot.NotFound -> return BootstrapResult.Failed(StartProblem.AppDataNotFound(root.reason))
        }
        val dirs = AppDirs.of(appData, property) ?: return BootstrapResult.Failed(StartProblem.BundledFilesNotFound)
        try {
            createDirectories(dirs.appData)
        } catch (e: IOException) {
            return BootstrapResult.Failed(StartProblem.AppDataNotWritable(e.message ?: e::class.java.simpleName))
        } catch (e: SecurityException) {
            return BootstrapResult.Failed(StartProblem.AppDataNotWritable(e.message ?: e::class.java.simpleName))
        }
        return BootstrapResult.Located(dirs)
    }
}
