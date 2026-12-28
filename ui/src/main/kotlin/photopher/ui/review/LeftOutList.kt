package photopher.ui.review

import photopher.services.review.LeftOutFolder
import photopher.services.review.LeftOutItem

/** What the user has said about a listed image since the screen opened. */
enum class RowMark {
    /** Nothing: it waits to be checked, and its row has the buttons. */
    None,

    /** A photo, with the row's own Undo. */
    Photo,

    /** Not a photo, with the row's own Undo. */
    NotPhoto,

    /** Not a photo, marked together with its folder: the Undo is on the folder's heading. */
    WithFolder,
}

/** One listed image and its [mark]. */
data class LeftOutRow(val item: LeftOutItem, val mark: RowMark)

/** One [folder] of the list with its [rows]. [marked] is how many images its own button marked, null when it marked none. */
data class LeftOutGroup(val folder: LeftOutFolder, val rows: List<LeftOutRow>, val marked: Int?) {
    /** How many of its images wait to be checked. */
    val waiting: Int get() = rows.count { it.mark == RowMark.None }

    /** Whether the heading has the button marking the whole folder: there must be something left to mark. */
    val canMarkAll: Boolean get() = marked == null && waiting > 0
}

/** The list of left-out images. */
sealed interface LeftOutList {
    /** Not read yet: only the heading is drawn. */
    data object Loading : LeftOutList

    /** The [groups] in the order shown, with the rows marked since the screen opened; empty when there is nothing to list. */
    data class Loaded(val groups: List<LeftOutGroup>) : LeftOutList {
        /** How many images wait to be checked; 0 with rows still listed when all have been marked. */
        val waiting: Int = groups.sumOf { it.waiting }

        /** How many folders those images are in. */
        val waitingFolders: Int = groups.count { it.waiting > 0 }
    }
}
