package photopher.ui.shell

import photopher.core.album.AlbumId
import photopher.core.grouping.GroupKey
import photopher.core.grouping.Grouping
import photopher.core.grouping.ShowBy
import photopher.core.library.LibrarySnapshot
import photopher.core.library.PhotoSummary
import photopher.core.photo.PhotoId
import photopher.core.place.FolderId
import photopher.core.work.LibraryChange
import photopher.ui.album
import photopher.ui.folderNode
import photopher.ui.nav.OpenPhoto
import photopher.ui.nav.PhotoSource
import photopher.ui.nav.Section
import photopher.ui.nav.Whereabouts
import photopher.ui.photoSummary
import photopher.ui.snapshotOf
import photopher.ui.trackedFolder
import java.time.LocalDateTime
import java.time.Month
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals

/** What is said after a lock, from where she was and what went away. */
class WentAwayRuleTest {
    private val rule = WentAwayRule(Grouping(Locale.ENGLISH))
    private val may: LocalDateTime = LocalDateTime.of(2021, 5, 1, 12, 0)
    private val june: LocalDateTime = LocalDateTime.of(2021, 6, 1, 12, 0)

    /** Pictures (10) holds Holidays (11), which holds photos 1 and 2 (May) and Beach (12) with photo 3 (June). */
    private val one = photoSummary(1, 11, "One.jpg", may)
    private val two = photoSummary(2, 11, "Two.jpg", may)
    private val three = photoSummary(3, 12, "Three.jpg", june)
    private val holidays = folder(11)

    private fun folder(id: Long) = GroupKey.Folder(FolderId(id))

    private fun library(vararg photos: PhotoSummary): LibrarySnapshot = snapshotOf(
        5, listOf(trackedFolder(1, "C:\\Pictures", "Pictures")),
        listOf(folderNode(10, "C:\\Pictures"), folderNode(11, "C:\\Pictures\\Holidays", parent = 10), folderNode(12, "C:\\Pictures\\Holidays\\Beach", parent = 11)),
        photos.toList(), listOf(album(7, "Best of")),
    )

    private fun inGroup(key: GroupKey, photo: Long? = null) =
        Whereabouts(Section.MyPhotos, key, photo?.let { OpenPhoto(PhotoSource.Level(key), PhotoId(it)) })

    private fun said(was: Whereabouts, after: LibrarySnapshot, vararg wentAway: PhotoSummary) =
        rule.noticesFor(was, LibraryChange(1, after, wentAway.toList()))

    // ---- The open photo ----

    @Test
    fun `an open photo that went away is named`() {
        assertEquals(listOf<Notice>(OpenPhotoRemovedNotice("One.jpg", album = null)), said(inGroup(holidays, photo = 1), library(two, three), one))
    }

    @Test
    fun `an open photo of an album is named with the album, and the group left behind in My photos is not mentioned`() {
        val was = Whereabouts(Section.Album(AlbumId(7)), folder(12), OpenPhoto(PhotoSource.Album(AlbumId(7)), PhotoId(3)))
        assertEquals(listOf<Notice>(OpenPhotoRemovedNotice("Three.jpg", album = "Best of")), said(was, library(one, two), three))
    }

    @Test
    fun `an open photo of the list of all photos is named, and the emptied list is not a group that went`() {
        assertEquals(listOf<Notice>(OpenPhotoRemovedNotice("One.jpg", null)), said(inGroup(GroupKey.Top(ShowBy.ALL_PHOTOS), photo = 1), library(), one))
    }

    @Test
    fun `other photos that went away say nothing about the open one`() {
        assertEquals(emptyList(), said(inGroup(holidays, photo = 1), library(one, three), two))
    }

    @Test
    fun `an open photo that left by the user's own doing is not mentioned`() {
        assertEquals(emptyList(), said(inGroup(holidays, photo = 1), library(two, three)))
    }

    // ---- The group ----

    @Test
    fun `a group that holds no photos at any depth any more is said to be empty`() {
        for (key in listOf(holidays, GroupKey.Year(2021))) {
            assertEquals(listOf<Notice>(GroupEmptiedNotice), said(inGroup(key), library(), one, two, three), "$key")
        }
        assertEquals(listOf<Notice>(GroupEmptiedNotice), said(inGroup(GroupKey.Month(2021, Month.JUNE)), library(one, two), three))
    }

    @Test
    fun `the open photo comes before its emptied group`() {
        assertEquals(listOf(OpenPhotoRemovedNotice("Three.jpg", null), GroupEmptiedNotice), said(inGroup(folder(12), photo = 3), library(one, two), three))
    }

    @Test
    fun `a folder that lost its own photos and became part of a chain is not empty`() {
        assertEquals(emptyList(), said(inGroup(holidays), library(three), one, two))
    }

    @Test
    fun `a group whose photos were replaced by others in it is not empty`() {
        val other = photoSummary(9, 11, "One.jpg", may)
        assertEquals(emptyList(), said(inGroup(GroupKey.Month(2021, Month.MAY)), library(other, three), one, two))
    }

    @Test
    fun `a group emptied by the user alone is not mentioned, whatever went away elsewhere`() {
        // Beach's photo was taken out by her; another folder's file went.
        assertEquals(emptyList(), said(inGroup(folder(12)), library(two), one))
    }

    @Test
    fun `the group of a folder no longer used is not mentioned`() {
        assertEquals(emptyList(), said(inGroup(holidays), snapshotOf(5), one, two, three))
    }

    @Test
    fun `an emptied group is not mentioned when she was elsewhere, an album included`() {
        for (section in listOf(Section.Folders, Section.Settings, Section.LeftOut, Section.Album(AlbumId(7)))) {
            assertEquals(emptyList(), said(Whereabouts(section, holidays, photo = null), library(), one, two, three), "$section")
        }
    }

    @Test
    fun `nothing went away, so nothing is said`() {
        assertEquals(emptyList(), rule.noticesFor(inGroup(holidays, photo = 1), LibraryChange.NONE))
    }
}
