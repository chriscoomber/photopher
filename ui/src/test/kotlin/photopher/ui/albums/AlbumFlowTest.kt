package photopher.ui.albums

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import photopher.core.album.Album
import photopher.core.album.AlbumId
import photopher.core.album.AlbumPlace
import photopher.core.grouping.Grouping
import photopher.core.grouping.ShowBy
import photopher.core.photo.PhotoId
import photopher.core.ports.SaveResult
import photopher.core.work.LockKind
import photopher.core.work.LockState
import photopher.ui.FakeAlbums
import photopher.ui.album
import photopher.ui.dialogs.NameReason
import photopher.ui.folderNode
import photopher.ui.nav.NavState
import photopher.ui.nav.Section
import photopher.ui.photoSummary
import photopher.ui.shell.ActionMessage
import photopher.ui.shell.DoublePressGuard
import photopher.ui.shell.MessagesState
import photopher.ui.snapshotOf
import java.time.Instant
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class AlbumFlowTest {
    private val holiday = album(1, "Holiday", 2, 3)
    private val pets = album(2, "Pets")

    private class Rig(
        val albums: FakeAlbums,
        val lock: MutableStateFlow<LockState>,
        val nav: NavState,
        val messages: MessagesState,
        val problems: List<String>,
        val flow: AlbumFlow,
    ) {
        val adding: AlbumDialog.AddPhoto get() = assertIs<AlbumDialog.AddPhoto>(flow.dialog.value)
        val naming: AlbumDialog.NameIt get() = assertIs<AlbumDialog.NameIt>(flow.dialog.value)
        fun type(name: String) = naming.name.edit(TextFieldValue(name))
    }

    /** With photo 1 open in the photo view when [open] is set. */
    private fun TestScope.rig(vararg list: Album, open: Boolean = true): Rig {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val snapshot = MutableStateFlow(snapshotOf(1, folders = listOf(folderNode(10, "C:\\Pictures")), photos = listOf(photoSummary(1, 10, "a.jpg"))))
        val nav = NavState(snapshot, Grouping(Locale.ENGLISH), dispatcher, backgroundScope, ShowBy.FOLDER)
        val albums = FakeAlbums()
        val lock = MutableStateFlow<LockState>(LockState.Idle)
        val messages = MessagesState()
        val problems = mutableListOf<String>()
        val flow = AlbumFlow(albums, MutableStateFlow(list.toList()), nav, messages, DoublePressGuard(backgroundScope), lock, backgroundScope) { problems += it }
        runCurrent()
        if (open) { nav.openPhoto(PhotoId(1)); runCurrent() }
        return Rig(albums, lock, nav, messages, problems, flow)
    }

    /** Long enough that the next press is one of its own. */
    private fun TestScope.laterOn() { runCurrent(); advanceTimeBy(DoublePressGuard.HOLD_MILLIS + 1); runCurrent() }

    private fun added(name: String, album: Long) = ActionMessage.AddedToAlbum(name, AlbumPlace(AlbumId(album), PhotoId(1)))

    // ---- New album, from the side bar ----

    @Test
    fun `a new album opens an empty name box, and making it goes to the album with no message`() = runTest {
        val r = rig(holiday)
        r.flow.newAlbum()
        assertEquals("", r.naming.name.field.text)
        assertFalse(r.naming.mainEnabled)
        r.type(" Garden ")
        r.flow.confirm()
        assertNull(r.flow.dialog.value, "it closes before the album is saved")
        runCurrent()
        assertEquals(listOf("make Garden with null"), r.albums.calls)
        assertEquals(Section.Album(AlbumId(77)), r.nav.section.value)
        assertNull(r.nav.photo.value, "she was looking at a photo")
        assertNull(r.messages.action.value)
    }

    @Test
    fun `a name already used, or none, makes nothing and keeps the dialog`() = runTest {
        val r = rig(holiday)
        r.flow.newAlbum()
        r.flow.confirm(); runCurrent()
        r.type("holiday")
        assertEquals(NameReason.Taken("Holiday"), r.naming.name.reason)
        r.flow.confirm(); runCurrent()
        assertIs<AlbumDialog.NameIt>(r.flow.dialog.value)
        assertEquals(emptyList(), r.albums.calls)
    }

    @Test
    fun `cancel makes nothing and stays where she is`() = runTest {
        val r = rig(holiday)
        r.flow.newAlbum()
        r.type("Garden")
        r.flow.dismiss(); runCurrent()
        assertNull(r.flow.dialog.value)
        assertEquals(emptyList(), r.albums.calls)
        assertEquals(Section.MyPhotos, r.nav.section.value)
    }

    // ---- Adding the open photo ----

    @Test
    fun `the list has every album with its count, and marks those that already hold the photo`() = runTest {
        val r = rig(album(1, "Holiday", 1, 2, 3), pets)
        r.flow.addPhoto(PhotoId(1))
        assertEquals(
            listOf(AlbumChoice(AlbumId(1), "Holiday", 3, holdsIt = true), AlbumChoice(AlbumId(2), "Pets", 0, holdsIt = false)), r.adding.albums,
        )
        laterOn()
        r.flow.choose(r.adding.albums[0]); runCurrent()
        assertEquals(emptyList(), r.albums.calls, "already in it")
        assertIs<AlbumDialog.AddPhoto>(r.flow.dialog.value)
    }

    @Test
    fun `choosing an album closes the dialog, adds the photo and says so`() = runTest {
        val r = rig(holiday, pets)
        r.flow.addPhoto(PhotoId(1)); laterOn()
        r.flow.choose(r.adding.albums[0])
        assertNull(r.flow.dialog.value)
        runCurrent()
        assertEquals(listOf("add 1 to 1"), r.albums.calls)
        assertEquals(added("Holiday", 1), r.messages.action.value)
        assertEquals(PhotoId(1), r.nav.photo.value?.photo, "she stays on the photo")
    }

    @Test
    fun `cancelling the list adds nothing and says nothing`() = runTest {
        val r = rig(holiday)
        r.flow.addPhoto(PhotoId(1)); laterOn()
        r.flow.dismiss(); runCurrent()
        assertNull(r.flow.dialog.value)
        assertEquals(emptyList(), r.albums.calls)
        assertNull(r.messages.action.value)
    }

    @Test
    fun `a new album from the list is made with the photo in one save, and she stays on the photo`() = runTest {
        val r = rig(holiday)
        r.flow.addPhoto(PhotoId(1)); laterOn()
        r.flow.newAlbumForPhoto(); laterOn()
        r.type("Garden")
        r.flow.confirm(); runCurrent()
        assertEquals(listOf("make Garden with 1"), r.albums.calls)
        assertEquals(added("Garden", 77), r.messages.action.value)
        assertEquals(PhotoId(1), r.nav.photo.value?.photo)
        assertEquals(Section.MyPhotos, r.nav.section.value)
    }

    @Test
    fun `cancelling the new album from the list closes both, with nothing added`() = runTest {
        val r = rig(holiday)
        r.flow.addPhoto(PhotoId(1)); laterOn()
        r.flow.newAlbumForPhoto(); laterOn()
        r.flow.dismiss(); runCurrent()
        assertNull(r.flow.dialog.value)
        assertEquals(emptyList(), r.albums.calls)
    }

    @Test
    fun `a photo that can't be added any more gives no message`() = runTest {
        val r = rig(holiday)
        r.albums.changesAnything = false
        r.flow.addPhoto(PhotoId(1)); laterOn()
        r.flow.choose(r.adding.albums[0]); laterOn()
        assertNull(r.messages.action.value)
        r.flow.addPhoto(PhotoId(1)); laterOn()
        r.flow.newAlbumForPhoto(); laterOn()
        r.type("Garden")
        r.flow.confirm(); runCurrent()
        assertNull(r.messages.action.value)
    }

    @Test
    fun `only the photo open now can be added, not one just left`() = runTest {
        val r = rig(holiday)
        r.flow.addPhoto(PhotoId(2))
        assertNull(r.flow.dialog.value)
    }

    // ---- Double-clicks, locks and saves on their way ----

    @Test
    fun `the second click of a double-click never chooses an album, nor presses what the dialog covered`() = runTest {
        val r = rig(holiday)
        r.flow.addPhoto(PhotoId(1))
        r.flow.choose(r.adding.albums[0])
        r.flow.newAlbumForPhoto(); runCurrent()
        assertIs<AlbumDialog.AddPhoto>(r.flow.dialog.value)
        laterOn()
        r.flow.choose(r.adding.albums[0]); runCurrent()
        r.flow.undo(assertIs<ActionMessage.AddedToAlbum>(r.messages.action.value)); runCurrent()
        assertEquals(listOf("add 1 to 1"), r.albums.calls)
    }

    @Test
    fun `nothing opens during a lock, or while a dialog is open`() = runTest {
        val r = rig(holiday)
        r.lock.value = LockState.Locked(LockKind.STARTUP_CHECK, 0, 0, Instant.EPOCH)
        r.flow.newAlbum()
        r.flow.addPhoto(PhotoId(1))
        assertNull(r.flow.dialog.value)
        r.lock.value = LockState.Idle
        laterOn()
        r.flow.newAlbum()
        r.flow.addPhoto(PhotoId(1))
        assertIs<AlbumDialog.NameIt>(r.flow.dialog.value)
    }

    @Test
    fun `no other album is named while one is being saved, as its name is not in the list yet`() = runTest {
        val r = rig()
        val gate = CompletableDeferred<Unit>()
        r.albums.answer = { gate.await(); SaveResult.Ok(Unit) }
        r.flow.newAlbum()
        r.type("Garden")
        r.flow.confirm(); laterOn()
        r.flow.newAlbum()
        assertNull(r.flow.dialog.value)
        gate.complete(Unit); laterOn()
        r.flow.newAlbum()
        assertIs<AlbumDialog.NameIt>(r.flow.dialog.value)
    }

    // ---- Undo ----

    @Test
    fun `undo takes the photo out of that album and the message goes, a double-click counting once`() = runTest {
        val r = rig(holiday)
        r.messages.showAction(added("Holiday", 1))
        r.flow.undo(added("Holiday", 1))
        r.flow.undo(added("Holiday", 1)); runCurrent()
        assertEquals(listOf("undo 1 in 1"), r.albums.calls)
        assertNull(r.messages.action.value)
    }

    @Test
    fun `undo works after she has moved elsewhere, and leaves her there`() = runTest {
        val r = rig(holiday)
        r.messages.showAction(added("Holiday", 1))
        r.nav.goToLeftOut()
        r.flow.undo(added("Holiday", 1)); runCurrent()
        assertEquals(listOf("undo 1 in 1"), r.albums.calls)
        assertEquals(Section.LeftOut, r.nav.section.value)
    }

    // ---- Renaming the album on screen ----

    private val Rig.renaming get() = assertIs<AlbumDialog.Rename>(flow.dialog.value)
    private val Rig.deleting get() = assertIs<AlbumDialog.Delete>(flow.dialog.value)

    /** In [holiday], from the side bar. */
    private fun TestScope.inHoliday(vararg list: Album): Rig = rig(*list, open = false).also { it.nav.goToAlbum(AlbumId(1)); runCurrent() }

    @Test
    fun `renaming opens with the name filled in and selected, and saves the new one with no message`() = runTest {
        val r = inHoliday(holiday, pets)
        r.flow.rename(AlbumId(1)); laterOn()
        assertEquals(TextFieldValue("Holiday", TextRange(0, 7)), r.renaming.name.field)
        r.renaming.name.edit(TextFieldValue(" Summer "))
        r.flow.confirm()
        assertNull(r.flow.dialog.value)
        runCurrent()
        assertEquals(listOf("rename 1 to Summer"), r.albums.calls)
        assertNull(r.messages.action.value)
        assertEquals(Section.Album(AlbumId(1)), r.nav.section.value)
    }

    @Test
    fun `an album can't take another album's name or none, but can keep its own or change its capitals`() = runTest {
        val r = inHoliday(holiday, pets)
        r.flow.rename(AlbumId(1)); laterOn()
        assertTrue(r.renaming.mainEnabled, "its own name is not taken")
        for ((name, reason) in listOf(" PETS " to NameReason.Taken("Pets"), "  " to NameReason.Empty)) {
            r.renaming.name.edit(TextFieldValue(name))
            assertEquals(reason, r.renaming.name.reason)
            r.flow.confirm(); runCurrent()
            assertEquals(emptyList(), r.albums.calls)
        }
        r.renaming.name.edit(TextFieldValue("HOLIDAY"))
        r.flow.confirm(); runCurrent()
        assertEquals(listOf("rename 1 to HOLIDAY"), r.albums.calls)
    }

    @Test
    fun `a message showing while its album is renamed keeps the old name, and its undo works`() = runTest {
        val r = inHoliday(holiday)
        r.messages.showAction(added("Holiday", 1))
        r.flow.rename(AlbumId(1)); laterOn()
        r.renaming.name.edit(TextFieldValue("Summer"))
        r.flow.confirm(); laterOn()
        assertEquals(added("Holiday", 1), r.messages.action.value)
        r.flow.undo(added("Holiday", 1)); runCurrent()
        assertEquals(listOf("rename 1 to Summer", "undo 1 in 1"), r.albums.calls)
    }

    // ---- Deleting the album on screen ----

    @Test
    fun `deleting asks first, with the name and the number of photos shown, and cancel deletes nothing`() = runTest {
        val r = inHoliday(holiday)
        r.flow.delete(AlbumId(1)); laterOn()
        assertEquals(AlbumDialog.Delete(AlbumId(1), "Holiday", 2), r.deleting)
        r.flow.dismiss(); runCurrent()
        assertNull(r.flow.dialog.value)
        assertEquals(emptyList(), r.albums.calls)
        assertEquals(Section.Album(AlbumId(1)), r.nav.section.value)
    }

    @Test
    fun `once deleted she is in My photos, and the message replaces one with an undo`() = runTest {
        val r = inHoliday(holiday)
        r.messages.showAction(added("Holiday", 1))
        r.flow.delete(AlbumId(1)); laterOn()
        r.flow.confirm()
        assertNull(r.flow.dialog.value)
        runCurrent()
        assertEquals(listOf("delete 1"), r.albums.calls)
        assertEquals(Section.MyPhotos, r.nav.section.value)
        assertEquals(ActionMessage.AlbumDeleted("Holiday", 2), r.messages.action.value)
    }

    @Test
    fun `if she has gone elsewhere before the album is deleted she stays there`() = runTest {
        val r = inHoliday(holiday, pets)
        r.flow.delete(AlbumId(1)); laterOn()
        r.flow.confirm()
        r.nav.goToAlbum(AlbumId(2)); runCurrent()
        assertEquals(Section.Album(AlbumId(2)), r.nav.section.value)
        assertEquals(ActionMessage.AlbumDeleted("Holiday", 2), r.messages.action.value)
    }

    @Test
    fun `the second click of a double-click on delete album in the album deletes nothing`() = runTest {
        val r = inHoliday(holiday)
        r.flow.delete(AlbumId(1))
        r.flow.confirm(); runCurrent()
        assertEquals(emptyList(), r.albums.calls)
        assertEquals(AlbumDialog.Delete(AlbumId(1), "Holiday", 2), r.deleting)
    }

    @Test
    fun `neither renaming nor deleting opens for an album not in the library, or during a lock`() = runTest {
        val r = inHoliday(holiday)
        r.flow.rename(AlbumId(5)); laterOn()
        r.flow.delete(AlbumId(5)); laterOn()
        assertNull(r.flow.dialog.value)
        r.lock.value = LockState.Locked(LockKind.STARTUP_CHECK, 0, 0, Instant.EPOCH)
        r.flow.rename(AlbumId(1)); laterOn()
        r.flow.delete(AlbumId(1)); laterOn()
        assertNull(r.flow.dialog.value)
    }

    // ---- Saves that fail ----

    @Test
    fun `a rename or a deletion that can't be saved changes nothing on screen and is reported once`() = runTest {
        for (failure in failures) {
            val r = inHoliday(holiday)
            r.messages.showAction(added("Holiday", 1))
            r.albums.answer = failure
            r.flow.rename(AlbumId(1)); laterOn()
            r.renaming.name.edit(TextFieldValue("Summer"))
            r.flow.confirm(); laterOn()
            assertEquals(1, r.problems.size)
            r.flow.delete(AlbumId(1)); laterOn()
            r.flow.confirm(); laterOn()
            assertEquals(2, r.problems.size)
            assertNull(r.flow.dialog.value)
            assertEquals(Section.Album(AlbumId(1)), r.nav.section.value)
            assertEquals(added("Holiday", 1), r.messages.action.value)
        }
    }

    private val failures = listOf<suspend () -> SaveResult<Unit>>({ SaveResult.DiskFull }, { error("broken") })

    @Test
    fun `an add or a new album that can't be saved closes its dialog, changes nothing and is reported once`() = runTest {
        for (failure in failures) {
            val r = rig(holiday)
            r.albums.answer = failure
            r.flow.addPhoto(PhotoId(1)); laterOn()
            r.flow.choose(r.adding.albums[0]); laterOn()
            assertEquals(1, r.problems.size)
            r.flow.newAlbum()
            r.type("Garden")
            r.flow.confirm(); laterOn()
            assertEquals(2, r.problems.size)
            assertNull(r.flow.dialog.value)
            assertNull(r.messages.action.value)
            assertEquals(Section.MyPhotos, r.nav.section.value)
            assertEquals(PhotoId(1), r.nav.photo.value?.photo)
        }
    }

    @Test
    fun `an undo that can't be saved keeps its message, so it can be tried again`() = runTest {
        for (failure in failures) {
            val r = rig(holiday)
            r.messages.showAction(added("Holiday", 1))
            r.albums.answer = failure
            r.flow.undo(added("Holiday", 1)); laterOn()
            assertEquals(added("Holiday", 1), r.messages.action.value)
            assertEquals(1, r.problems.size)
            r.albums.answer = { SaveResult.Ok(Unit) }
            r.flow.undo(added("Holiday", 1)); runCurrent()
            assertNull(r.messages.action.value)
        }
    }
}
