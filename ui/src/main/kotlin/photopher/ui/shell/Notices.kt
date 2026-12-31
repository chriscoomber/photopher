package photopher.ui.shell

import photopher.core.place.TrackedFolderId

/**
 * Every kind of notice, in the fixed order notices stack in, top to bottom: problems in Photopher itself, then what
 * happened to what the user was doing, then what the user asked for, then problems found in the user's files. The
 * first ones can explain everything below them. Most kinds arrive with later screens; the order is one rule, so it
 * is complete here.
 */
enum class NoticeKind {
    INFORMATION_REPAIRED,
    STOPPED_LAST_TIME,
    DISK_FULL,
    WORK_STOPPED,
    OPEN_PHOTO_REMOVED,
    PHOTO_FILE_GONE,
    GROUP_GONE,
    SELECTION_CHANGED,
    FOLDER_ADDED,
    LOOKED_FOR_NEW_PHOTOS,
    ITEMS_SKIPPED,
    ORIGINAL_NOT_CHANGED,
}

/**
 * A notice: news the user didn't cause, or the end of work that took a while. It stays until its **OK**. Two equal
 * notices are the same notice, which is never shown twice at once, so implementations are data classes or data objects.
 *
 * Sealed, so the message bar's `when` over notices must give each one a row: a new notice without one fails to
 * compile instead of failing in the window.
 */
sealed interface Notice {
    /** Where it goes in the stack. */
    val kind: NoticeKind
}

/**
 * The photo [fileName] she had open went away during a lock: its file is gone, or a different one is in its place. [album] is the name of the
 * album she had opened it from, where it is no longer shown either; null when it was opened from My photos.
 */
data class OpenPhotoRemovedNotice(val fileName: String, val album: String?) : Notice {
    override val kind: NoticeKind get() = NoticeKind.OPEN_PHOTO_REMOVED
}

/** What she did with a photo when its file turned out to have gone. */
enum class PhotoUse {
    /** Opened it, from its tile. */
    OPEN,

    /** Stepped to it, or was looking at it when it was read again. */
    SHOW,

    /** Copied it. */
    COPY,
}

/**
 * The file of photo [fileName] turned out to have gone when she did [use] with it, without a lock. [album] is as for
 * [OpenPhotoRemovedNotice]. Only the last such photo has one.
 */
data class PhotoFileGoneNotice(val fileName: String, val use: PhotoUse, val album: String?) : Notice {
    override val kind: NoticeKind get() = NoticeKind.PHOTO_FILE_GONE
}

/** The group of My photos she was in went, during a lock or with a photo found gone: none of its photos is left, at any depth. */
data object GroupEmptiedNotice : Notice {
    override val kind: NoticeKind get() = NoticeKind.GROUP_GONE
}

/** The end of an added folder's first look: [name] is its name in Photopher, [outcome] what was found. */
data class FolderAddedNotice(val folder: TrackedFolderId, val name: String, val outcome: Outcome) : Notice {
    override val kind: NoticeKind get() = NoticeKind.FOLDER_ADDED

    /** What the look found, which decides the words and whether **Show them** or **Check them** is offered. */
    sealed interface Outcome

    /** [photos] photos (more than none) are in the folder now: every photo its group shows. */
    data class Found(val photos: Int) : Outcome

    /** No photos, but [images] images (more than none) that were left out because they don't look like photos. */
    data class OnlyLeftOut(val images: Int) : Outcome

    /** No photos or images at all. */
    data object NothingFound : Outcome

    /** The folder lies inside the tracked folder [outer], called [outerName], whose walk already reaches it. */
    data class AlreadyInside(val outer: TrackedFolderId, val outerName: String) : Outcome
}

/** The end of a look for new photos the user asked for: what the [outcome] was. Only the last look has one. */
data class LookedForNewPhotosNotice(val outcome: Outcome) : Notice {
    override val kind: NoticeKind get() = NoticeKind.LOOKED_FOR_NEW_PHOTOS

    /** What came of the look. */
    sealed interface Outcome {
        /**
         * It found [newPhotos] and left out [newLeftOut] more images, either perhaps none. [notReached] are the names of the chosen
         * folders it couldn't look in, or not to the end, A to Z, perhaps none. They are all of them only when it found something before the last went away.
         */
        data class Looked(val newPhotos: Int, val newLeftOut: Int, val notReached: List<String>) : Outcome

        /** No folder could be reached, and nothing was found. */
        data object NothingReached : Outcome
    }
}

/** The rule notices stack by, kept apart from [Notice] so it can be checked for every kind before each has a notice. */
object NoticeStack {
    /**
     * [shown] with [added] put in its place: after every notice whose kind ([kindOf]) comes before or with its own,
     * so notices of one kind keep the order they came in. Unchanged when an equal notice is already shown.
     */
    fun <T> with(shown: List<T>, added: T, kindOf: (T) -> NoticeKind): List<T> =
        if (added in shown) shown
        // A stable sort: notices of one kind keep the order they came in.
        else (shown + added).sortedBy { kindOf(it).ordinal }
}

/** One row of the message bar, in stacking order: a notice, or the action message, which always comes last. */
sealed interface MessageSlot {
    /** A notice's row. */
    data class OfNotice(val notice: Notice) : MessageSlot

    /** The action message's row. */
    data class OfAction(val message: ActionMessage) : MessageSlot

    companion object {
        /** The rows to show: the [notices] in their order, then the [action] message if there is one. */
        fun stackOf(notices: List<Notice>, action: ActionMessage?): List<MessageSlot> =
            notices.map(::OfNotice) + listOfNotNull(action?.let(::OfAction))
    }
}
