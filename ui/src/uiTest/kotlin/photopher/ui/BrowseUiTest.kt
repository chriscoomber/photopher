package photopher.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import photopher.core.appearance.Appearance
import photopher.core.photo.PhotoId
import photopher.core.work.LockState
import photopher.ui.theme.PhotopherTheme
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** My photos' tiles and empty states, and the theme's fixed font scale, in a real composition. */
@OptIn(ExperimentalTestApi::class)
class BrowseUiTest {
    private var savedLocale: Locale = Locale.getDefault()

    @BeforeEach
    fun english() {
        savedLocale = Locale.getDefault()
        Locale.setDefault(Locale.US)
    }

    @AfterEach
    fun restoreLocale() = Locale.setDefault(savedLocale)

    @Test
    fun `tiles appear as the snapshot changes`() = runDesktopComposeUiTest(1024, 640) {
        val rig = Rig(snapshot = kotlinx.coroutines.flow.MutableStateFlow(libraryOf(1, listOf("Holidays"), 2)))
        showApp(rig, startOnWelcome = false)
        awaitUntil("the first tile") { shows("Holidays") }
        assertEquals(false, shows("Family"))

        rig.snapshot.value = libraryOf(2, listOf("Holidays", "Family"), 2)
        awaitUntil("the second tile") { shows("Family") }
        assertEquals(true, shows("Holidays"))
    }

    @Test
    fun `tiles are in A to Z order of their names`() = runDesktopComposeUiTest(1024, 640) {
        val rig = Rig(snapshot = kotlinx.coroutines.flow.MutableStateFlow(libraryOf(1, listOf("Zoo", "apples", "Mid"), 1)))
        showApp(rig, startOnWelcome = false)
        awaitUntil("the tiles") { shows("Zoo") && shows("Mid") && shows("apples") }
        val order = listOf("apples", "Mid", "Zoo").map { name ->
            onAllNodes(androidx.compose.ui.test.hasText(name), useUnmergedTree = true)[0].fetchSemanticsNode().positionInRoot.x
        }
        assertEquals(order.sorted(), order, "the tiles are not left to right in name order: $order")
    }

    @Test
    fun `tile counts read so far during a lock and plain after it`() = runDesktopComposeUiTest(1024, 640) {
        mainClock.autoAdvance = false
        val rig = Rig(snapshot = kotlinx.coroutines.flow.MutableStateFlow(libraryOf(1, listOf("Holidays", "Family"), 3)))
        rig.clock = virtualClock()
        showApp(rig, startOnWelcome = false)
        awaitUntil("the counts") { shows("3 photos") }
        assertEquals(false, shows("so far", substring = true))

        rig.lock.value = lockedAt(mainClock.currentTime)
        awaitUntil("the counts to read so far") { shows("3 photos so far") }

        rig.lock.value = LockState.Idle
        awaitUntil("the counts to go back") { shows("3 photos") && !shows("3 photos so far") }
    }

    @Test
    fun `a tile with one photo says photo in the singular`() = runDesktopComposeUiTest(1024, 640) {
        val rig = Rig(snapshot = kotlinx.coroutines.flow.MutableStateFlow(libraryOf(1, listOf("Holidays"), 1)))
        showApp(rig, startOnWelcome = false)
        awaitUntil("the count") { shows("1 photo") }
    }

    @Test
    fun `a count over a thousand has its separator`() = runDesktopComposeUiTest(1024, 640) {
        val rig = Rig(snapshot = kotlinx.coroutines.flow.MutableStateFlow(libraryOf(1, listOf("Holidays"), 1250)))
        showApp(rig, startOnWelcome = false)
        awaitUntil("the count") { shows("1,250 photos") }
    }

    @Test
    fun `collages fill in as the previews become ready`() = runDesktopComposeUiTest(1024, 640) {
        val store = FakeStore()
        val rig = Rig(snapshot = kotlinx.coroutines.flow.MutableStateFlow(libraryOf(1, listOf("Holidays"), 2)), store = store)
        showApp(rig, startOnWelcome = false)
        awaitUntil("the tile") { shows("Holidays") }
        // No preview is stored yet: the cells show the not-ready fill, so nothing is red.
        assertEquals(0, redPixels())

        // The scan stores the previews and says so; the waiting cells load them.
        store.withRedPreviews(1, 2)
        runBlockingAnnounce(store, setOf(PhotoId(1), PhotoId(2)))
        awaitUntil("two red cells") { redPixels() > 2 * 5_000 }
    }

    @Test
    fun `a photo added to a tile loads its preview into a new collage cell`() = runDesktopComposeUiTest(1024, 640) {
        val store = FakeStore().withRedPreviews(1, 2, 3)
        val rig = Rig(snapshot = kotlinx.coroutines.flow.MutableStateFlow(libraryOf(1, listOf("Holidays"), 2)), store = store)
        showApp(rig, startOnWelcome = false)
        awaitUntil("two red cells") { redPixels() in (2 * 5_000)..(2 * 7_000) }

        rig.snapshot.value = libraryOf(2, listOf("Holidays"), 3)
        awaitUntil("three red cells") { redPixels() > 3 * 5_000 }
    }

    @Test
    fun `a cell with no photo stays plain and a cell not yet loaded is the not ready fill`() = runDesktopComposeUiTest(1024, 640) {
        // One photo, no preview: three cells draw nothing and one is the not-ready fill, so no red anywhere.
        val rig = Rig(snapshot = kotlinx.coroutines.flow.MutableStateFlow(libraryOf(1, listOf("Holidays"), 1)))
        showApp(rig, startOnWelcome = false)
        awaitUntil("the tile") { shows("Holidays") }
        assertEquals(0, redPixels())
    }

    @Test
    fun `the nothing found state shows after a lock with no photos`() = runDesktopComposeUiTest(1024, 640) {
        mainClock.autoAdvance = false
        val folderOnly = snapshotOf(1, tracked = listOf(trackedFolder(1, "C:\\Photos\\none", "Empty")))
        val rig = Rig(snapshot = kotlinx.coroutines.flow.MutableStateFlow(folderOnly))
        rig.clock = virtualClock()
        rig.lock.value = lockedAt(0)
        showApp(rig, startOnWelcome = false)
        awaitUntil("the busy sign") { shows("Please wait") }
        assertEquals(false, shows("We didn't find any photos", substring = true))
        assertEquals(false, shows("No photos yet."))

        rig.lock.value = LockState.Idle
        awaitUntil("the nothing found state") { shows("We didn't find any photos in your folders.") }
        onNodeWithText("Photopher only shows photos (JPEG, PNG and some other kinds), not icons or screenshots.").assertExists()
    }

    @Test
    fun `the no folders state shows when nothing is tracked and no lock is on`() = runDesktopComposeUiTest(1024, 640) {
        val rig = Rig()
        showApp(rig, startOnWelcome = false)
        awaitUntil("the empty state") { shows("No photos yet.") }
        onNodeWithText("Tell Photopher which folder your photos are in.").assertExists()
        assertEquals(false, shows("We didn't find any photos", substring = true))
    }

    @Test
    fun `the font scale stays one`() = runDesktopComposeUiTest(1024, 640) {
        val seen = mutableListOf<Density>()
        setContent {
            // The computer asks for bigger text, and for a denser screen; the theme keeps the density and drops the scale.
            CompositionLocalProvider(LocalDensity provides Density(1.25f, fontScale = 1.5f)) {
                PhotopherTheme(Appearance.DEFAULT) { seen += LocalDensity.current }
                PhotopherTheme(Appearance.DEFAULT.copy(largerText = true)) { seen += LocalDensity.current }
            }
        }
        waitForIdle()
        assertTrue(seen.isNotEmpty())
        for (density in seen) {
            assertEquals(1f, density.fontScale)
            assertEquals(1.25f, density.density)
        }
    }

    private fun runBlockingAnnounce(store: FakeStore, ids: Set<PhotoId>) = kotlinx.coroutines.runBlocking { store.announce(ids) }
}
