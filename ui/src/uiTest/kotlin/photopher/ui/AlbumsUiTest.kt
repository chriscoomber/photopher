package photopher.ui

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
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
import photopher.ui.albums.DIALOG_NEW_ALBUM_TAG
import photopher.ui.albums.albumChoiceTag
import photopher.ui.kit.DIALOG_MAIN_TAG
import photopher.ui.kit.DIALOG_TAG
import photopher.ui.kit.MESSAGE_BAR_TAG
import photopher.ui.kit.PHOTO_TILE_TAG_PREFIX
import photopher.ui.kit.photoTileTag
import photopher.ui.photo.ADD_TO_ALBUM_TAG
import photopher.ui.shell.ADD_FOLDER_TAG
import photopher.ui.shell.LEFT_OUT_TAG
import photopher.ui.shell.MY_PHOTOS_TAG
import photopher.ui.shell.NEW_ALBUM_TAG
import photopher.ui.shell.sideBarAlbumTag
import java.nio.file.Path
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Making albums, adding the photo on screen to one, and looking through an album, on the whole window. */
@OptIn(ExperimentalTestApi::class)
class AlbumsUiTest {
    private var savedLocale: Locale = Locale.getDefault()

    @BeforeEach
    fun english() {
        savedLocale = Locale.getDefault()
        Locale.setDefault(Locale.US)
    }

    @AfterEach
    fun restoreLocale() = Locale.setDefault(savedLocale)

    private val pictures = "C:\\Pictures"
    private val downloads = "C:\\Downloads"

    /** Pictures with photos 1 to 90, Downloads with photo 200, and [albums]. */
    private fun rig(vararg albums: Album) = Rig(
        snapshot = MutableStateFlow(
            snapshotOf(
                1, listOf(trackedFolder(1, pictures, "Pictures"), trackedFolder(2, downloads, "Downloads")),
                listOf(folderNode(10, pictures), folderNode(20, downloads)),
                (1L..90L).map { photoSummary(it, 10, "IMG_${100 + it}.JPG") } + photoSummary(200, 20, "z.JPG"),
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

    private fun DesktopComposeUiTest.inDialog(words: String) = onNode(hasText(words).and(hasClickAction()).and(hasAnyAncestor(hasTestTag(DIALOG_TAG))))

    private fun DesktopComposeUiTest.inMessage(words: String) = onNode(hasText(words).and(hasClickAction()).and(hasAnyAncestor(hasTestTag(MESSAGE_BAR_TAG))))

    private fun DesktopComposeUiTest.enterPictures() {
        onNode(hasText("Pictures").and(hasClickAction())).performClick()
        awaitUntil("the photos") { shows("Photos in this folder") }
    }

    private fun DesktopComposeUiTest.openTile(id: Long) {
        val tile = hasTestTag(photoTileTag(PhotoId(id)))
        onNode(hasScrollToIndexAction()).performScrollToNode(tile)
        onNode(tile).performClick()
        awaitUntil("the photo view") { count(hasTestTag(ADD_TO_ALBUM_TAG)) > 0 && shows("photo ", substring = true) }
        later()
    }

    private fun DesktopComposeUiTest.key(key: Key) { onRoot().performKeyInput { pressKey(key) }; waitForIdle() }

    private fun DesktopComposeUiTest.awaitAdded(name: String) = awaitUntil("the message") { shows("Added to $name.") }.also { later() }

    // ---- New album ----

    @Test
    fun `with no albums the side bar says so, and a new album is listed in its place and opened, empty`() = runDesktopComposeUiTest(1024, 640) {
        start(rig())
        assertTrue(shows("Albums") && shows("No albums yet."))
        openNewAlbum("Pets")
        onNode(hasTestTag(DIALOG_MAIN_TAG)).performClick()
        awaitUntil("the album") { shows("Album: Pets") }
        assertTrue(shows("0 photos") && shows("This album is empty."))
        assertTrue(shows("To add photos: go to My photos, press Select, click the photos you want, then press Add to album… Or, while looking at one photo, press Add to album…"))
        assertFalse(shows("No albums yet."))
        assertFalse(shows("Show by:"))
        later()
        openNewAlbum("Holiday")
        onNode(hasTestTag(DIALOG_MAIN_TAG)).performClick()
        awaitUntil("the album") { shows("Album: Holiday") }
        val tops = listOf(1001L, 1000L).map { onNode(hasTestTag(sideBarAlbumTag(AlbumId(it)))).getUnclippedBoundsInRoot().top }
        assertTrue(tops[0] < tops[1], "Holiday comes before Pets")
        assertTrue(tops[1] < onNode(hasTestTag(NEW_ALBUM_TAG)).getUnclippedBoundsInRoot().top)
    }

    @Test
    fun `an album can't be made with no name or one already used, and Enter makes one with a good name`() = runDesktopComposeUiTest(1024, 640) {
        val rig = start(rig(album(1, "Holiday")))
        openNewAlbum()
        onNode(hasTestTag(DIALOG_MAIN_TAG)).assertIsNotEnabled()
        onNode(hasTestTag(photopher.ui.kit.NAME_BOX_TAG)).assertIsFocused()
        assertEquals(0, count(hasTestTag(photopher.ui.kit.REASON_LINE_TAG)), "an empty box needs no reason")
        onNode(hasTestTag(photopher.ui.kit.NAME_BOX_TAG)).performTextInput("  holiday ")
        onNode(hasTestTag(DIALOG_MAIN_TAG)).assertIsNotEnabled()
        assertTrue(shows("You can't make two albums with the same name. You already have an album called Holiday."))
        key(Key.Enter)
        assertTrue(dialogOpen())
        onNode(hasTestTag(photopher.ui.kit.NAME_BOX_TAG)).performTextInput("2")
        key(Key.Enter)
        awaitUntil("the album") { shows("Album: holiday 2") }
        assertEquals(listOf("make holiday 2 with []"), rig.albums.calls)
    }

    @Test
    fun `a name stops at forty letters, says so and can still be used`() = runDesktopComposeUiTest(1024, 640) {
        val rig = start(rig())
        openNewAlbum("a".repeat(45))
        assertTrue(shows("A name can't be longer than 40 letters."))
        onNode(hasTestTag(DIALOG_MAIN_TAG)).assertIsEnabled().performClick()
        awaitUntil("the album") { rig.albums.calls.isNotEmpty() }
        assertEquals("make ${"a".repeat(40)} with []", rig.albums.calls.single())
    }

    @Test
    fun `cancel and Escape make no album`() = runDesktopComposeUiTest(1024, 640) {
        val rig = start(rig())
        openNewAlbum("Pets")
        inDialog("Cancel").performClick(); later()
        assertFalse(dialogOpen())
        openNewAlbum("Pets")
        key(Key.Escape)
        assertFalse(dialogOpen())
        assertEquals(emptyList(), rig.albums.calls.toList())
        assertTrue(shows("No albums yet."))
    }

    // ---- Adding the photo on screen ----

    @Test
    fun `the photo is added to the album chosen, the message says so, and undo from elsewhere takes it out of that album only`() =
        runDesktopComposeUiTest(1024, 640) {
            val rig = start(rig(album(1, "Holiday", 1, 2), album(2, "Pets", 5)))
            enterPictures()
            openTile(5)
            click(ADD_TO_ALBUM_TAG)
            assertTrue(shows("Add this photo to which album?") && shows("2 photos") && shows("Already in this album"))
            onNode(hasTestTag(albumChoiceTag(AlbumId(2)))).assertIsNotEnabled()
            click(albumChoiceTag(AlbumId(1)))
            awaitAdded("Holiday")
            assertFalse(dialogOpen())
            assertEquals(setOf(1L, 2L, 5L), rig.snapshot.value.albums.getValue(AlbumId(1)).photos.map { it.value }.toSet())
            click(LEFT_OUT_TAG)
            assertTrue(shows("Added to Holiday."), "it stays when she moves")
            inMessage("Undo").performClick(); later()
            assertFalse(shows("Added to Holiday."))
            assertEquals(listOf(setOf(1L, 2L), setOf(5L)), rig.snapshot.value.albums.values.sortedBy { it.id.value }.map { a -> a.photos.map { it.value }.toSet() })
            assertTrue(shows("Images left out"))
        }

    @Test
    fun `cancel and Escape in the list add nothing and show no message`() = runDesktopComposeUiTest(1024, 640) {
        val rig = start(rig(album(1, "Holiday")))
        enterPictures()
        openTile(1)
        click(ADD_TO_ALBUM_TAG)
        inDialog("Cancel").performClick(); later()
        assertFalse(dialogOpen())
        click(ADD_TO_ALBUM_TAG)
        key(Key.Escape); later()
        assertFalse(dialogOpen())
        assertTrue(shows("Copy picture"), "still on the photo")
        assertEquals(emptyList(), rig.albums.calls.toList())
        assertEquals(0, count(hasTestTag(MESSAGE_BAR_TAG)))
    }

    @Test
    fun `with no albums a new one is made with the photo in one save, and undo leaves it empty`() = runDesktopComposeUiTest(1024, 640) {
        val rig = start(rig())
        enterPictures()
        openTile(1)
        click(ADD_TO_ALBUM_TAG)
        assertTrue(shows("You don't have any albums yet."))
        click(DIALOG_NEW_ALBUM_TAG)
        onNode(hasTestTag(photopher.ui.kit.NAME_BOX_TAG)).performTextInput("Pets")
        onNode(hasTestTag(DIALOG_MAIN_TAG)).performClick()
        awaitAdded("Pets")
        assertEquals(listOf("make Pets with [1]"), rig.albums.calls.toList())
        assertTrue(shows("Copy picture"), "still on the photo")
        inMessage("Undo").performClick(); later()
        assertEquals(emptySet(), rig.snapshot.value.albums.values.single().photos)
        assertEquals(1, count(hasTestTag(sideBarAlbumTag(AlbumId(1000)))), "the album stays")
    }

    @Test
    fun `cancelling the new album asked for from the list closes both`() = runDesktopComposeUiTest(1024, 640) {
        val rig = start(rig(album(1, "Holiday")))
        enterPictures()
        openTile(1)
        click(ADD_TO_ALBUM_TAG)
        click(DIALOG_NEW_ALBUM_TAG)
        inDialog("Cancel").performClick(); later()
        assertFalse(dialogOpen())
        assertEquals(emptyList(), rig.albums.calls.toList())
        assertTrue(shows("Copy picture"))
    }

    @Test
    fun `a photo that is loading or can't be shown can be added`() = runDesktopComposeUiTest(1024, 640) {
        val rig = rig(album(1, "Holiday"))
        rig.pictures.damaged += PhotoId(1)
        rig.pictures.gates[PhotoId(2)] = kotlinx.coroutines.CompletableDeferred()
        start(rig)
        enterPictures()
        for (id in listOf(1L, 2L)) {
            openTile(id)
            awaitUntil("its state") { shows(if (id == 1L) "This photo can't be shown." else "Loading…") }
            click(ADD_TO_ALBUM_TAG)
            click(albumChoiceTag(AlbumId(1)))
            awaitAdded("Holiday")
            key(Key.Escape)
        }
        assertEquals(listOf("add [1] to 1", "add [2] to 1"), rig.albums.calls.toList())
    }

    @Test
    fun `a double-click on add to album opens the list and chooses nothing, and one on an album adds it once and presses nothing else`() =
        runDesktopComposeUiTest(1024, 640) {
            // So many albums that some lie under any button of the photo view.
            val rig = start(rig(*(1L..30L).map { album(it, "Album $it") }.toTypedArray()))
            enterPictures()
            openTile(1)
            onNode(hasTestTag(ADD_TO_ALBUM_TAG)).performMouseInput { doubleClick() }
            later()
            assertTrue(dialogOpen())
            assertEquals(emptyList(), rig.albums.calls.toList())
            onNode(hasTestTag(albumChoiceTag(AlbumId(4)))).performMouseInput { doubleClick() }
            awaitAdded("Album 4")
            assertEquals(listOf("add [1] to 4"), rig.albums.calls.toList())
            assertEquals(emptyMap(), rig.marks.choices.toMap())
            assertFalse(dialogOpen())
        }

    @Test
    fun `the keyboard reaches the albums in the list`() = runDesktopComposeUiTest(1024, 640) {
        val rig = start(rig(album(1, "Holiday")))
        enterPictures()
        openTile(1)
        click(ADD_TO_ALBUM_TAG)
        onNode(hasTestTag(DIALOG_NEW_ALBUM_TAG)).assertIsFocused()
        key(Key.Tab)
        onNode(hasTestTag(albumChoiceTag(AlbumId(1)))).assertIsFocused()
        key(Key.Enter)
        awaitAdded("Holiday")
        assertEquals(listOf("add [1] to 1"), rig.albums.calls.toList())
    }

    @Test
    fun `a list of albums too long for the dialog keeps clear of the scroll bar`() {
        for ((name, appearance) in appearanceCombinations) runDesktopComposeUiTest(1024, 640) {
            showApp(rig(*longAlbums(30)), startOnWelcome = false, appearance)
            awaitUntil("the tiles") { shows("Pictures") }
            enterPictures()
            openTile(1)
            click(ADD_TO_ALBUM_TAG)
            // Cancel ends where the body does; the scroll bar, at least 12 wide, lies along that edge.
            val edge = inDialog("Cancel").getUnclippedBoundsInRoot().right.value
            val row = onNode(hasTestTag(DIALOG_NEW_ALBUM_TAG)).getUnclippedBoundsInRoot().right.value
            assertTrue(row <= edge - 12f, "$name: the row ends at $row and the body at $edge")
        }
    }

    @Test
    fun `a full disk changes nothing on screen`() = runDesktopComposeUiTest(1024, 640) {
        val rig = start(rig(album(1, "Holiday")))
        enterPictures()
        openTile(1)
        rig.albums.full = true
        click(ADD_TO_ALBUM_TAG)
        click(albumChoiceTag(AlbumId(1)))
        assertFalse(dialogOpen())
        assertEquals(0, count(hasTestTag(MESSAGE_BAR_TAG)))
        rig.albums.full = false
        click(ADD_TO_ALBUM_TAG)
        click(albumChoiceTag(AlbumId(1)))
        awaitAdded("Holiday")
        rig.albums.full = true
        inMessage("Undo").performClick(); later()
        assertTrue(shows("Added to Holiday."), "the message stays, to try again")
    }

    @Test
    fun `keys still work after a message's button, which goes with its message`() {
        for (button in listOf("Undo", "OK")) runDesktopComposeUiTest(1024, 640) {
            start(rig(album(1, "Holiday")))
            enterPictures()
            openTile(1)
            click(ADD_TO_ALBUM_TAG)
            click(albumChoiceTag(AlbumId(1)))
            awaitAdded("Holiday")
            inMessage(button).performClick(); later()
            assertFalse(shows("Added to Holiday."))
            key(Key.DirectionRight)
            awaitUntil("the next photo, after $button") { shows("IMG_102.JPG") }
        }
    }

    // ---- Looking through an album ----

    @Test
    fun `an album shows its own photos and count, and steps and goes back within itself at the same scroll position`() = runDesktopComposeUiTest(1024, 640) {
        val held = (1L..80L).toList() + 200L
        start(rig(album(1, "Holiday", *held.toLongArray())))
        openAlbum(1)
        assertTrue(shows("Album: Holiday") && shows("81 photos"))
        openTile(79)
        assertTrue(shows("Albums"))
        assertEquals(1, count(hasText("Back to Holiday", substring = true).and(hasClickAction())), "the way back names the album")
        val scrolledAway = { onAllNodes(SemanticsMatcher("a photo tile") {
            it.config.getOrElseNullable(androidx.compose.ui.semantics.SemanticsProperties.TestTag) { null }?.startsWith(PHOTO_TILE_TAG_PREFIX) == true
        }).fetchSemanticsNodes().map { it.config[androidx.compose.ui.semantics.SemanticsProperties.TestTag] to it.positionInRoot } }
        // With no dates the folders' places decide: the one in Downloads first, then those in Pictures.
        assertTrue(shows("photo 80 of 81"))
        key(Key.DirectionRight)
        awaitUntil("the last") { shows("photo 81 of 81") }
        assertTrue(shows("IMG_180.JPG"))
        key(Key.DirectionRight)
        assertTrue(shows("photo 81 of 81"), "it goes no further")
        onNode(hasText("Previous").and(hasClickAction())).performClick()
        awaitUntil("the one before") { shows("photo 80 of 81") }
        key(Key.Escape)
        awaitUntil("the album") { shows("Album: Holiday") || count(hasTestTag(photoTileTag(PhotoId(79)))) > 0 }
        val back = scrolledAway()
        assertTrue(back.any { it.first == photoTileTag(PhotoId(79)) }, "where it was scrolled to")
        openTile(79)
        onNode(hasText("Back to Holiday").and(hasClickAction())).performClick(); later()
        assertEquals(back, scrolledAway())
        key(Key.Escape); later()
        assertEquals(back, scrolledAway(), "Escape does nothing in an album")
    }

    @Test
    fun `not a photo is offered from My photos and not from an album`() = runDesktopComposeUiTest(1024, 640) {
        start(rig(album(1, "Holiday", 1)))
        val notAPhoto = hasText("Not a photo").and(hasClickAction())
        openAlbum(1)
        openTile(1)
        assertEquals(0, count(notAPhoto))
        click(MY_PHOTOS_TAG)
        assertFalse(shows("Copy picture"), "the album's photo closed")
        enterPictures()
        openTile(1)
        assertEquals(1, count(notAPhoto))
    }

    @Test
    fun `undoing the add of the open photo closes the view to the album it was opened from`() = runDesktopComposeUiTest(1024, 640) {
        start(rig(album(1, "Holiday", 2)))
        enterPictures()
        openTile(1)
        click(ADD_TO_ALBUM_TAG)
        click(albumChoiceTag(AlbumId(1)))
        awaitAdded("Holiday")
        openAlbum(1)
        openTile(1)
        inMessage("Undo").performClick()
        awaitUntil("the album") { shows("Album: Holiday") }
        assertTrue(shows("1 photo"))
        assertFalse(shows("Copy picture"))
    }

    @Test
    fun `after an album My photos is at the same group and scroll position`() = runDesktopComposeUiTest(1024, 640) {
        start(rig(album(1, "Holiday", 1)))
        enterPictures()
        val tile = hasTestTag(photoTileTag(PhotoId(88)))
        onNode(hasScrollToIndexAction()).performScrollToNode(tile)
        waitForIdle()
        val before = onNode(tile).getUnclippedBoundsInRoot()
        openTile(88)
        openAlbum(1)
        click(MY_PHOTOS_TAG)
        awaitUntil("the group") { count(tile) > 0 }
        assertEquals(before, onNode(tile).getUnclippedBoundsInRoot())
    }

    @Test
    fun `a photo in two albums taken out of My photos leaves both and says so, and undo brings it back to both`() = runDesktopComposeUiTest(1024, 640) {
        val rig = start(rig(album(1, "Holiday", 1, 2), album(2, "Pets", 1)))
        fun sizes() = rig.snapshot.value.albums.values.sortedBy { it.id.value }.map { it.photos.size }
        enterPictures()
        for ((id, inAlbums) in listOf(1L to true, 3L to false)) {
            openTile(id)
            onNode(hasText("Not a photo").and(hasClickAction())).performClick()
            awaitUntil("the message") { shows("has been taken out of My photos", substring = true) }
            later()
            assertEquals(inAlbums, shows("It is no longer shown in your albums either.", substring = true))
            assertEquals(if (inAlbums) listOf(1, 0) else listOf(2, 1), sizes())
            inMessage("Undo").performClick(); later()
            assertEquals(listOf(2, 1), sizes())
            awaitUntil("the photo again") { shows("IMG_${100 + id}.JPG") }
            key(Key.Escape)
            awaitUntil("the group") { shows("Photos in this folder") }
        }
    }

    // ---- Locks and added folders ----

    @Test
    fun `during a lock every album control is greyed out and does nothing`() = runDesktopComposeUiTest(1024, 640) {
        // The busy sign turns for ever, so the clock is moved by hand.
        val rig = start(rig(album(1, "Holiday", 1)))
        enterPictures()
        openTile(1)
        mainClock.autoAdvance = false
        rig.lock.value = LockState.Locked(LockKind.FOLDER_ADDED, 0, 0, java.time.Instant.EPOCH, "Extra")
        awaitUntil("the lock") { shows("Please wait", substring = true) }
        for (tag in listOf(NEW_ALBUM_TAG, sideBarAlbumTag(AlbumId(1)), ADD_TO_ALBUM_TAG)) {
            onNode(hasTestTag(tag)).assertIsNotEnabled()
            onNode(hasTestTag(tag)).performMouseInput { click() }
            repeat(5) { mainClock.advanceTimeByFrame() }
        }
        assertFalse(dialogOpen())
        assertTrue(shows("Copy picture"), "still on the photo")
        rig.lock.value = LockState.Idle
        awaitUntil("the lock to end") { !shows("Please wait", substring = true) }
        onNode(hasTestTag(ADD_TO_ALBUM_TAG)).assertIsEnabled()
    }

    @Test
    fun `a folder is added from an album, which stays on screen, and show them goes to My photos`() = runDesktopComposeUiTest(1024, 640) {
        val rig = rig(album(1, "Holiday", 1))
        rig.picker.next = Path.of("C:\\Extra")
        start(rig)
        openAlbum(1)
        click(ADD_FOLDER_TAG)
        awaitDialog()
        onNode(hasTestTag(DIALOG_MAIN_TAG)).performClick()
        awaitUntil("the folder added") { rig.adding.added.isNotEmpty() }
        raiseFolderAdded(rig, "Downloads", 1, folder = 2)
        assertTrue(shows("Album: Holiday"))
        inMessage("Show them").performClick()
        awaitUntil("the folder") { shows("Photos in this folder") }
        assertFalse(shows("Album: Holiday"))
        assertTrue(shows(downloads))
    }

    // ---- The side bar ----

    @Test
    fun `however many albums there are, the pinned entry is in view and the last album can be scrolled to`() {
        for ((name, appearance) in appearanceCombinations) runDesktopComposeUiTest(1024, 640) {
            showApp(rig(*longAlbums(30)), startOnWelcome = false, appearance)
            awaitUntil("the albums") { count(hasTestTag(sideBarAlbumTag(AlbumId(1)))) > 0 }
            val pinned = onNode(hasTestTag(LEFT_OUT_TAG)).getUnclippedBoundsInRoot()
            assertTrue(pinned.bottom.value <= 640f && pinned.top.value > 0f, "$name: $pinned")
            onNode(hasTestTag(MY_PHOTOS_TAG)).getUnclippedBoundsInRoot().let { assertTrue(it.top.value >= 0f, name) }
            openAlbum(30)
            assertTrue(onNode(hasTestTag(sideBarAlbumTag(AlbumId(30)))).getUnclippedBoundsInRoot().bottom <= pinned.top, name)
        }
    }
}
