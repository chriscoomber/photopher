package photopher.ui.dialogs

import kotlinx.coroutines.CancellationException
import photopher.core.ports.FolderPicker
import photopher.core.tracking.AddCheck
import photopher.core.tracking.PickedFolder
import photopher.services.tracking.FolderAdding

/** What picking a folder came to. */
sealed interface PickResult {
    /** Nothing follows: the picker was cancelled, the folder is the top of a drive, or it can't be used. */
    data object Nothing : PickResult

    /** The folder is already tracked, as [name] at [place]. */
    data class AlreadyIn(val name: String, val place: String) : PickResult

    /** The folder can be added once named. */
    data class Name(val picked: PickedFolder) : PickResult
}

/**
 * The first part of adding a folder, the same from My photos and Welcome: opens the computer's folder picker, then
 * checks the picked folder.
 *
 * The top of a drive gives [PickResult.Nothing] with no message: until the whole-drive warning exists, a drive is
 * never added. A place that can't be used gives nothing too, with a developer line through [reportProblem] (the
 * picker only offers folders, so this means the folder went between the pick and the check). A picker or check that
 * throws (an `Exception` other than cancellation, or a `LinkageError` such as a system library that won't link) is
 * reported once and gives nothing; cancellation and other `Error`s propagate.
 */
class FolderPickStep(
    private val picker: FolderPicker,
    private val adding: FolderAdding,
    private val reportProblem: (String) -> Unit = { System.err.println(it) },
) {
    /** Picks and checks a folder. Suspends while the picker is open. */
    suspend fun pick(): PickResult = try {
        val path = picker.pickFolder()
        if (path == null) PickResult.Nothing
        else when (val check = adding.checkAdd(path)) {
            is AddCheck.AlreadyTracked -> PickResult.AlreadyIn(check.folder.name, check.folder.path)
            AddCheck.DriveTop -> PickResult.Nothing
            is AddCheck.CantUse -> {
                reportProblem("Photopher could not use the picked folder: ${check.reason}")
                PickResult.Nothing
            }
            is AddCheck.CanAdd -> PickResult.Name(check.picked)
        }
    } catch (e: Exception) {
        if (e is CancellationException) throw e
        reportProblem("Photopher could not pick a folder: $e")
        PickResult.Nothing
    } catch (e: LinkageError) {
        reportProblem("Photopher could not pick a folder: $e")
        PickResult.Nothing
    }
}
