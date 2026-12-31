package photopher.app

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.job
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** What happens between the window closing and the process ending. */
internal object Shutdown {
    /** How long running work gets to stop. */
    val STOP_LIMIT: Duration = 5.seconds

    /**
     * Cancels [work] and waits for it to end, for up to [limit], then closes [parts] in the order given.
     *
     * Work that is still running at the limit may be using the parts, and closing one could wait for it. So then
     * nothing is closed, which is said on [report]: the process is about to end, and that lets everything go.
     */
    suspend fun stop(work: CoroutineScope, parts: List<AutoCloseable>, report: (String) -> Unit, limit: Duration = STOP_LIMIT) {
        val stopped = withTimeoutOrNull(limit) { work.coroutineContext.job.cancelAndJoin() } != null
        if (stopped) parts.forEach { it.close() }
        else report("Photopher closed while work was still running $limit after it was told to stop")
    }
}
