package photopher.ui.shell

import photopher.core.place.TrackedFolderId
import kotlin.test.Test
import kotlin.test.assertEquals

class NoticesTest {
    /** A notice of any kind, standing in for those later features raise. */
    private data class SomeNotice(override val kind: NoticeKind, val about: String = "") : Notice

    private val added = FolderAddedNotice(TrackedFolderId(1), "Holidays", FolderAddedNotice.Found(340))

    @Test
    fun `starts with no notice`() {
        assertEquals(emptyList(), MessagesState().notices.value)
    }

    @Test
    fun `a notice stays until its OK, whatever else happens`() {
        val messages = MessagesState()
        messages.addNotice(added)
        messages.showAction(ActionMessage.Copied)
        messages.ok()
        messages.addNotice(SomeNotice(NoticeKind.ITEMS_SKIPPED))
        assertEquals(listOf<Notice>(added, SomeNotice(NoticeKind.ITEMS_SKIPPED)), messages.notices.value)
        messages.dismiss(added)
        assertEquals(listOf<Notice>(SomeNotice(NoticeKind.ITEMS_SKIPPED)), messages.notices.value)
    }

    @Test
    fun `the same notice is never shown twice at once`() {
        val messages = MessagesState()
        messages.addNotice(added)
        messages.addNotice(added.copy())
        assertEquals(listOf<Notice>(added), messages.notices.value)
    }

    @Test
    fun `the same notice can show again once its OK was pressed`() {
        val messages = MessagesState()
        messages.addNotice(added)
        messages.dismiss(added)
        messages.addNotice(added)
        assertEquals(listOf<Notice>(added), messages.notices.value)
    }

    @Test
    fun `two different notices of one kind both show, in the order they came`() {
        val messages = MessagesState()
        val other = added.copy(folder = TrackedFolderId(2), name = "Scans")
        messages.addNotice(added)
        messages.addNotice(other)
        assertEquals(listOf<Notice>(added, other), messages.notices.value)
    }

    @Test
    fun `notices stack in the fixed order, whatever order they come in`() {
        val messages = MessagesState()
        NoticeKind.entries.reversed().forEach { messages.addNotice(SomeNotice(it)) }
        assertEquals(NoticeKind.entries.toList(), messages.notices.value.map { it.kind })
    }

    @Test
    fun `the fixed order puts problems in Photopher first, then what happened to what she was doing, then what she asked for, then problems in her files`() {
        assertEquals(
            listOf(
                NoticeKind.INFORMATION_REPAIRED, NoticeKind.STOPPED_LAST_TIME, NoticeKind.DISK_FULL, NoticeKind.WORK_STOPPED,
                NoticeKind.OPEN_PHOTO_REMOVED, NoticeKind.PHOTO_FILE_GONE, NoticeKind.GROUP_GONE, NoticeKind.FOLDER_GONE,
                NoticeKind.SELECTION_CHANGED,
                NoticeKind.FOLDER_ADDED, NoticeKind.LOOKED_FOR_NEW_PHOTOS,
                NoticeKind.ITEMS_SKIPPED, NoticeKind.ORIGINAL_NOT_CHANGED,
            ),
            NoticeKind.entries.toList(),
        )
    }

    @Test
    fun `a folder-added notice is of the folder-added kind`() {
        assertEquals(NoticeKind.FOLDER_ADDED, added.kind)
    }

    @Test
    fun `the action message is kept apart from the notices, so it always sits below them`() {
        val messages = MessagesState()
        messages.showAction(ActionMessage.Copied)
        messages.addNotice(added)
        assertEquals(listOf<Notice>(added), messages.notices.value)
        assertEquals(ActionMessage.Copied, messages.action.value)
        assertEquals(
            listOf<MessageSlot>(MessageSlot.OfNotice(added), MessageSlot.OfAction(ActionMessage.Copied)),
            MessageSlot.stackOf(messages.notices.value, messages.action.value),
        )
    }
}
