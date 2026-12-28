package photopher.ui.photo

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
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
import photopher.core.photo.Camera
import photopher.core.photo.PhotoId
import photopher.core.photo.Verdict
import photopher.core.place.FolderId
import photopher.core.ports.RgbaPicture
import photopher.core.ports.SaveResult
import photopher.core.ports.TargetSize
import photopher.services.photo.CopyResult
import photopher.services.photo.ImageResult
import photopher.services.photo.PhotoFacts
import photopher.services.photo.PhotoFactsSource
import photopher.services.photo.PhotoPictures
import photopher.services.photo.PhotoSharing
import photopher.ui.folderNode
import photopher.ui.FakeMarks
import photopher.ui.nav.NavState
import photopher.ui.nav.Section
import photopher.ui.album
import photopher.ui.photoSummary
import photopher.ui.previewBitmap
import photopher.ui.shell.ActionMessage
import photopher.ui.shell.CantCopyReason
import photopher.ui.shell.DoublePressGuard
import photopher.ui.shell.MessagesState
import photopher.ui.snapshotOf
import photopher.ui.trackedFolder
import java.time.LocalDateTime
import java.time.Month
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class PhotoViewStateTest {
    private val viewTarget = TargetSize.FitWithin(1920, 1080)

    /** Pictures for each photo, by default a 1 x 1 picture; a photo listed in [damaged] is damaged; [gates] hold loads. */
    private class FakePictures : PhotoPictures {
        val damaged = mutableSetOf<PhotoId>()
        val gates = HashMap<PhotoId, CompletableDeferred<Unit>>()
        val loads = mutableListOf<Pair<PhotoId, TargetSize>>()
        val prefetches = mutableListOf<Pair<List<PhotoId>, TargetSize>>()

        override suspend fun load(id: PhotoId, target: TargetSize): ImageResult {
            loads += id to target
            gates[id]?.await()
            return if (id in damaged) ImageResult.Damaged else ImageResult.Loaded(RgbaPicture(1, 1, ByteArray(4)))
        }

        override fun prefetch(ids: List<PhotoId>, target: TargetSize) {
            prefetches += ids to target
        }
    }

    private class FakeFacts : PhotoFactsSource {
        override suspend fun facts(id: PhotoId): PhotoFacts =
            PhotoFacts(LocalDateTime.of(2019, 12, 26 - id.value.toInt(), 10, 41), Camera("Canon", "Canon EOS 450D"), "IMG_${id.value}.JPG", CHRISTMAS)
    }

    private class FakeSharing : PhotoSharing {
        var answer: CopyResult = CopyResult.Copied
        var gate: CompletableDeferred<Unit>? = null
        val copied = mutableListOf<PhotoId>()

        override suspend fun copy(id: PhotoId): CopyResult {
            copied += id
            gate?.await()
            return answer
        }
    }

    private fun day(day: Int) = LocalDateTime.of(2019, 12, day, 10, 41)

    /**
     * "Holiday snaps" (C:\Pictures, one photo of its own) holds Christmas 2019 with photos 1, 2 and 3 (newest
     * first) and a sub-folder Later holding photo 9.
     */
    private fun library(version: Long = 1, christmas: List<Long> = listOf(1, 2, 3)): LibrarySnapshot = snapshotOf(
        version,
        listOf(trackedFolder(1, PICTURES, "Holiday snaps")),
        listOf(folderNode(10, PICTURES), folderNode(11, CHRISTMAS, parent = 10), folderNode(12, "$CHRISTMAS\\Later", parent = 11)),
        listOf(photoSummary(5, 10, "own.jpg")) + christmas.map { photoSummary(it, 11, "IMG_$it.JPG", day(26 - it.toInt())) } +
            photoSummary(9, 12, "later.jpg"),
    )

    private class Rig(
        val snapshot: MutableStateFlow<LibrarySnapshot>,
        val nav: NavState,
        val pictures: FakePictures,
        val sharing: FakeSharing,
        val marks: FakeMarks,
        val problems: List<String>,
        val messages: MessagesState,
        val state: PhotoViewState,
    ) {
        val screen: PhotoScreen get() = assertNotNull(state.screen.value, "no photo is showing")
    }

    /** Opens Christmas 2019 and, when [open] is set, that photo in it. */
    private fun TestScope.rig(open: Long? = 1): Rig {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val snapshot = MutableStateFlow(library())
        val grouping = Grouping(Locale.ENGLISH)
        val nav = NavState(snapshot, grouping, dispatcher, backgroundScope, ShowBy.FOLDER)
        val pictures = FakePictures()
        val sharing = FakeSharing()
        val messages = MessagesState()
        val marks = FakeMarks()
        val problems = mutableListOf<String>()
        val state = PhotoViewState(
            nav, snapshot, grouping, pictures, FakeFacts(), sharing, marks, { previewBitmap(1) }, messages, DoublePressGuard(backgroundScope), viewTarget, dispatcher, backgroundScope,
        ) { problems += it }
        runCurrent()
        nav.open(GroupKey.Folder(FolderId(10))); runCurrent()
        nav.open(GroupKey.Folder(FolderId(11))); runCurrent()
        if (open != null) {
            nav.openPhoto(PhotoId(open))
            runCurrent()
        }
        return Rig(snapshot, nav, pictures, sharing, marks, problems, messages, state)
    }

    // ---- What the view shows ----

    @Test
    fun `nothing shows while no photo is open`() = runTest {
        assertNull(rig(open = null).state.screen.value)
    }

    @Test
    fun `an open photo shows its group's name and path and its place among the group's own photos`() = runTest {
        val screen = rig(open = 2).screen
        assertEquals("Christmas 2019", screen.groupName)
        assertEquals(listOf("Holiday snaps", "Christmas 2019"), screen.path)
        assertEquals(2, screen.position)
        assertEquals(3, screen.count, "the sub-folder's photo is not counted")
    }

    @Test
    fun `a photo opened from a month steps through that month only, across its folders`() = runTest {
        val r = rig(open = null)
        r.nav.changeShowBy(ShowBy.DATE_TAKEN); runCurrent()
        r.nav.open(GroupKey.Year(2019)); runCurrent()
        r.nav.open(GroupKey.Month(2019, Month.DECEMBER)); runCurrent()
        r.nav.openPhoto(PhotoId(3)); runCurrent()
        assertEquals("December", r.screen.groupName)
        assertEquals(listOf("2019", "December"), r.screen.path)
        assertEquals(3 to 3, r.screen.position to r.screen.count)
        assertFalse(r.screen.canGoNext)
        assertEquals(listOf("Pictures", "Christmas 2019"), r.screen.details?.folderNames, "the details still name the folder")
    }

    @Test
    fun `a loose photo steps through the loose photos only, and Back names no group because they are in none`() = runTest {
        val r = rig(open = null)
        r.nav.changeShowBy(ShowBy.DATE_TAKEN); runCurrent()
        r.nav.openPhoto(PhotoId(9)); runCurrent()
        assertNull(r.screen.groupName)
        assertEquals(emptyList(), r.screen.path)
        // Photos 9 and 5 have no date: Pictures\Christmas 2019\Later\later.jpg, then Pictures\own.jpg.
        assertEquals(1 to 2, r.screen.position to r.screen.count)
        r.state.next(); runCurrent()
        assertEquals(PhotoId(5), r.screen.photo)
        r.state.next(); runCurrent()
        assertEquals(PhotoId(5), r.screen.photo)
    }

    @Test
    fun `the picture shows as loading until it has been decoded at the view's size`() = runTest {
        val r = rig(open = null)
        val gate = CompletableDeferred<Unit>()
        r.pictures.gates[PhotoId(1)] = gate
        r.nav.openPhoto(PhotoId(1)); runCurrent()
        assertIs<PictureView.Loading>(r.screen.picture)
        gate.complete(Unit); runCurrent()
        assertIs<PictureView.Shown>(r.screen.picture)
        assertEquals(listOf<Pair<PhotoId, TargetSize>>(PhotoId(1) to viewTarget), r.pictures.loads)
    }

    @Test
    fun `a photo that can't be read shows as damaged and can't be copied`() = runTest {
        val r = rig(open = null)
        r.pictures.damaged += PhotoId(1)
        r.nav.openPhoto(PhotoId(1)); runCurrent()
        assertIs<PictureView.Damaged>(r.screen.picture)
        assertFalse(r.screen.canCopy)
    }

    @Test
    fun `the details are the recorded facts with the folder by its real names`() = runTest {
        val details = assertNotNull(rig(open = 1).screen.details)
        assertEquals(day(25), details.takenAt)
        assertEquals(listOf("Pictures", "Christmas 2019"), details.folderNames)
        assertEquals(CHRISTMAS, details.folderPlace)
        assertEquals(Camera("Canon", "Canon EOS 450D"), details.camera)
        assertEquals("IMG_1.JPG", details.fileName)
    }

    @Test
    fun `the neighbours are prefetched at the view's size`() = runTest {
        val r = rig(open = 2)
        assertEquals<Pair<List<PhotoId>, TargetSize>>(listOf(PhotoId(1), PhotoId(3)) to viewTarget, r.pictures.prefetches.last())
    }

    // ---- Stepping ----

    @Test
    fun `next and previous step through the group's own photos in order`() = runTest {
        val r = rig(open = 1)
        r.state.next(); runCurrent()
        assertEquals(PhotoId(2), r.screen.photo)
        r.state.next(); runCurrent()
        assertEquals(PhotoId(3), r.screen.photo)
        r.state.previous(); runCurrent()
        assertEquals(PhotoId(2), r.screen.photo)
    }

    @Test
    fun `previous does nothing at the first photo and next does nothing at the last`() = runTest {
        val r = rig(open = 1)
        assertFalse(r.screen.canGoPrevious)
        r.state.previous(); runCurrent()
        assertEquals(PhotoId(1), r.screen.photo)
        r.nav.stepTo(PhotoId(3)); runCurrent()
        assertFalse(r.screen.canGoNext)
        assertTrue(r.screen.canGoPrevious)
        r.state.next(); runCurrent()
        assertEquals(PhotoId(3), r.screen.photo)
    }

    @Test
    fun `a picture that arrives for a photo already left is dropped`() = runTest {
        val r = rig(open = null)
        val gate = CompletableDeferred<Unit>()
        r.pictures.gates[PhotoId(1)] = gate
        r.pictures.damaged += PhotoId(1)
        r.nav.openPhoto(PhotoId(1)); runCurrent()
        r.state.next(); runCurrent()
        gate.complete(Unit); runCurrent()
        assertEquals(PhotoId(2), r.screen.photo)
        assertIs<PictureView.Shown>(r.screen.picture)
    }

    @Test
    fun `back closes the photo view`() = runTest {
        val r = rig(open = 1)
        r.state.back(); runCurrent()
        assertNull(r.nav.photo.value)
        assertNull(r.state.screen.value)
    }

    @Test
    fun `when the open photo is no longer in its group the view closes back to the group`() = runTest {
        val r = rig(open = 2)
        r.snapshot.value = library(version = 2, christmas = listOf(1, 3))
        runCurrent()
        assertNull(r.nav.photo.value)
    }

    // ---- Copying ----

    @Test
    fun `copying says it is copied`() = runTest {
        val r = rig(open = 1)
        r.state.copy(); runCurrent()
        assertEquals(listOf(PhotoId(1)), r.sharing.copied)
        assertEquals(ActionMessage.Copied, r.messages.action.value)
    }

    @Test
    fun `Ctrl+C on a damaged photo says it can't be copied and why, and copies nothing`() = runTest {
        val r = rig(open = null)
        r.pictures.damaged += PhotoId(1)
        r.nav.openPhoto(PhotoId(1)); runCurrent()
        r.state.copy(); runCurrent()
        assertEquals(ActionMessage.CantCopy(CantCopyReason.DAMAGED), r.messages.action.value)
        assertTrue(r.sharing.copied.isEmpty())
    }

    @Test
    fun `a copy that finds the photo damaged says so`() = runTest {
        val r = rig(open = 1)
        r.sharing.answer = CopyResult.Damaged
        r.state.copy(); runCurrent()
        assertEquals(ActionMessage.CantCopy(CantCopyReason.DAMAGED), r.messages.action.value)
    }

    @Test
    fun `a busy clipboard says the photo can't be copied right now, with no reason`() = runTest {
        val r = rig(open = 1)
        r.sharing.answer = CopyResult.ClipboardBusy
        r.state.copy(); runCurrent()
        assertEquals(ActionMessage.CantCopy(null), r.messages.action.value)
    }

    @Test
    fun `a second copy while one is still running is ignored`() = runTest {
        val r = rig(open = 1)
        val gate = CompletableDeferred<Unit>()
        r.sharing.gate = gate
        r.state.copy(); runCurrent()
        r.state.copy(); runCurrent()
        gate.complete(Unit); runCurrent()
        assertEquals(1, r.sharing.copied.size)
    }

    // ---- Not a photo ----

    /** The library without the photos taken out, as the change set makes it; [version] counts up. */
    private fun Rig.libraryFollowsMarks() {
        marks.onSaved = {
            val out = marks.saved.filterValues { it == Verdict.LEFT_OUT }.keys
            val whole = library()
            snapshot.value = whole.copy(version = snapshot.value.version + 1, photos = whole.photos - out, leftOutCount = out.size)
        }
    }

    /** Past the time in which a second press is taken for a double-click. */
    private fun TestScope.laterOn() { advanceTimeBy(501); runCurrent() }

    private fun Rig.takenOut(): ActionMessage.TakenOut = assertIs<ActionMessage.TakenOut>(messages.action.value)

    @Test
    fun `not a photo takes the photo out, shows the next one, or the one before when it was the last, and says where it went`() = runTest {
        val r = rig(open = 2)
        r.libraryFollowsMarks()
        r.state.notAPhoto(); runCurrent()
        assertEquals(listOf("take out [2]"), r.marks.calls)
        assertEquals(PhotoId(3), r.screen.photo)
        assertEquals(2 to 2, r.screen.position to r.screen.count)
        assertEquals("IMG_2.JPG", r.takenOut().fileName)
        laterOn()
        r.state.notAPhoto(); runCurrent()
        assertEquals(PhotoId(1), r.screen.photo)
        assertEquals(setOf(PhotoId(3)), r.takenOut().mark.images, "the message is about the second one now")
    }

    @Test
    fun `after the only photo the group shows, or the nearest level left`() = runTest {
        val r = rig(open = 1)
        r.libraryFollowsMarks()
        for (id in 1L..3) { laterOn(); r.state.notAPhoto(); runCurrent() }
        assertNull(r.nav.photo.value)
        // Christmas 2019 has no photos of its own left, so it is one step with its only sub-folder now.
        assertEquals(listOf("Holiday snaps"), r.nav.shown.value?.level?.path?.map { it.name }?.take(1))
        r.nav.closePhoto(); r.nav.changeShowBy(ShowBy.DATE_TAKEN); runCurrent()
        r.nav.openPhoto(PhotoId(9)); runCurrent()
        laterOn(); r.state.notAPhoto(); runCurrent()
        assertEquals(PhotoId(5), r.screen.photo, "the next loose photo")
        laterOn(); r.state.notAPhoto(); runCurrent()
        assertNull(r.nav.photo.value)
        assertEquals(emptyList(), r.nav.shown.value?.level?.path)
    }

    @Test
    fun `in a month the next photo of the month shows, and after its last one the top level`() = runTest {
        val r = rig(open = null)
        r.libraryFollowsMarks()
        r.nav.changeShowBy(ShowBy.DATE_TAKEN); runCurrent()
        r.nav.open(GroupKey.Year(2019)); runCurrent()
        r.nav.open(GroupKey.Month(2019, Month.DECEMBER)); runCurrent()
        r.nav.openPhoto(PhotoId(1)); runCurrent()
        r.state.notAPhoto(); runCurrent()
        assertEquals(PhotoId(2), r.screen.photo)
        laterOn(); r.state.notAPhoto(); runCurrent()
        laterOn(); r.state.notAPhoto(); runCurrent()
        assertNull(r.nav.photo.value)
        assertEquals(emptyList(), r.nav.shown.value?.level?.path)
    }

    @Test
    fun `in a camera model the next photo of the model shows, and after its only one the nearest level left`() = runTest {
        val camera = Camera("Canon", "Canon EOS 450D")
        val whole = snapshotOf(
            2, listOf(trackedFolder(1, PICTURES, "Holiday snaps")), listOf(folderNode(10, PICTURES)),
            listOf(photoSummary(1, 10, "a.jpg", day(3), camera), photoSummary(2, 10, "b.jpg", day(2), camera), photoSummary(3, 10, "c.jpg", day(1))),
        )
        val r = rig(open = null)
        r.snapshot.value = whole
        r.marks.onSaved = { r.snapshot.value = whole.copy(version = r.snapshot.value.version + 1, photos = whole.photos - r.marks.saved.keys) }
        r.nav.changeShowBy(ShowBy.CAMERA); runCurrent()
        r.nav.open(GroupKey.CameraMake("Canon")); runCurrent()
        r.nav.open(GroupKey.CameraModel("Canon", "Canon EOS 450D")); runCurrent()
        r.nav.openPhoto(PhotoId(1)); runCurrent()
        r.state.notAPhoto(); runCurrent()
        assertEquals(PhotoId(2), r.screen.photo)
        laterOn(); r.state.notAPhoto(); runCurrent()
        assertNull(r.nav.photo.value)
        assertEquals(emptyList(), r.nav.shown.value?.level?.path)
    }

    @Test
    fun `the view never goes back to the group first when the library changes before the save returns`() = runTest {
        val r = rig(open = 1)
        r.libraryFollowsMarks()
        val saved = r.marks.onSaved
        val gate = CompletableDeferred<Unit>()
        r.marks.onSaved = { saved(); gate.await() }
        r.state.notAPhoto(); runCurrent()
        assertEquals(PhotoId(2), r.screen.photo)
        assertNull(r.messages.action.value)
        gate.complete(Unit); runCurrent()
        assertEquals("IMG_1.JPG", r.takenOut().fileName)
    }

    @Test
    fun `a double-click takes out one photo, however long the save takes`() = runTest {
        val r = rig(open = 1)
        r.libraryFollowsMarks()
        r.state.notAPhoto(); runCurrent()
        advanceTimeBy(300)
        r.state.notAPhoto(); runCurrent()
        assertEquals(listOf("take out [1]"), r.marks.calls)
        laterOn()
        val gate = CompletableDeferred<Unit>()
        r.marks.answer = { gate.await(); SaveResult.Ok(Unit) }
        r.state.notAPhoto(); laterOn()
        r.state.notAPhoto(); runCurrent()
        assertEquals(2, r.marks.calls.size, "the first is still being saved")
        gate.complete(Unit); runCurrent()
        assertEquals(PhotoId(3), r.screen.photo)
    }

    @Test
    fun `not a photo works while the picture or its details are still loading, and for a damaged photo`() = runTest {
        val r = rig(open = null)
        r.libraryFollowsMarks()
        r.pictures.gates[PhotoId(1)] = CompletableDeferred()
        r.pictures.damaged += PhotoId(2)
        r.nav.openPhoto(PhotoId(1)); runCurrent()
        r.state.notAPhoto(); runCurrent()
        assertEquals("IMG_1.JPG", r.takenOut().fileName)
        assertIs<PictureView.Damaged>(r.screen.picture)
        laterOn(); r.state.notAPhoto(); runCurrent()
        assertEquals("IMG_2.JPG", r.takenOut().fileName)
    }

    @Test
    fun `undo puts the photo back and shows it again, and its message goes`() = runTest {
        val r = rig(open = 2)
        r.libraryFollowsMarks()
        r.state.notAPhoto(); laterOn()
        r.state.undo(r.takenOut()); runCurrent()
        assertNull(r.messages.action.value)
        assertEquals(PhotoId(2), r.screen.photo)
        assertEquals(2 to 3, r.screen.position to r.screen.count, "back in its old place")
        assertEquals(mapOf<PhotoId, Verdict?>(PhotoId(2) to null), r.marks.saved)
    }

    @Test
    fun `undo pressed twice undoes once`() = runTest {
        val r = rig(open = 2)
        r.libraryFollowsMarks()
        r.state.notAPhoto(); laterOn()
        val message = r.takenOut()
        r.state.undo(message); r.state.undo(message); runCurrent()
        assertEquals(listOf("take out [2]", "undo [2]"), r.marks.calls)
    }

    /** The library as it is once the marks saved so far have reached it. */
    private fun Rig.libraryCatchesUp() {
        val out = marks.saved.filterValues { it == Verdict.LEFT_OUT }.keys
        snapshot.value = library().let { it.copy(version = snapshot.value.version + 1, photos = it.photos - out) }
    }

    @Test
    fun `another press before the library has let go of the photo is ignored, and the next photo still shows`() = runTest {
        val r = rig(open = 2)
        r.state.notAPhoto(); laterOn()
        // The catalog has it no longer as a photo, so a second mark would change nothing.
        r.marks.unchangeable += PhotoId(2)
        r.state.notAPhoto(); laterOn()
        assertEquals(PhotoId(2), r.screen.photo)
        r.libraryCatchesUp(); runCurrent()
        assertEquals(listOf("take out [2]"), r.marks.calls)
        assertEquals(PhotoId(3), r.screen.photo)
        assertEquals("IMG_2.JPG", r.takenOut().fileName)
    }

    @Test
    fun `a photo put back before the library let go of it can be taken out again`() = runTest {
        for (libraryTold in listOf(false, true)) {
            val r = rig(open = 2)
            r.state.notAPhoto(); laterOn()
            r.state.undo(r.takenOut()); laterOn()
            if (libraryTold) { r.libraryCatchesUp(); runCurrent() }
            assertEquals(PhotoId(2), r.screen.photo)
            r.state.notAPhoto(); laterOn()
            r.libraryCatchesUp(); runCurrent()
            assertEquals(listOf("take out [2]", "undo [2]", "take out [2]"), r.marks.calls)
            assertEquals(PhotoId(3), r.screen.photo)
        }
    }

    @Test
    fun `the photo stays on screen when the library lets go of it only after it was put back`() = runTest {
        val r = rig(open = 2)
        r.state.notAPhoto(); laterOn()
        val without = library(version = 2, christmas = listOf(1, 3))
        r.state.undo(r.takenOut()); runCurrent()
        for (snapshot in listOf(without, library(version = 3))) {
            r.snapshot.value = snapshot; runCurrent()
            assertEquals(PhotoId(2), r.screen.photo)
        }
        assertEquals(2 to 3, r.screen.position to r.screen.count)
    }

    // ---- Where undo leaves her ----

    /** Not a photo on [photo], past the double-click time; the library follows at once. */
    private fun TestScope.takenOut(photo: Long): Rig = rig(open = photo).also {
        it.libraryFollowsMarks()
        it.state.notAPhoto(); laterOn()
    }

    @Test
    fun `undo shows the last photo of the group again after the view had gone to the one before`() = runTest {
        val r = takenOut(3)
        assertEquals(PhotoId(2), r.screen.photo)
        r.state.undo(r.takenOut()); runCurrent()
        assertEquals(PhotoId(3), r.screen.photo)
        assertEquals(3 to 3, r.screen.position to r.screen.count)
    }

    @Test
    fun `undo leaves her where she is once she has gone somewhere else`() = runTest {
        val moves = listOf<Pair<(Rig) -> Unit, Long?>>({ r: Rig -> r.state.previous() } to 1L, { r: Rig -> r.state.back() } to null, { r: Rig -> r.nav.goToLeftOut() } to null)
        for ((move, photo) in moves) {
            val r = takenOut(2)
            move(r); runCurrent()
            val section = r.nav.section.value
            r.state.undo(r.takenOut()); laterOn()
            assertEquals(photo?.let(::PhotoId), r.nav.photo.value?.photo)
            assertEquals(section, r.nav.section.value)
        }
    }

    @Test
    fun `after the only photo undo leaves her in the group she was taken back to`() = runTest {
        val r = rig(open = null)
        r.libraryFollowsMarks()
        r.nav.open(GroupKey.Folder(FolderId(12))); runCurrent()
        r.nav.openPhoto(PhotoId(9)); runCurrent()
        r.state.notAPhoto(); laterOn()
        assertNull(r.nav.photo.value)
        r.state.undo(r.takenOut()); laterOn()
        assertNull(r.nav.photo.value)
    }

    @Test
    fun `while the library has not got the photo back the view stays, and then shows it`() = runTest {
        val r = takenOut(2)
        r.marks.onSaved = {}
        r.state.undo(r.takenOut()); laterOn()
        assertEquals(PhotoId(3), r.screen.photo)
        // Some other change first.
        r.snapshot.value = r.snapshot.value.let { it.copy(version = it.version + 1) }; runCurrent()
        assertEquals(PhotoId(3), r.screen.photo)
        r.libraryCatchesUp(); runCurrent()
        assertEquals(PhotoId(2), r.screen.photo)
        assertEquals(2 to 3, r.screen.position to r.screen.count)
    }

    @Test
    fun `where she goes while waiting for the photo to come back wins`() = runTest {
        for ((move, photo) in listOf<Pair<(Rig) -> Unit, Long?>>({ r: Rig -> r.state.previous() } to 1L, { r: Rig -> r.state.back() } to null)) {
            val r = takenOut(2)
            r.marks.onSaved = {}
            r.state.undo(r.takenOut()); runCurrent()
            move(r); runCurrent()
            r.libraryCatchesUp(); runCurrent()
            assertEquals(photo?.let(::PhotoId), r.nav.photo.value?.photo)
        }
    }

    @Test
    fun `taking out the next photo while waiting goes on from that one`() = runTest {
        val r = takenOut(2)
        r.marks.onSaved = {}
        r.state.undo(r.takenOut()); laterOn()
        r.state.notAPhoto(); laterOn()
        r.libraryCatchesUp(); runCurrent()
        assertEquals(setOf(PhotoId(3)), r.takenOut().mark.images)
        assertEquals(PhotoId(1), r.screen.photo, "the one before it on screen, as it was the last")
        assertEquals(1 to 2, r.screen.position to r.screen.count)
    }

    @Test
    fun `an undo that fails or changes nothing moves nothing, also when the photo comes back later`() = runTest {
        for (prevent in listOf<(Rig) -> Unit>({ it.marks.answer = { SaveResult.DiskFull } }, { it.marks.unchangeable += PhotoId(2) })) {
            val r = takenOut(2)
            prevent(r)
            r.state.undo(r.takenOut()); laterOn()
            assertEquals(PhotoId(3), r.screen.photo)
            r.snapshot.value = library(version = 9); runCurrent()
            assertEquals(PhotoId(3), r.screen.photo)
        }
    }

    @Test
    fun `a mark or an undo that can't be saved changes nothing on screen and is reported`() = runTest {
        for (failure in listOf<suspend () -> SaveResult<Unit>>({ SaveResult.DiskFull }, { error("broken") })) {
            val r = rig(open = 2)
            r.libraryFollowsMarks()
            r.marks.answer = failure
            r.state.notAPhoto(); runCurrent()
            assertEquals(PhotoId(2), r.screen.photo)
            assertNull(r.messages.action.value)
            assertEquals(1, r.problems.size)
            r.marks.answer = { SaveResult.Ok(Unit) }
            laterOn(); r.state.notAPhoto(); laterOn()
            val message = r.takenOut()
            r.marks.answer = failure
            r.state.undo(message); runCurrent()
            assertEquals(message, r.messages.action.value)
            assertEquals(2, r.problems.size)
        }
    }

    @Test
    fun `a photo that is no photo any more by the time of the mark raises no message`() = runTest {
        val r = rig(open = 2)
        r.marks.unchangeable += PhotoId(2)
        r.state.notAPhoto(); runCurrent()
        assertNull(r.messages.action.value)
        // It then goes with a check, not with the mark: back to the group as usual.
        r.snapshot.value = library(version = 2, christmas = listOf(1, 3)); runCurrent()
        assertNull(r.nav.photo.value)
    }

    private companion object {
        const val PICTURES = "C:\\Pictures"
        const val CHRISTMAS = "C:\\Pictures\\Christmas 2019"
    }

    // ---- Opened from an album ----

    /** The library with Holiday holding photos 1, 5 and 9, and [open] opened from it. */
    private fun TestScope.albumRig(open: Long): Rig = rig(open = null).also { r ->
        r.snapshot.value = library(2).copy(albums = mapOf(AlbumId(1) to album(1, "Holiday", 1, 5, 9))); runCurrent()
        r.nav.goToAlbum(AlbumId(1))
        r.nav.openAlbumPhoto(PhotoId(open)); runCurrent()
    }

    @Test
    fun `a photo opened from an album shows the album's name and steps through the album alone, across folders`() = runTest {
        val r = albumRig(open = 1)
        assertTrue(r.screen.inAlbum)
        assertEquals("Holiday", r.screen.groupName)
        assertEquals(listOf("Holiday"), r.screen.path)
        // Photo 1 is dated; 9 and 5 are not, and follow by where they are.
        val seen = mutableListOf(r.screen.photo.value to r.screen.position)
        while (r.screen.canGoNext) { r.state.next(); runCurrent(); seen += r.screen.photo.value to r.screen.position }
        assertEquals(listOf(1L to 1, 9L to 2, 5L to 3), seen)
        assertEquals(3, r.screen.count)
        assertEquals(listOf("Pictures"), r.screen.details?.folderNames, "the details name its folder")
    }

    @Test
    fun `a photo opened from My photos is not in an album's view`() = runTest {
        assertFalse(rig(open = 1).screen.inAlbum)
    }

    @Test
    fun `a photo that leaves the album it was opened from closes the view to the album`() = runTest {
        val r = albumRig(open = 5)
        r.snapshot.value = library(3).copy(albums = mapOf(AlbumId(1) to album(1, "Holiday", 1, 9))); runCurrent()
        assertNull(r.state.screen.value)
        assertEquals(Section.Album(AlbumId(1)), r.nav.section.value)
    }

    @Test
    fun `a photo opened from an album can't be taken out of My photos there`() = runTest {
        val r = albumRig(open = 5)
        r.state.notAPhoto(); runCurrent()
        assertEquals(emptyList(), r.marks.calls)
    }

    @Test
    fun `the message about a photo taken out knows whether it was in an album`() = runTest {
        for (inAlbum in listOf(true, false)) {
            val r = rig(open = 1)
            r.snapshot.value = library(2).copy(albums = mapOf(AlbumId(1) to album(1, "Holiday", if (inAlbum) 1 else 2))); runCurrent()
            r.state.notAPhoto(); runCurrent()
            assertEquals(inAlbum, r.takenOut().wasInAlbum)
        }
    }
}
