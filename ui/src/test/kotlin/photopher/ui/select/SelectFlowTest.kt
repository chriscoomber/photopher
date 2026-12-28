package photopher.ui.select

import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import photopher.core.album.AlbumId
import photopher.core.album.AlbumPlace
import photopher.core.grouping.Grouping
import photopher.core.grouping.ShowBy
import photopher.core.photo.PhotoId
import photopher.ui.folderNode
import photopher.ui.nav.NavState
import photopher.ui.nav.Section
import photopher.ui.photoSummary
import photopher.ui.shell.ActionMessage
import photopher.ui.shell.MessagesState
import photopher.ui.snapshotOf

@OptIn(ExperimentalCoroutinesApi::class)
class SelectFlowTest {
    private class Rig(val nav: NavState, val messages: MessagesState, val flow: SelectFlow) {
        val ticked get() = flow.photos.value
        val message get() = messages.action.value
    }

    private fun TestScope.rig(): Rig {
        val snapshot = MutableStateFlow(
            snapshotOf(1, folders = listOf(folderNode(10, "C:\\Pictures")), photos = (1L..5L).map { photoSummary(it, 10, "p$it.jpg") }),
        )
        val nav = NavState(snapshot, Grouping(Locale.ENGLISH), StandardTestDispatcher(testScheduler), backgroundScope, ShowBy.FOLDER)
        val messages = MessagesState()
        val flow = SelectFlow(SelectionState(snapshot, backgroundScope), nav, messages)
        runCurrent()
        return Rig(nav, messages, flow)
    }

    private fun ids(vararg ids: Long) = ids.map(::PhotoId).toSet()

    @Test
    fun `Select starts with nothing ticked, and a long-click with that photo ticked`() = runTest {
        rig().run { flow.select(); assertEquals(emptySet(), ticked) }
        rig().run { flow.longPressed(PhotoId(2)); assertEquals(ids(2), ticked) }
    }

    @Test
    fun `a press opens the photo, and while selecting ticks or unticks it instead`() = runTest {
        val r = rig()
        var opened = 0
        r.flow.pressed(PhotoId(1)) { opened++ }
        assertEquals(1, opened)
        assertNull(r.ticked)
        r.flow.select()
        r.flow.pressed(PhotoId(1)) { opened++ }
        assertEquals(ids(1), r.ticked)
        r.flow.pressed(PhotoId(1)) { opened++ }
        assertEquals(emptySet(), r.ticked)
        assertEquals(1, opened)
    }

    @Test
    fun `a long-click while selecting ticks or unticks like any click`() = runTest {
        val r = rig()
        r.flow.select()
        r.flow.pressed(PhotoId(1)) {}
        r.flow.longPressed(PhotoId(2))
        assertEquals(ids(1, 2), r.ticked)
        r.flow.longPressed(PhotoId(1))
        assertEquals(ids(2), r.ticked)
    }

    @Test
    fun `stopping with photos ticked says so, and undo brings them back`() = runTest {
        val r = rig()
        r.flow.longPressed(PhotoId(1))
        r.flow.pressed(PhotoId(2)) {}
        r.flow.stop()
        assertNull(r.ticked)
        val message = ActionMessage.StoppedSelecting(ids(1, 2))
        assertEquals(message, r.message)
        r.flow.undoStop(message)
        assertEquals(ids(1, 2), r.ticked)
        assertNull(r.message)
    }

    @Test
    fun `stopping with nothing ticked, or when not selecting, says nothing and leaves another message`() = runTest {
        val r = rig()
        r.messages.showAction(ActionMessage.Copied)
        r.flow.stop()
        r.flow.select()
        r.flow.stop()
        assertNull(r.ticked)
        assertEquals(ActionMessage.Copied, r.message)
    }

    @Test
    fun `starting again removes a message whose undo would bring an old selection back, and no other`() = runTest {
        val added = ActionMessage.SelectionAdded("Holiday", AlbumId(1), ids(1), 0, ids(1))
        for (starts in listOf<SelectFlow.() -> Unit>({ select() }, { longPressed(PhotoId(3)) })) {
            for (old in listOf(ActionMessage.StoppedSelecting(ids(1)), added)) {
                val r = rig()
                r.messages.showAction(old)
                r.flow.starts()
                assertNull(r.message)
            }
            val r = rig()
            val single = ActionMessage.AddedToAlbum("Holiday", AlbumPlace(AlbumId(1), PhotoId(1)))
            r.messages.showAction(single)
            r.flow.starts()
            assertEquals(single, r.message)
        }
    }

    @Test
    fun `bringing a selection back goes to My photos from the photo view and the images left out, and stays elsewhere`() = runTest {
        val album = Section.Album(AlbumId(1))
        val places = listOf<Pair<NavState.() -> Unit, Section>>(
            Pair({ openPhoto(PhotoId(1)) }, Section.MyPhotos),
            Pair({ goToAlbum(AlbumId(1)); openAlbumPhoto(PhotoId(1)) }, Section.MyPhotos),
            Pair({ goToLeftOut() }, Section.MyPhotos),
            Pair({ goToAlbum(AlbumId(1)) }, album),
            Pair({}, Section.MyPhotos),
        )
        for ((go, expected) in places) {
            val r = rig()
            r.nav.go()
            r.flow.bringBack(ids(1, 2))
            assertEquals(expected, r.nav.section.value)
            assertNull(r.nav.photo.value)
            assertEquals(ids(1, 2), r.ticked)
        }
    }

    @Test
    fun `undo keeps My photos' place`() = runTest {
        val r = rig()
        assertFalse(r.flow.photos.value != null)
        r.nav.goToLeftOut()
        r.flow.undoStop(ActionMessage.StoppedSelecting(ids(1)))
        assertTrue(r.nav.atTopLevel)
        assertEquals(Section.MyPhotos, r.nav.section.value)
    }
}
