package photopher.platform.picker

import io.github.vinceglb.filekit.FileKit
import io.github.vinceglb.filekit.PlatformFile
import io.github.vinceglb.filekit.dialogs.FileKitDialogParent
import io.github.vinceglb.filekit.dialogs.FileKitDialogSettings
import io.github.vinceglb.filekit.dialogs.openDirectoryPicker
import io.github.vinceglb.filekit.path
import kotlinx.coroutines.CancellationException
import photopher.core.ports.FolderPicker
import java.awt.Window
import java.nio.file.InvalidPathException
import java.nio.file.Path

/**
 * The computer's own folder picker, through FileKit: on Windows the system's folder dialog, owned by
 * [window] so it is modal to it. FileKit runs the dialog on its own thread; this call only waits.
 *
 * The dialog gives a parsing name, which for a place that is not a folder on a drive (a library, "This PC") is not
 * a path: that gives null, as cancelling does. A failure of the picker itself (an `Exception` other than
 * cancellation, or a `LinkageError` such as JNA's native part not loading) is reported through [reportProblem] and
 * gives null, so the user is left where she was.
 *
 * @param window the window the picker belongs to; null while there is none (the picker then has no owner)
 * @param startIn the folder the picker opens in; null leaves it to the system, which remembers the last one
 */
class FileKitFolderPicker(
    private val window: () -> Window?,
    private val startIn: Path? = null,
    private val reportProblem: (String) -> Unit = { System.err.println(it) },
) : FolderPicker {
    override suspend fun pickFolder(): Path? {
        val settings = FileKitDialogSettings(parent = window()?.let { FileKitDialogParent.awt(it) })
        val picked = try {
            FileKit.openDirectoryPicker(directory = startIn?.let { PlatformFile(it.toString()) }, dialogSettings = settings)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            reportProblem("the folder picker failed: $e")
            null
        } catch (e: LinkageError) {
            reportProblem("the folder picker could not load: $e")
            null
        }
        return picked?.let { folderFrom(it.path) }
    }

    companion object {
        /** The folder the picker's answer [text] names: an absolute path, normalised; null for anything else. */
        fun folderFrom(text: String): Path? = try {
            Path.of(text).takeIf { it.isAbsolute }?.normalize()
        } catch (_: InvalidPathException) {
            null
        }
    }
}

/** A picker that picks nothing, for where there is no window to own a picker. */
object NoFolderPicker : FolderPicker {
    override suspend fun pickFolder(): Path? = null
}
