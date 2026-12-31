package photopher.app

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.milliseconds

class ShutdownTest {
    private val log = CopyOnWriteArrayList<String>()
    private val saves = UserSaves()
    private val reports = mutableListOf<String>()
    private val work = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val parts = listOf(AutoCloseable { log += "analyzer closed" }, AutoCloseable { log += "stores closed" })

    /** Starts [block] in [work] and returns once it is running. */
    private fun startWork(block: suspend () -> Unit) {
        val running = CountDownLatch(1)
        work.launch {
            running.countDown()
            block()
        }
        running.await()
    }

    @Test
    fun `closes the parts in order, only after running work has ended`() {
        // A blocking call, such as a database read, can't be cancelled: it ends in its own time.
        startWork {
            Thread.sleep(200)
            log += "work ended"
        }
        runBlocking { Shutdown.stop(saves, work, parts, reports::add) }
        assertEquals(listOf("work ended", "analyzer closed", "stores closed"), log)
        assertEquals(emptyList(), reports)
    }

    @Test
    fun `stops work that would never end by itself`() {
        startWork { awaitCancellation() }
        runBlocking { Shutdown.stop(saves, work, parts, reports::add) }
        assertEquals(listOf("analyzer closed", "stores closed"), log)
    }

    @Test
    fun `gives up on work that does not stop in time, and closes nothing under it`() {
        val release = CountDownLatch(1)
        startWork { release.await() }
        try {
            runBlocking { Shutdown.stop(saves, work, parts, reports::add, limit = 50.milliseconds) }
            assertEquals(emptyList(), log)
            assertEquals(1, reports.size)
        } finally {
            release.countDown()
        }
    }

    @Test
    fun `lets the user's saves finish before it stops running work`() {
        startWork {
            try {
                awaitCancellation()
            } finally {
                log += "work stopped"
            }
        }
        runBlocking {
            val asked = CompletableDeferred<Unit>()
            val window = launch(Dispatchers.IO) {
                saves.keep {
                    asked.complete(Unit)
                    delay(200)
                    log += "saved"
                }
            }
            asked.await()
            window.cancel()
            Shutdown.stop(saves, work, parts, reports::add)
        }
        assertEquals(listOf("saved", "work stopped", "analyzer closed", "stores closed"), log)
    }
}
