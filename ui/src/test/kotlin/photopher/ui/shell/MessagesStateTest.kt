package photopher.ui.shell

import photopher.core.photo.PhotoId
import photopher.core.place.TrackedFolderId
import photopher.core.photo.Verdict
import photopher.core.ports.ChoiceMade
import photopher.services.review.Mark
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class MessagesStateTest {
    @Test
    fun `starts with no message`() {
        assertNull(MessagesState().action.value)
    }

    @Test
    fun `an action message shows until OK`() {
        val messages = MessagesState()
        messages.showAction(ActionMessage.Copied)
        assertEquals(ActionMessage.Copied, messages.action.value)
        messages.ok()
        assertNull(messages.action.value)
    }

    @Test
    fun `a new action message replaces the one showing, so only one is ever shown`() {
        val messages = MessagesState()
        messages.showAction(ActionMessage.Copied)
        messages.showAction(ActionMessage.CantCopy(CantCopyReason.DAMAGED))
        assertEquals(ActionMessage.CantCopy(CantCopyReason.DAMAGED), messages.action.value)
    }

    private fun takenOut(id: Long) =
        ActionMessage.TakenOut("IMG_$id.PNG", Mark(listOf(ChoiceMade(PhotoId(id), before = null, now = Verdict.LEFT_OUT))))

    @Test
    fun `a message whose own button did its work goes, but not one that has taken its place`() {
        val messages = MessagesState()
        messages.showAction(takenOut(1))
        messages.dismissAction(takenOut(1))
        assertNull(messages.action.value)
        messages.showAction(takenOut(2))
        messages.dismissAction(takenOut(1))
        assertEquals(takenOut(2), messages.action.value)
    }

    @Test
    fun `the message for a photo taken out goes when that image is marked elsewhere, and only then`() {
        val messages = MessagesState()
        messages.showAction(takenOut(1))
        messages.imagesMarked(setOf(PhotoId(2), PhotoId(3)))
        assertEquals(takenOut(1), messages.action.value)
        messages.imagesMarked(setOf(PhotoId(1), PhotoId(2)))
        assertNull(messages.action.value)
        messages.showAction(ActionMessage.Copied)
        messages.imagesMarked(setOf(PhotoId(1)))
        assertEquals(ActionMessage.Copied, messages.action.value)
    }

    @Test
    fun `stopping to use a folder replaces the message showing, and takes away what was said of adding that folder or of its photos being inside it`() {
        val pictures = TrackedFolderId(1)
        fun added(folder: Long, outcome: FolderAddedNotice.Outcome) = FolderAddedNotice(TrackedFolderId(folder), "Folder $folder", outcome)
        val messages = MessagesState()
        messages.showAction(takenOut(1))
        val others = listOf(added(4, FolderAddedNotice.Found(1)), added(5, FolderAddedNotice.AlreadyInside(TrackedFolderId(4), "Pictures")))
        for (notice in others + added(1, FolderAddedNotice.Found(3)) + added(3, FolderAddedNotice.AlreadyInside(pictures, "Name before"))) messages.addNotice(notice)
        messages.folderStopped(pictures, "Pictures")
        assertEquals(ActionMessage.FolderStopped("Pictures"), messages.action.value)
        assertEquals<List<Notice>>(others, messages.notices.value)
        messages.ok()
        assertNull(messages.action.value)
    }
}
