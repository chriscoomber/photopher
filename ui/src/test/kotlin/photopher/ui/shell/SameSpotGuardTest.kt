package photopher.ui.shell

import androidx.compose.ui.geometry.Offset
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SameSpotGuardTest {
    private val guard = SameSpotGuard()
    private val here = Offset(100f, 100f)

    /** A press as the window sees it; true when it is ignored everywhere. */
    private fun press(at: Offset, millis: Long, selecting: Boolean) = guard.ignoresPress(at, millis, selecting, spot = 8f)

    @Test
    fun `while selecting, the second press at a spot is ignored on the photos and counts elsewhere`() {
        assertFalse(press(here, 0, selecting = true))
        assertFalse(guard.ignoresPressOnPhotos())
        assertFalse(press(here + Offset(5f, 5f), 499, selecting = true))
        assertTrue(guard.ignoresPressOnPhotos())
    }

    @Test
    fun `an ignored press doesn't put off the next one that counts`() {
        press(here, 0, selecting = true)
        press(here, 300, selecting = true)
        assertTrue(guard.ignoresPressOnPhotos())
        press(here, 500, selecting = true)
        assertFalse(guard.ignoresPressOnPhotos())
    }

    @Test
    fun `presses on different spots always count, also going back to the first`() {
        for ((millis, x) in listOf(0L to 100f, 100L to 108f, 200L to 100f, 300L to 300f, 400L to 100f)) {
            assertFalse(press(Offset(x, 100f), millis, selecting = true))
            assertFalse(guard.ignoresPressOnPhotos(), "at $x after $millis ms")
        }
    }

    @Test
    fun `the second press after one that started or stopped selecting is ignored everywhere, once`() {
        for (selecting in listOf(false, true)) {
            val guard = SameSpotGuard()
            assertFalse(guard.ignoresPress(here, 0, selecting, 8f))
            assertTrue(guard.ignoresPress(here, 200, !selecting, 8f))
            assertTrue(guard.ignoresPress(here, 499, !selecting, 8f))
            assertFalse(guard.ignoresPress(here, 500, !selecting, 8f))
            assertFalse(guard.ignoresPress(here + Offset(50f, 0f), 510, selecting, 8f))
        }
    }

    @Test
    fun `without selecting no press is ignored, however quick`() {
        press(here, 0, selecting = false)
        assertFalse(press(here, 100, selecting = false))
        assertFalse(guard.ignoresPressOnPhotos())
        // And the one that counted last is what the next is held against.
        assertTrue(press(here, 550, selecting = true))
    }
}
