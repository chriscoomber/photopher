package photopher.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import photopher.core.album.Album
import photopher.core.album.AlbumId
import photopher.core.photo.PhotoId
import photopher.core.work.LockKind
import photopher.core.work.LockState
import photopher.ui.kit.DIALOG_MAIN_TAG
import photopher.ui.kit.DIALOG_TAG
import photopher.ui.kit.MESSAGE_BAR_TAG
import photopher.ui.kit.NAME_BOX_TAG
import photopher.ui.kit.photoTileTag
import photopher.ui.photo.ADD_TO_ALBUM_TAG
import photopher.ui.photo.TAKE_OUT_OF_ALBUM_TAG
import photopher.ui.shell.DELETE_ALBUM_TAG
import photopher.ui.shell.LEFT_OUT_TAG
import photopher.ui.shell.RENAME_ALBUM_TAG
import photopher.ui.shell.sideBarAlbumTag
import photopher.ui.theme.normalColors
import java.time.Instant
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Taking the photo on screen out of an album, renaming an album and deleting one, on the whole window. */
@OptIn(ExperimentalTestApi::class)
class AlbumTidyingUiTest {
    private var savedLocale: Locale = Locale.getDefault()

    @BeforeEach
    fun english() {
        savedLocale = Locale.getDefault()
        Locale.setDefault(Locale.US)
    }

    @AfterEach
    fun restoreLocale() = Locale.setDefault(savedLocale)

    /** Pictures with photos 1 to 90, and [albums]. */
    private fun rig(vararg albums: Album) = Rig(
        snapshot = MutableStateFlow(
            snapshotOf(
                1, listOf(trackedFolder(1, "C:\\Pictures", "Pictures")), listOf(folderNode(10, "C:\\Pictures")),
                (1L..90L).map { photoSummary(it, 10, "IMG_${100 + it}.JPG") },
            ).with(*albums),
        ),
        fileNames = (1L..90L).associateWith { "IMG_${100 + it}.JPG" },
    )

    private fun DesktopComposeUiTest.start(rig: Rig): Rig = rig.also {
        showApp(it, startOnWelcome = false)
        awaitUntil("the tiles") { shows("Pictures") }
    }

    private fun DesktopComposeUiTest.count(matcher: SemanticsMatcher) = onAllNodes(matcher).fetchSemanticsNodes().size
    private fun DesktopComposeUiTest.dialogOpen() = count(hasTestTag(DIALOG_TAG)) > 0

    /** Long enough that the next press is one of its own. */
    private fun DesktopComposeUiTest.later() { mainClock.advanceTimeBy(600); waitForIdle() }

    private fun DesktopComposeUiTest.click(tag: String) { onNode(hasTestTag(tag)).performClick(); later() }

    private fun DesktopComposeUiTest.key(key: Key) { onRoot().performKeyInput { pressKey(key) }; waitForIdle() }

    private fun DesktopComposeUiTest.inside(tag: String, words: String) = onNode(hasText(words).and(hasClickAction()).and(hasAnyAncestor(hasTestTag(tag))))

    private fun DesktopComposeUiTest.undo() { inside(MESSAGE_BAR_TAG, "Undo").performClick(); later() }

    private fun Rig.photosIn(album: Long): Set<Long> = snapshot.value.albums.getValue(AlbumId(album)).photos.map { it.value }.toSet()

    private fun DesktopComposeUiTest.enterPictures() {
        onNode(hasText("Pictures").and(hasClickAction())).performClick()
        awaitUntil("the photos") { shows("Photos in this folder") }
    }

    private val takenOut = "Taken out of Holiday. The photo is still on your computer and in My photos."

    // ---- Taking a photo out ----

    @Test
    fun `a photo is taken out of the album it was opened from alone, and undo shows it again in its place`() = runDesktopComposeUiTest(1024, 640) {
        val rig = start(rig(album(1, "Holiday", 1, 2, 3), album(2, "Pets", 2)))
        openAlbum(1)
        openPhotoOfAlbum(2)
        click(TAKE_OUT_OF_ALBUM_TAG)
        assertTrue(shows("IMG_103.JPG") && shows("photo 2 of 2") && shows(takenOut))
        assertEquals(listOf(setOf(1L, 3L), setOf(2L)), listOf(rig.photosIn(1), rig.photosIn(2)))
        assertTrue(PhotoId(2) in rig.snapshot.value.photos)
        undo()
        assertTrue(shows("IMG_102.JPG") && shows("photo 2 of 3"))
        assertFalse(shows(takenOut))
        assertEquals(setOf(1L, 2L, 3L), rig.photosIn(1))
    }

    @Test
    fun `taking out is offered from an album and not from My photos, also for a damaged photo`() = runDesktopComposeUiTest(1024, 640) {
        val rig = rig(album(1, "Holiday", 1, 2))
        rig.pictures.damaged += PhotoId(1)
        start(rig)
        enterPictures()
        onNode(hasTestTag(photoTileTag(PhotoId(1)))).performClick()
        awaitUntil("the photo view") { shows("Not a photo") }
        assertEquals(0, count(hasTestTag(TAKE_OUT_OF_ALBUM_TAG)))
        openAlbum(1)
        openPhotoOfAlbum(1)
        awaitUntil("its state") { shows("This photo can't be shown.") }
        click(TAKE_OUT_OF_ALBUM_TAG)
        assertEquals(setOf(2L), rig.photosIn(1))
    }

    @Test
    fun `a double-click takes out one photo`() = runDesktopComposeUiTest(1024, 640) {
        val rig = start(rig(album(1, "Holiday", 1, 2, 3)))
        openAlbum(1)
        openPhotoOfAlbum(1)
        onNode(hasTestTag(TAKE_OUT_OF_ALBUM_TAG)).performMouseInput { doubleClick() }
        awaitUntil("the message") { shows(takenOut) }
        later()
        assertEquals(listOf("take 1 from 1"), rig.albums.calls.toList())
        assertTrue(shows("IMG_102.JPG"))
    }

    @Test
    fun `after the album's only photo the empty album shows, and undo puts the photo back and leaves her there`() = runDesktopComposeUiTest(1024, 640) {
        start(rig(album(1, "Holiday", 5)))
        openAlbum(1)
        openPhotoOfAlbum(5)
        click(TAKE_OUT_OF_ALBUM_TAG)
        assertTrue(shows("This album is empty.") && shows("0 photos") && shows(takenOut))
        undo()
        assertTrue(shows("Album: Holiday") && shows("1 photo"))
        assertFalse(shows("Copy picture"))
    }

    @Test
    fun `undo from elsewhere puts the photo back and leaves her there, and a later take-out has the only undo`() = runDesktopComposeUiTest(1024, 640) {
        val rig = start(rig(album(1, "Holiday", 1, 2, 3)))
        openAlbum(1)
        openPhotoOfAlbum(1)
        click(TAKE_OUT_OF_ALBUM_TAG)
        click(TAKE_OUT_OF_ALBUM_TAG)
        assertEquals(1, count(hasText("Undo").and(hasClickAction())))
        click(LEFT_OUT_TAG)
        assertTrue(shows(takenOut), "it stays when she moves")
        undo()
        assertTrue(shows("Images left out"))
        assertEquals(setOf(2L, 3L), rig.photosIn(1))
    }

    // ---- Renaming ----

    @Test
    fun `a renamed album has its new name and place everywhere, with the same photos and no message`() = runDesktopComposeUiTest(1024, 640) {
        val rig = start(rig(album(1, "Holiday", 1, 2), album(2, "Pets", 3)))
        openAlbum(1)
        openRenameAlbum()
        assertTrue(shows("New name:"))
        onNode(hasTestTag(NAME_BOX_TAG)).assertIsFocused()
        // The old name is selected, so typing replaces it.
        onNode(hasTestTag(NAME_BOX_TAG)).performTextInput("Summer")
        click(DIALOG_MAIN_TAG)
        assertFalse(dialogOpen())
        assertTrue(shows("Album: Summer") && shows("2 photos"))
        assertEquals(0, count(hasTestTag(MESSAGE_BAR_TAG)))
        val tops = listOf(2L, 1L).map { onNode(hasTestTag(sideBarAlbumTag(AlbumId(it)))).getUnclippedBoundsInRoot().top }
        assertTrue(tops[0] < tops[1], "Pets comes before Summer")
        assertFalse(shows("Holiday", substring = true))
        openPhotoOfAlbum(1)
        assertEquals(1, count(hasText("Back to Summer").and(hasClickAction())))
        click(ADD_TO_ALBUM_TAG)
        assertEquals(1, count(hasText("Summer").and(hasAnyAncestor(hasTestTag(DIALOG_TAG)))))
        assertEquals(setOf(1L, 2L), rig.photosIn(1))
    }

    @Test
    fun `another album's name and no name are refused, and the same name in other capitals is not`() = runDesktopComposeUiTest(1024, 640) {
        val rig = start(rig(album(1, "Holiday"), album(2, "Pets")))
        openAlbum(1)
        openRenameAlbum(" pets ")
        assertTrue(shows("You can't make two albums with the same name. You already have an album called Pets."))
        onNode(hasTestTag(DIALOG_MAIN_TAG)).assertIsNotEnabled()
        key(Key.Enter)
        onNode(hasTestTag(NAME_BOX_TAG)).performTextClearance()
        onNode(hasTestTag(DIALOG_MAIN_TAG)).assertIsNotEnabled()
        key(Key.Enter)
        assertTrue(dialogOpen())
        assertEquals(emptyList(), rig.albums.calls.toList())
        onNode(hasTestTag(NAME_BOX_TAG)).performTextInput("HOLIDAY")
        key(Key.Enter)
        awaitUntil("the new name") { shows("Album: HOLIDAY") }
    }

    @Test
    fun `the message about a photo keeps the old name after a rename, and its undo still works`() = runDesktopComposeUiTest(1024, 640) {
        val rig = start(rig(album(1, "Holiday", 1)))
        openAlbum(1)
        openPhotoOfAlbum(1)
        click(TAKE_OUT_OF_ALBUM_TAG)
        openRenameAlbum("Summer")
        click(DIALOG_MAIN_TAG)
        assertTrue(shows("Album: Summer") && shows(takenOut))
        undo()
        assertEquals(setOf(1L), rig.photosIn(1))
    }

    // ---- Deleting ----

    @Test
    fun `cancel and Escape delete nothing`() = runDesktopComposeUiTest(1024, 640) {
        val rig = start(rig(album(1, "Holiday", 1, 2)))
        openAlbum(1)
        openDeleteAlbum()
        assertTrue(shows("Delete the album Holiday?"))
        assertTrue(shows("The 2 photos in it will not be deleted. They stay on your computer and in My photos. Only the album goes."))
        inside(DIALOG_TAG, "Cancel").performClick(); later()
        assertFalse(dialogOpen())
        openDeleteAlbum()
        key(Key.Escape)
        assertFalse(dialogOpen())
        assertEquals(emptyList(), rig.albums.calls.toList())
        assertTrue(shows("Album: Holiday"))
    }

    @Test
    fun `Cancel is the filled button, and Delete album an outlined one that fills under the pointer`() = runDesktopComposeUiTest(1024, 640) {
        start(rig(album(1, "Holiday", 1)))
        openAlbum(1)
        openDeleteAlbum()
        // Beside the words, inside the edge.
        fun fill(words: String) = inside(DIALOG_TAG, words).captureToImage().toPixelMap().let { it[8, it.height / 2] }
        assertEquals(Color(0xFFFFFFFF), fill("Delete album"))
        assertEquals(normalColors().primaryFill, fill("Cancel"))
        inside(DIALOG_TAG, "Delete album").performMouseInput { moveTo(center) }
        later()
        assertEquals(normalColors().cautionHoverFill, fill("Delete album"))
    }

    @Test
    fun `a deleted album is gone from the side bar and the list, and its photos stay in their folder and other albums`() = runDesktopComposeUiTest(1024, 640) {
        val rig = start(rig(album(1, "Holiday", 1, 2), album(2, "Pets", 1)))
        openAlbum(1)
        openPhotoOfAlbum(2)
        click(TAKE_OUT_OF_ALBUM_TAG)
        key(Key.Escape)
        openDeleteAlbum()
        assertTrue(shows("The photo in it will not be deleted. It stays on your computer and in My photos. Only the album goes."))
        click(DIALOG_MAIN_TAG)
        assertTrue(shows("Album Holiday deleted. The photo that was in it is still on your computer and in My photos."))
        assertFalse(shows(takenOut), "no undo is left for an album that has gone")
        assertEquals(0, count(hasText("Undo").and(hasClickAction())))
        assertEquals(0, count(hasTestTag(sideBarAlbumTag(AlbumId(1)))))
        assertEquals(90, rig.snapshot.value.photos.size)
        assertEquals(setOf(1L), rig.photosIn(2))
        enterPictures()
        onNode(hasTestTag(photoTileTag(PhotoId(1)))).performClick()
        awaitUntil("the photo view") { count(hasTestTag(ADD_TO_ALBUM_TAG)) > 0 }
        click(ADD_TO_ALBUM_TAG)
        assertEquals(0, count(hasText("Holiday").and(hasAnyAncestor(hasTestTag(DIALOG_TAG)))))
    }

    @Test
    fun `the words fit an album with several photos or none`() {
        val several = "Album Holiday deleted. The photos that were in it are still on your computer and in My photos."
        for ((held, asks, says) in listOf(
            Triple(longArrayOf(1, 2, 3), "The 3 photos in it will not be deleted.", several), Triple(longArrayOf(), "There are no photos in it.", "Album Holiday deleted."),
        )) runDesktopComposeUiTest(1024, 640) {
            start(rig(album(1, "Holiday", *held)))
            openAlbum(1)
            openDeleteAlbum()
            assertTrue(shows(asks, substring = true), asks)
            click(DIALOG_MAIN_TAG)
            assertTrue(count(hasText(says)) > 0, says)
        }
    }

    @Test
    fun `after deleting, even with a double-click, My photos is at the group and scroll position she left`() = runDesktopComposeUiTest(1024, 640) {
        val rig = start(rig(album(1, "Holiday", *(1L..90L).toList().toLongArray())))
        enterPictures()
        val tile = hasTestTag(photoTileTag(PhotoId(88)))
        onNode(hasScrollToIndexAction()).performScrollToNode(tile)
        waitForIdle()
        val before = onNode(tile).getUnclippedBoundsInRoot()
        openAlbum(1)
        openDeleteAlbum()
        onNode(hasTestTag(DIALOG_MAIN_TAG)).performMouseInput { doubleClick() }
        awaitUntil("My photos") { shows("Up to My photos") }
        later()
        assertFalse(shows("Copy picture"), "the second click opened the photo under it")
        assertEquals(before, onNode(tile).getUnclippedBoundsInRoot())
        assertEquals(listOf("delete 1"), rig.albums.calls.toList())
    }

    @Test
    fun `a double-click on Cancel opens no photo that the dialog covered`() = runDesktopComposeUiTest(1024, 640) {
        start(rig(album(1, "Holiday", *(1L..90L).toList().toLongArray())))
        openAlbum(1)
        openDeleteAlbum()
        inside(DIALOG_TAG, "Cancel").performMouseInput { doubleClick() }
        later()
        assertFalse(dialogOpen())
        assertFalse(shows("Copy picture"))
        // A click of its own does open one.
        onNode(hasTestTag(photoTileTag(PhotoId(1)))).performMouseInput { click() }
        awaitUntil("the photo view") { shows("Copy picture") }
    }

    // ---- Full disk and locks ----

    @Test
    fun `a full disk changes nothing on screen`() = runDesktopComposeUiTest(1024, 640) {
        val rig = start(rig(album(1, "Holiday", 1, 2)))
        openAlbum(1)
        rig.albums.full = true
        openRenameAlbum("Summer")
        click(DIALOG_MAIN_TAG)
        openDeleteAlbum()
        click(DIALOG_MAIN_TAG)
        assertTrue(shows("Album: Holiday") && !dialogOpen())
        openPhotoOfAlbum(1)
        click(TAKE_OUT_OF_ALBUM_TAG)
        assertTrue(shows("IMG_101.JPG") && shows("photo 1 of 2"))
        assertEquals(0, count(hasTestTag(MESSAGE_BAR_TAG)))
        rig.albums.full = false
        click(TAKE_OUT_OF_ALBUM_TAG)
        rig.albums.full = true
        undo()
        assertTrue(shows(takenOut), "the message stays, to try again")
    }

    @Test
    fun `during a lock the album's buttons are greyed out and do nothing`() {
        for (inPhoto in listOf(false, true)) runDesktopComposeUiTest(1024, 640) {
            val rig = start(rig(album(1, "Holiday", 1)))
            openAlbum(1)
            if (inPhoto) openPhotoOfAlbum(1)
            // The busy sign turns for ever, so the clock is moved by hand.
            mainClock.autoAdvance = false
            rig.lock.value = LockState.Locked(LockKind.FOLDER_ADDED, 0, 0, Instant.EPOCH, "Extra")
            awaitUntil("the lock") { shows("Please wait", substring = true) }
            for (tag in if (inPhoto) listOf(TAKE_OUT_OF_ALBUM_TAG) else listOf(RENAME_ALBUM_TAG, DELETE_ALBUM_TAG)) {
                onNode(hasTestTag(tag)).assertIsNotEnabled()
                onNode(hasTestTag(tag)).performMouseInput { click() }
                repeat(5) { mainClock.advanceTimeByFrame() }
            }
            assertFalse(dialogOpen())
            assertEquals(emptyList(), rig.albums.calls.toList())
        }
    }
}
