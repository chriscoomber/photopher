package photopher.app

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class UserSavesTest {
    private val saves = UserSaves()

    @Test
    fun `gives the save's result`(): Unit = runBlocking {
        assertEquals("saved", saves.keep { "saved" })
    }

    @Test
    fun `a failed save reaches its caller, and the next one still works`(): Unit = runBlocking {
        assertFailsWith<IOException> { saves.keep { throw IOException("no disk") } }
        assertEquals("saved", saves.keep { "saved" })
    }

    @Test
    fun `a save still waiting its turn when its caller is cancelled is made, and finish waits for it`(): Unit = runBlocking {
        val turn = CompletableDeferred<Unit>()
        var saved = false
        val window = launch(start = CoroutineStart.UNDISPATCHED) {
            saves.keep {
                turn.await()
                // As the stores do: a cancelled caller would never get past this.
                withContext(Dispatchers.IO) { saved = true }
            }
        }
        window.cancelAndJoin()
        assertFalse(saved)
        turn.complete(Unit)
        saves.finish()
        assertTrue(saved)
    }

    @Test
    fun `nothing is saved after finish`(): Unit = runBlocking {
        saves.finish()
        var saved = false
        assertFailsWith<CancellationException> { saves.keep { saved = true } }
        assertFalse(saved)
    }
}
