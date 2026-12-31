package photopher.app

import kotlinx.coroutines.CompletableJob
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async

/**
 * Lets every change the user has asked for be saved, also when the window closes before it is. The window's own work is
 * cancelled as it closes, and with it a save that still waits its turn behind another write; one run in here is not.
 *
 * Safe to use from any thread.
 */
class UserSaves(context: CoroutineDispatcher = Dispatchers.IO) {
    private val job: CompletableJob = SupervisorJob()
    private val scope = CoroutineScope(job + context)

    /**
     * Runs [save] to its end and gives its result, or throws what it threw. When the caller is cancelled only its wait
     * ends: the save goes on, and nobody hears how it went. After [finish] has returned nothing is saved any more, and
     * the call is cancelled.
     */
    suspend fun <T> keep(save: suspend () -> T): T = scope.async { save() }.await()

    /** Waits for every save under way. Called once, when the window has closed and no more can be asked for. */
    suspend fun finish() {
        job.complete()
        job.join()
    }
}
