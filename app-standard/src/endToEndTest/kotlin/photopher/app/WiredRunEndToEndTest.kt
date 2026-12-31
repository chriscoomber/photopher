package photopher.app

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Runnable
import org.junit.jupiter.api.io.TempDir
import photopher.core.ports.Clipboard
import photopher.core.ports.ClipboardResult
import photopher.core.ports.KnownFolder
import photopher.core.ports.KnownFolderKind
import photopher.core.ports.RgbaPicture
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.atomic.AtomicInteger
import kotlin.coroutines.CoroutineContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The end-to-end tests' own rig: a run must leave nothing behind that still uses the temp folder. */
class WiredRunEndToEndTest {
    @TempDir
    lateinit var temp: Path

    /** Runs work on [inner], holding each piece back for a moment first; [held] is how many are being held back now. */
    private class HeldBackDispatcher(private val inner: CoroutineDispatcher) : CoroutineDispatcher() {
        val held = AtomicInteger()

        override fun dispatch(context: CoroutineContext, block: Runnable) = inner.dispatch(context) {
            held.incrementAndGet()
            try {
                Thread.sleep(HOLD_MILLIS)
            } finally {
                held.decrementAndGet()
            }
            block.run()
        }
    }

    private object NoClipboard : Clipboard {
        override suspend fun putImage(picture: RgbaPicture): ClipboardResult = ClipboardResult.Put
    }

    @Test
    fun `closing during the startup check waits for the work already handed out`() {
        val pictures = Files.createDirectories(temp.resolve("Pictures"))
        Files.write(pictures.resolve("photo.jpg"), fixture("formats/pattern-lower.jpg"))
        val dispatchers = ProductionDispatchers.create()
        val slowIo = HeldBackDispatcher(dispatchers.io)
        val known = listOf(KnownFolder(KnownFolderKind.PICTURES, pictures))
        WiredRun(temp.resolve("appdata"), known, NoClipboard, dispatchers).start { it.completeWelcome() }

        WiredRun(temp.resolve("appdata"), known, NoClipboard, dispatchers.copy(io = slowIo)).start {
            val giveUpAt = System.nanoTime() + GIVE_UP_NANOS
            while (slowIo.held.get() == 0 && System.nanoTime() < giveUpAt) Thread.sleep(1)
            assertTrue(slowIo.held.get() > 0, "the startup check never read anything")
        }

        assertEquals(0, slowIo.held.get(), "work was still waiting to run after the app closed")
    }

    private companion object {
        const val HOLD_MILLIS = 100L
        const val GIVE_UP_NANOS = 10_000_000_000L
    }
}
