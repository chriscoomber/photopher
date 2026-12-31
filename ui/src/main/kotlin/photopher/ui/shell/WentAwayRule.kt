package photopher.ui.shell

import photopher.core.grouping.Grouping
import photopher.core.work.LibraryChange
import photopher.ui.nav.PhotoSource
import photopher.ui.nav.Section
import photopher.ui.nav.Whereabouts

/**
 * Decides what a lock, or a photo found gone without one, took away from under the user, from where she was before it and what it did to the library. Pure; its cost can grow with the
 * library, so call it on the CPU context.
 *
 * It goes by the photos whose files took them away, never by what is merely not there any more: what she took out or stopped
 * using herself is not news, whenever it happened.
 */
class WentAwayRule(private val grouping: Grouping) {
    /**
     * The notices after a lock for someone who was at [was], in their order: the open photo removed, then her group emptied ([groupEmptied]).
     */
    fun noticesFor(was: Whereabouts, change: LibraryChange): List<Notice> = listOfNotNull(openPhotoRemoved(was, change), groupEmptied(was, change))

    private fun openPhotoRemoved(was: Whereabouts, change: LibraryChange): Notice? {
        val open = was.photo ?: return null
        val gone = change.wentAway.find { it.id == open.photo } ?: return null
        val album = (open.from as? PhotoSource.Album)?.let { change.after.albums[it.id]?.name }
        return OpenPhotoRemovedNotice(gone.fileName, album)
    }

    /**
     * The notice that the group of someone who was at [was] has been emptied by [change], or null. It counts only when
     * she was in My photos, and only when none of its photos is left at any depth: one that has another path, or has become part of a combined chain, still holds them.
     */
    fun groupEmptied(was: Whereabouts, change: LibraryChange): Notice? {
        if (was.section != Section.MyPhotos) return null
        val lostSome = grouping.holdsAny(change.after, was.group, change.wentAway)
        return GroupEmptiedNotice.takeIf { lostSome && !grouping.holdsAny(change.after, was.group, change.after.photos.values) }
    }
}
