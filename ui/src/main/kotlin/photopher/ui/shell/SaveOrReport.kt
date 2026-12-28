package photopher.ui.shell

import kotlinx.coroutines.CancellationException
import photopher.core.ports.SaveResult

/**
 * Runs [save] for a press of a button and gives what it saved, or null when nothing was: the disk is full, or it failed
 * unexpectedly. Either is told to [reportProblem], as "Photopher could not [what]", and the screen then stays as it was.
 */
internal suspend fun <T : Any> savedOrReport(what: String, reportProblem: (String) -> Unit, save: suspend () -> SaveResult<T>): T? {
    val problem = try {
        when (val result = save()) {
            is SaveResult.Ok -> return result.value
            SaveResult.DiskFull -> "the disk is full"
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        e.toString()
    }
    reportProblem("Photopher could not $what: $problem")
    return null
}
