package photopher.ui.shell

import photopher.core.place.TrackedFolderId
import kotlin.test.Test
import kotlin.test.assertEquals

class NoticesTest {
    /** A notice of any kind, standing in for those later features raise, for the stacking rule alone. */
    private data class SomeNotice(val kind: NoticeKind, val about: String = "")

    private fun stack(vararg notices: SomeNotice): List<SomeNotice> =
        notices.fold(emptyList()) { shown, notice -> NoticeStack.with(shown, notice, SomeNotice::kind) }

    private val added = FolderAddedNotice(TrackedFolderId(1), "Holidays", FolderAddedNotice.Found(340))

    @Test
    fun `starts with no notice`() {
        assertEquals(emptyList(), MessagesState().notices.value)
    }

    @Test
    fun `a notice stays until its OK, whatever else happens`() {
        val messages = MessagesState()
        val other = added.copy(folder = TrackedFolderId(2), name = "Scans")
        messages.addNotice(added)
        messages.showAction(ActionMessage.Copied)
        messages.ok()
        messages.addNotice(other)
        assertEquals(listOf<Notice>(added, other), messages.notices.value)
        messages.dismiss(added)
        assertEquals(listOf<Notice>(other), messages.notices.value)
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
        val shown = stack(*NoticeKind.entries.reversed().map(::SomeNotice).toTypedArray())
        assertEquals(NoticeKind.entries.toList(), shown.map { it.kind })
    }

    @Test
    fun `the fixed order puts problems in Photopher first, then what happened to what she was doing, then what she asked for, then problems in her files`() {
        assertEquals(
            listOf(
                NoticeKind.INFORMATION_REPAIRED, NoticeKind.STOPPED_LAST_TIME, NoticeKind.DISK_FULL, NoticeKind.WORK_STOPPED,
                NoticeKind.OPEN_PHOTO_REMOVED, NoticeKind.PHOTO_FILE_GONE, NoticeKind.GROUP_GONE,
                NoticeKind.SELECTION_CHANGED,
                NoticeKind.FOLDER_ADDED, NoticeKind.LOOKED_FOR_NEW_PHOTOS,
                NoticeKind.ITEMS_SKIPPED, NoticeKind.ORIGINAL_NOT_CHANGED,
            ),
            NoticeKind.entries.toList(),
        )
    }

    @Test
    fun `a notice goes after those of its own kind and before those of later kinds`() {
        val first = SomeNotice(NoticeKind.FOLDER_ADDED, "first")
        val second = SomeNotice(NoticeKind.FOLDER_ADDED, "second")
        val skipped = SomeNotice(NoticeKind.ITEMS_SKIPPED)
        val diskFull = SomeNotice(NoticeKind.DISK_FULL)
        assertEquals(listOf(diskFull, first, second, skipped), stack(skipped, first, second, diskFull))
    }

    @Test
    fun `the stacking rule leaves the stack alone for a notice already in it`() {
        val skipped = SomeNotice(NoticeKind.ITEMS_SKIPPED)
        assertEquals(listOf(skipped), stack(skipped, skipped.copy()))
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

    private fun looked(photos: Int) = LookedForNewPhotosNotice(LookedForNewPhotosNotice.Outcome.Looked(photos, 0, emptyList()))

    @Test
    fun `a photo whose file has gone takes the place of the one before, equal or not, and leaves other notices alone`() {
        val messages = MessagesState()
        val removed = OpenPhotoRemovedNotice("a.jpg", null)
        listOf(PhotoFileGoneNotice("a.jpg", PhotoUse.OPEN, null), GroupEmptiedNotice, removed, PhotoFileGoneNotice("b.jpg", PhotoUse.COPY, "Holiday")).forEach(messages::addNotice)
        assertEquals(listOf(removed, PhotoFileGoneNotice("b.jpg", PhotoUse.COPY, "Holiday"), GroupEmptiedNotice), messages.notices.value)
        messages.addNotice(PhotoFileGoneNotice("b.jpg", PhotoUse.COPY, "Holiday"))
        assertEquals(3, messages.notices.value.size)
    }

    @Test
    fun `the end of a look takes the place of the one before, equal or not, and leaves other notices alone`() {
        val messages = MessagesState()
        messages.addNotice(added)
        for (photos in listOf(1, 2, 2)) messages.addNotice(looked(photos))
        assertEquals(listOf(added, looked(2)), messages.notices.value)
    }
}
