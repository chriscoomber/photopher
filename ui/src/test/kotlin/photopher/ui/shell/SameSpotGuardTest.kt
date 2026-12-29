package photopher.ui.shell

import androidx.compose.ui.geometry.Offset
import photopher.core.photo.PhotoId
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SameSpotGuardTest {
    private val guard = SameSpotGuard()
    private val here = Offset(100f, 100f)

    /** A press as the window sees it; true when it is ignored everywhere. */
    private fun press(at: Offset, millis: Long, selecting: Boolean) = guard.ignoresPress(at, millis, selecting, spot = 8f)

    private fun photo(id: Long) = PressedTile.Photo(PhotoId(id))

    /** A press on [tile] while selecting; true when it is ignored there. */
    private fun pressOn(tile: PressedTile, at: Offset, millis: Long): Boolean {
        assertFalse(press(at, millis, selecting = true))
        return guard.ignoresPressOn(tile)
    }

    @Test
    fun `while selecting, the second press at a spot is ignored on the same photo and counts elsewhere`() {
        assertFalse(pressOn(photo(1), here, 0))
        assertTrue(pressOn(photo(1), here + Offset(5f, 5f), 499))
    }

    @Test
    fun `a press on another photo at the same spot counts, as when the photos have moved under the pointer`() {
        assertFalse(pressOn(photo(1), here, 0))
        assertFalse(pressOn(photo(2), here, 100))
        assertTrue(pressOn(photo(2), here, 200))
        assertFalse(pressOn(PressedTile.Group, here, 300))
    }

    @Test
    fun `the second press after one on a group is ignored on whatever has come there`() {
        for (second in listOf(PressedTile.Group, photo(1))) {
            val guard = SameSpotGuard()
            guard.ignoresPress(here, 0, true, 8f)
            assertFalse(guard.ignoresPressOn(PressedTile.Group))
            assertFalse(guard.ignoresPress(here, 100, true, 8f))
            assertTrue(guard.ignoresPressOn(second))
        }
    }

    @Test
    fun `the second press after one outside the tiles, such as on Up, is ignored on the photo that has come there`() {
        assertFalse(press(here, 0, selecting = true))
        assertTrue(pressOn(photo(1), here, 100))
    }

    @Test
    fun `an ignored press doesn't put off the next one that counts`() {
        assertFalse(pressOn(photo(1), here, 0))
        assertTrue(pressOn(photo(1), here, 300))
        assertFalse(pressOn(photo(1), here, 500))
    }

    @Test
    fun `presses on different spots always count, also going back to the first`() {
        for ((millis, x) in listOf(0L to 100f, 100L to 108f, 200L to 100f, 300L to 300f, 400L to 100f)) {
            assertFalse(pressOn(photo(x.toLong()), Offset(x, 100f), millis), "at $x after $millis ms")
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
        assertFalse(guard.ignoresPressOn(photo(1)))
        // And the one that counted last is what the next is held against.
        assertTrue(press(here, 550, selecting = true))
    }

    @Test
    fun `the second press after one that opened or left full window mode is ignored everywhere, but not one elsewhere`() {
        for (fullWindow in listOf(false, true)) {
            val guard = SameSpotGuard()
            assertFalse(guard.ignoresPress(here, 0, selecting = false, 8f, fullWindow))
            assertTrue(guard.ignoresPress(here, 200, selecting = false, 8f, !fullWindow))
            assertFalse(guard.ignoresPress(here + Offset(50f, 0f), 250, selecting = false, 8f, !fullWindow))
        }
    }

    @Test
    fun `the second press after one that opened or closed a folder's dialog is ignored everywhere, but not one elsewhere`() {
        for (open in listOf(false, true)) {
            val guard = SameSpotGuard()
            assertFalse(guard.ignoresPress(here, 0, selecting = false, 8f, folderDialog = open))
            assertTrue(guard.ignoresPress(here, 200, selecting = false, 8f, folderDialog = !open))
            assertFalse(guard.ignoresPress(here + Offset(50f, 0f), 250, selecting = false, 8f, folderDialog = !open))
            assertFalse(guard.ignoresPress(here, 600, selecting = false, 8f, folderDialog = !open))
        }
    }

    @Test
    fun `quick presses on Next in full window mode all count`() {
        for (millis in 0L..1000L step 100) assertFalse(guard.ignoresPress(here, millis, selecting = false, 8f, fullWindow = true))
    }
}
