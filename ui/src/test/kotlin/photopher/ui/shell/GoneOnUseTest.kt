package photopher.ui.shell

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Runnable
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import photopher.core.album.AlbumId
import photopher.core.grouping.GroupKey
import photopher.core.grouping.Grouping
import photopher.core.grouping.ShowBy
import photopher.core.library.LibrarySnapshot
import photopher.core.library.PhotoSummary
import photopher.core.photo.PhotoId
import photopher.core.place.FolderId
import photopher.core.ports.SaveResult
import photopher.services.gone.GoneResult
import photopher.ui.FakeGoneFiles
import photopher.ui.RecordingDispatcher
import photopher.ui.album
import photopher.ui.folderNode
import photopher.ui.nav.NavState
import photopher.ui.nav.OpenPhoto
import photopher.ui.nav.PhotoSource
import photopher.ui.photoSummary
import photopher.ui.snapshotOf
import photopher.ui.trackedFolder
import java.time.LocalDateTime
import java.time.Month
import java.util.Locale
import kotlin.coroutines.CoroutineContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class GoneOnUseTest {
    /** Pictures (10) holds photo 1 itself, and Party (11) with photo 2, which is also in the album "Best of" (7). */
    private val photos = listOf(photoSummary(1, 10, "a.jpg"), photoSummary(2, 11, "b.jpg"))
    private val best = AlbumId(7)

    private fun library(version: Long, photos: List<PhotoSummary>): LibrarySnapshot = snapshotOf(
        version, listOf(trackedFolder(1, "C:\\Pictures", "Pictures")), listOf(folderNode(10, "C:\\Pictures"), folderNode(11, "C:\\Pictures\\Party", parent = 10)),
        photos, listOf(album(7, "Best of", *photos.map { it.id.value }.filter { it == 2L }.toLongArray())),
    )

    private class Rig(
        val snapshot: MutableStateFlow<LibrarySnapshot>, val gone: FakeGoneFiles, val nav: NavState, val messages: MessagesState,
        val doublePress: DoublePressGuard, val cpu: RecordingDispatcher, val onUse: GoneOnUse, val problems: List<String>,
    )

    /** Keeps work back until [run]. */
    private class HeldDispatcher : CoroutineDispatcher() {
        private val held = mutableListOf<Runnable>()
        override fun dispatch(context: CoroutineContext, block: Runnable) { held += block }
        fun run() = held.toList().also { held.clear() }.forEach(Runnable::run)
    }

    /** [groupingWork] is where the notice about her group is worked out, when not with the rest of the grouping. */
    private fun TestScope.rig(groupingWork: CoroutineDispatcher? = null): Rig {
        val snapshot = MutableStateFlow(library(1, photos))
        val cpu = RecordingDispatcher(StandardTestDispatcher(testScheduler))
        val grouping = Grouping(Locale.ROOT)
        val nav = NavState(snapshot, grouping, cpu, backgroundScope, ShowBy.FOLDER)
        val gone = FakeGoneFiles()
        val messages = MessagesState()
        val doublePress = DoublePressGuard(backgroundScope)
        val problems = mutableListOf<String>()
        val onUse = GoneOnUse(gone, nav, snapshot, grouping, messages, doublePress, groupingWork ?: cpu, backgroundScope) { problems += it }
        runCurrent()
        return Rig(snapshot, gone, nav, messages, doublePress, cpu, onUse, problems)
    }

    private fun folder(id: Long) = GroupKey.Folder(FolderId(id))

    private fun TestScope.openInParty(r: Rig): OpenPhoto {
        r.nav.open(folder(10)); runCurrent()
        r.nav.open(folder(11)); runCurrent()
        r.nav.openPhoto(PhotoId(2)); runCurrent()
        return assertNotNull(r.nav.photo.value)
    }

    @Test
    fun `the last photo of her folder closes and brings both messages, before the library has let go of it`() = runTest {
        val r = rig()
        val place = openInParty(r)
        r.nav.enterFullWindow()
        val before = r.cpu.dispatchCount
        assertTrue(async { r.onUse.hasGone(place, PhotoUse.SHOW) }.await())
        assertNull(r.nav.photo.value)
        assertFalse(r.nav.fullWindow.value)
        assertEquals(listOf(PhotoFileGoneNotice("IMG_2.JPG", PhotoUse.SHOW, null), GroupEmptiedNotice), r.messages.notices.value)
        assertTrue(r.cpu.dispatchCount > before, "the grouping work belongs off the main thread")
        assertEquals(listOf(PhotoId(2)), r.gone.asked)
    }

    @Test
    fun `the last photo of her folder brings both messages also when the library has moved her up already`() = runTest {
        val r = rig()
        val place = openInParty(r)
        r.gone.answer = {
            r.snapshot.value = library(2, photos.take(1))
            r.nav.photoLeft(version = 2)
            kotlinx.coroutines.delay(5)
            SaveResult.Ok(GoneResult.MarkedMissing("b.jpg"))
        }
        assertTrue(async { r.onUse.hasGone(place, PhotoUse.OPEN) }.await())
        assertEquals(folder(10), r.nav.shown.value?.level?.key)
        assertEquals(listOf(PhotoFileGoneNotice("b.jpg", PhotoUse.OPEN, null), GroupEmptiedNotice), r.messages.notices.value)
        assertTrue(r.doublePress.isHolding, "the tiles have moved, so the second click of a double-click would open another photo")
    }

    @Test
    fun `the second click is held back as soon as the photo is known to have gone, while her group is still being looked at`() = runTest {
        val grouping = HeldDispatcher()
        val r = rig(grouping)
        val place = openInParty(r)
        val asking = async { r.onUse.hasGone(place, PhotoUse.OPEN) }
        runCurrent()
        assertTrue(r.doublePress.isHolding)
        assertTrue(r.messages.notices.value.isEmpty(), "the messages come with going back")
        grouping.run(); runCurrent()
        assertTrue(asking.await())
        assertEquals(2, r.messages.notices.value.size)
    }

    @Test
    fun `when she has gone back herself before it is known, no press is held back`() = runTest {
        val r = rig()
        val place = openInParty(r)
        r.gone.answer = { r.nav.closePhoto(); SaveResult.Ok(GoneResult.MarkedMissing("b.jpg")) }
        async { r.onUse.hasGone(place, PhotoUse.OPEN) }.await()
        assertFalse(r.doublePress.isHolding)
        assertEquals(2, r.messages.notices.value.size)
    }

    @Test
    fun `the last photo of a month brings both messages, and she is at the nearest level left`() = runTest {
        val r = rig()
        val dated = listOf(
            photoSummary(1, 10, "a.jpg", LocalDateTime.of(2024, 1, 2, 9, 0)), photoSummary(2, 11, "b.jpg", LocalDateTime.of(2024, 3, 4, 9, 0)),
        )
        r.snapshot.value = library(2, dated); runCurrent()
        r.nav.changeShowBy(ShowBy.DATE_TAKEN); runCurrent()
        r.nav.open(GroupKey.Year(2024)); runCurrent()
        r.nav.open(GroupKey.Month(2024, Month.MARCH)); runCurrent()
        r.nav.openPhoto(PhotoId(2)); runCurrent()
        async { r.onUse.hasGone(assertNotNull(r.nav.photo.value), PhotoUse.OPEN) }.await()
        assertEquals(listOf(PhotoFileGoneNotice("IMG_2.JPG", PhotoUse.OPEN, null), GroupEmptiedNotice), r.messages.notices.value)
        r.snapshot.value = library(3, dated.take(1)); runCurrent()
        assertEquals(GroupKey.Year(2024), r.nav.shown.value?.level?.key)
    }

    @Test
    fun `a group that still has photos, further down too, is not said to be empty`() = runTest {
        val r = rig()
        r.nav.open(folder(10)); runCurrent()
        r.nav.openPhoto(PhotoId(1)); runCurrent()
        async { r.onUse.hasGone(assertNotNull(r.nav.photo.value), PhotoUse.OPEN) }.await()
        assertEquals(listOf<Notice>(PhotoFileGoneNotice("IMG_1.JPG", PhotoUse.OPEN, null)), r.messages.notices.value)
    }

    @Test
    fun `a photo opened from an album names the album, and the folder left behind in My photos is not mentioned`() = runTest {
        val r = rig()
        r.nav.open(folder(10)); runCurrent()
        r.nav.open(folder(11)); runCurrent()
        r.nav.goToAlbum(best)
        r.nav.openAlbumPhoto(PhotoId(2)); runCurrent()
        async { r.onUse.hasGone(assertNotNull(r.nav.photo.value), PhotoUse.OPEN) }.await()
        assertEquals(listOf<Notice>(PhotoFileGoneNotice("IMG_2.JPG", PhotoUse.OPEN, "Best of")), r.messages.notices.value)
    }

    @Test
    fun `while another photo is open that one stays open, and no press is held back`() = runTest {
        val r = rig()
        r.nav.open(folder(10)); runCurrent()
        r.nav.openPhoto(PhotoId(1)); runCurrent()
        async { r.onUse.hasGone(OpenPhoto(PhotoSource.Level(folder(10)), PhotoId(2)), PhotoUse.COPY) }.await()
        assertEquals(PhotoId(1), r.nav.photo.value?.photo)
        assertFalse(r.doublePress.isHolding)
    }

    @Test
    fun `closing the view holds back the second click of a double-click, for its usual time`() = runTest {
        val r = rig()
        val place = openInParty(r)
        async { r.onUse.hasGone(place, PhotoUse.OPEN) }.await()
        assertTrue(r.doublePress.isHolding)
        advanceTimeBy(DoublePressGuard.HOLD_MILLIS + 1)
        assertFalse(r.doublePress.isHolding)
    }

    @Test
    fun `a photo something else has taken out has gone, but nothing is said here`() = runTest {
        val r = rig()
        val place = openInParty(r)
        r.gone.answer = { SaveResult.Ok(GoneResult.AlreadyGone) }
        assertTrue(async { r.onUse.hasGone(place, PhotoUse.OPEN) }.await())
        assertTrue(r.messages.notices.value.isEmpty())
    }

    @Test
    fun `a photo that stays changes nothing, and only a full disk or a failure is reported`() = runTest {
        val r = rig()
        val place = openInParty(r)
        val answers = listOf<suspend (PhotoId) -> SaveResult<GoneResult>>(
            { SaveResult.Ok(GoneResult.FolderUnreachable) }, { SaveResult.Ok(GoneResult.StillThere) }, { SaveResult.DiskFull }, { error("a bug") },
        )
        for (answer in answers) {
            r.gone.answer = answer
            assertFalse(async { r.onUse.hasGone(place, PhotoUse.OPEN) }.await())
            assertEquals(place, r.nav.photo.value)
            assertTrue(r.messages.notices.value.isEmpty())
        }
        assertEquals(2, r.problems.size)
    }

    @Test
    fun `it is told also when whoever asked has been cancelled`() = runTest {
        val r = rig()
        val place = openInParty(r)
        val gate = CompletableDeferred<Unit>()
        r.gone.answer = { gate.await(); SaveResult.Ok(GoneResult.MarkedMissing("b.jpg")) }
        val asking = launch { r.onUse.hasGone(place, PhotoUse.OPEN) }
        runCurrent()
        asking.cancel(); runCurrent()
        gate.complete(Unit); runCurrent()
        assertEquals(2, r.messages.notices.value.size)
    }
}
