package photopher.ui.review

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import photopher.core.library.LibrarySnapshot
import photopher.core.photo.PhotoId
import photopher.core.photo.Verdict
import photopher.core.place.FolderId
import photopher.core.ports.ChoiceMade
import photopher.core.ports.RgbaPicture
import photopher.core.ports.SaveResult
import photopher.core.ports.TargetSize
import photopher.services.gone.GoneResult
import photopher.services.photo.ImageResult
import photopher.services.review.LeftOutFolder
import photopher.services.review.LeftOutItem
import photopher.services.review.LeftOutReview
import photopher.services.review.Mark
import photopher.ui.FakeGoneFiles
import photopher.ui.FakeMarks
import photopher.ui.nav.Section
import photopher.ui.photo.PictureView
import photopher.ui.previewBitmap
import photopher.ui.shell.ActionMessage
import photopher.ui.shell.DoublePressGuard
import photopher.ui.shell.MessagesState
import photopher.ui.snapshotOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class ReviewStateTest {
    private val target: TargetSize = TargetSize.FitWithin(1920, 1080)
    private val icon = LeftOutItem(PhotoId(1), "icon.png")
    private val logo = LeftOutItem(PhotoId(2), "logo.png")
    private val downloads = LeftOutFolder(FolderId(10), "Downloads", "C:\\Downloads", listOf(icon, logo))

    private class FakeReview(var folders: List<LeftOutFolder>) : LeftOutReview {
        var lists = 0
        val shown = mutableListOf<Pair<PhotoId, TargetSize>>()
        val damaged = mutableSetOf<PhotoId>()
        val notThere = mutableSetOf<PhotoId>()
        val gates = mutableMapOf<PhotoId, CompletableDeferred<Unit>>()
        val cancelled = mutableListOf<PhotoId>()
        var beforeList: suspend () -> Unit = {}
        var beforeShow: suspend () -> Unit = {}

        /** Images that no longer wait: listed only when asked to be kept. */
        var notWaiting: () -> Set<PhotoId> = { emptySet() }

        /** Runs after the list was read and before it is given back. */
        var afterList: suspend () -> Unit = {}

        override suspend fun leftOut(keep: Set<PhotoId>): List<LeftOutFolder> {
            lists++
            beforeList()
            val out = notWaiting() - keep
            val list = folders.map { it.copy(images = it.images.filter { image -> image.id !in out }) }.filter { it.images.isNotEmpty() }
            afterList()
            return list
        }

        override suspend fun show(id: PhotoId, target: TargetSize): ImageResult {
            shown += id to target
            beforeShow()
            try {
                gates[id]?.await()
            } catch (e: kotlinx.coroutines.CancellationException) {
                cancelled += id
                throw e
            }
            if (id in notThere) return ImageResult.NotThere
            return if (id in damaged) ImageResult.Damaged else ImageResult.Loaded(RgbaPicture(1, 1, ByteArray(4)))
        }
    }

    private class Rig(
        val section: MutableStateFlow<Section>,
        val snapshot: MutableStateFlow<LibrarySnapshot>,
        val review: FakeReview,
        val marks: FakeMarks,
        val gone: FakeGoneFiles,
        val messages: MessagesState,
        val problems: List<String>,
        val state: ReviewState,
    ) {
        val loaded get() = assertIs<LeftOutList.Loaded>(state.list.value)

        /** Each row's mark by image number, in the order shown. */
        val rows get() = loaded.groups.flatMap { it.rows }.associate { it.item.id.value to it.mark }

        /** The library announces a change, as after any write. */
        fun libraryChanged() { snapshot.update { it.copy(version = it.version + 1) } }
    }

    private fun TestScope.rig(open: Boolean = true, folders: List<LeftOutFolder> = listOf(downloads), scope: CoroutineScope = backgroundScope): Rig {
        val section = MutableStateFlow(if (open) Section.LeftOut else Section.MyPhotos)
        val review = FakeReview(folders)
        val snapshot = MutableStateFlow(snapshotOf(1, emptyList(), emptyList(), emptyList()))
        val marks = FakeMarks()
        val gone = FakeGoneFiles()
        review.notWaiting = { marks.saved.filterValues { it == Verdict.PHOTO || it == Verdict.NOT_PHOTO }.keys }
        val messages = MessagesState()
        val problems = mutableListOf<String>()
        val state = ReviewState(section, snapshot, review, gone, marks, messages, DoublePressGuard(backgroundScope), { previewBitmap(1) }, target, scope) { problems += it }
        runCurrent()
        return Rig(section, snapshot, review, marks, gone, messages, problems, state).also { rig -> marks.onSaved = { rig.libraryChanged() } }
    }

    /** Past the time in which a second press is taken for a double-click. */
    private fun TestScope.laterOn() { advanceTimeBy(501); runCurrent() }

    private fun unmarked(vararg folders: LeftOutFolder) =
        LeftOutList.Loaded(folders.map { LeftOutGroup(it, it.images.map { image -> LeftOutRow(image, RowMark.None) }, marked = null) })

    // ---- An image whose file has gone ----

    /** Shows [item], whose file isn't there; the library lets go of it as it is taken out. */
    private fun TestScope.showGone(r: Rig, item: LeftOutItem) {
        r.review.notThere += item.id
        r.gone.answer = { id ->
            r.review.folders = r.review.folders.map { it.copy(images = it.images.filter { image -> image.id != id }) }
            r.libraryChanged()
            // The new list comes before the answer does.
            kotlinx.coroutines.delay(10)
            SaveResult.Ok(GoneResult.MarkedMissing(item.fileName))
        }
        r.state.show(item)
        advanceTimeBy(20); runCurrent()
    }

    @Test
    fun `an image whose file has gone leaves the list, and the picture area says so until another is shown`() = runTest {
        val r = rig()
        showGone(r, icon)
        assertEquals(listOf(icon.id), r.gone.asked)
        assertEquals(setOf(2L), r.rows.keys)
        assertEquals(true, r.state.shown.value?.gone)
        assertEquals(icon, r.state.shown.value?.item)
        r.libraryChanged(); runCurrent()
        assertEquals(true, r.state.shown.value?.gone, "it goes only when another is shown")
        laterOn()
        r.state.show(logo); runCurrent()
        assertEquals(ShownImage(logo, assertIs<PictureView.Shown>(r.state.shown.value?.picture), 2, place = 0), r.state.shown.value)
        assertTrue(r.messages.notices.value.isEmpty())
    }

    @Test
    fun `an image that could not be taken out gives way to the start line when its row goes later`() = runTest {
        for (result in listOf(GoneResult.StillThere, GoneResult.FolderUnreachable)) {
            val r = rig()
            r.review.notThere += icon.id
            r.gone.answer = { SaveResult.Ok(result) }
            r.state.show(icon); runCurrent()
            assertIs<PictureView.Damaged>(r.state.shown.value?.picture)
            r.review.folders = listOf(downloads.copy(images = listOf(logo)))
            r.libraryChanged(); runCurrent()
            assertNull(r.state.shown.value, "$result")
        }
    }

    @Test
    fun `an image that is still there, but whose row went meanwhile for another reason, gives way to the start line`() = runTest {
        val r = rig()
        r.review.notThere += icon.id
        val gate = CompletableDeferred<Unit>()
        r.gone.answer = { gate.await(); SaveResult.Ok(GoneResult.StillThere) }
        r.state.show(icon); runCurrent()
        r.review.folders = listOf(downloads.copy(images = listOf(logo)))
        r.libraryChanged(); runCurrent()
        gate.complete(Unit); runCurrent()
        assertNull(r.state.shown.value)
    }

    @Test
    fun `the second click of a double-click shows no other image just after one is found gone, and a later one does`() = runTest {
        val r = rig()
        showGone(r, icon)
        r.state.show(logo); runCurrent()
        assertEquals(icon, r.state.shown.value?.item)
        assertEquals(true, r.state.shown.value?.gone)
        laterOn()
        r.state.show(logo); runCurrent()
        assertEquals(logo, r.state.shown.value?.item)
    }

    @Test
    fun `a second click while an image is being found gone changes nothing, on its own row or on the one that has taken its place`() = runTest {
        for (second in listOf(icon, logo)) {
            val r = rig()
            r.review.notThere += icon.id
            val written = CompletableDeferred<Unit>()
            val answered = CompletableDeferred<Unit>()
            r.gone.answer = {
                written.await()
                r.review.folders = listOf(downloads.copy(images = listOf(logo)))
                r.libraryChanged()
                answered.await()
                SaveResult.Ok(GoneResult.MarkedMissing("icon.png"))
            }
            r.state.show(icon); runCurrent()
            // On its own row the click comes before the row goes, on the next one after.
            if (second == icon) { r.state.show(icon); runCurrent() }
            written.complete(Unit); runCurrent()
            if (second == logo) { r.state.show(logo); runCurrent() }
            answered.complete(Unit); runCurrent()
            assertEquals(icon, r.state.shown.value?.item, second.fileName)
            assertEquals(true, r.state.shown.value?.gone, second.fileName)
            assertEquals(1, r.gone.asked.size)
        }
    }

    @Test
    fun `quick presses of Show, also just after a mark, all count while no image is found gone`() = runTest {
        val r = rig()
        for (item in listOf(icon, logo, icon)) { r.state.show(item); runCurrent(); assertEquals(item, r.state.shown.value?.item) }
        r.state.markNotPhoto(icon.id); runCurrent()
        r.state.show(logo); runCurrent()
        assertEquals(logo, r.state.shown.value?.item)
    }

    @Test
    fun `the last image of the list says it has gone too, and leaving forgets it`() = runTest {
        val r = rig(folders = listOf(downloads.copy(images = listOf(icon))))
        showGone(r, icon)
        assertTrue(r.loaded.groups.isEmpty())
        assertEquals(true, r.state.shown.value?.gone)
        r.section.value = Section.MyPhotos; runCurrent()
        assertNull(r.state.shown.value)
    }

    @Test
    fun `the place of the image shown counts the headings and rows above it, or above its heading when it is the only one`() = runTest {
        val alone = LeftOutItem(PhotoId(9), "alone.png")
        val r = rig(folders = listOf(downloads, LeftOutFolder(FolderId(77), "Sent", "C:\\Sent", listOf(alone))))
        val places = listOf(icon, logo, alone).map { r.state.show(it); runCurrent(); r.state.shown.value?.place }
        assertEquals(listOf<Int?>(1, 2, 3), places)
    }

    @Test
    fun `an image a check has just taken out says the same`() = runTest {
        val r = rig()
        r.review.notThere += icon.id
        r.gone.answer = { SaveResult.Ok(GoneResult.AlreadyGone) }
        r.state.show(icon); runCurrent()
        assertEquals(true, r.state.shown.value?.gone)
    }

    @Test
    fun `an image that stays, or can't be taken out, is shown as damaged and keeps its row`() = runTest {
        val r = rig()
        r.review.notThere += icon.id
        val answers = listOf<suspend (PhotoId) -> SaveResult<GoneResult>>(
            { SaveResult.Ok(GoneResult.FolderUnreachable) }, { SaveResult.Ok(GoneResult.StillThere) }, { SaveResult.DiskFull }, { error("a bug") },
        )
        for (answer in answers) {
            r.gone.answer = answer
            r.state.show(icon); runCurrent()
            assertIs<PictureView.Damaged>(r.state.shown.value?.picture)
            assertEquals(false, r.state.shown.value?.gone)
        }
        assertEquals(setOf(1L, 2L), r.rows.keys)
        assertEquals(2, r.problems.size, "the full disk and the failure are reported")
    }

    @Test
    fun `showing another image while one is found gone shows the other, and the first is still taken out`() = runTest {
        val r = rig()
        r.review.notThere += icon.id
        val gate = CompletableDeferred<Unit>()
        var finished = false
        r.gone.answer = { gate.await(); finished = true; SaveResult.Ok(GoneResult.MarkedMissing("icon.png")) }
        r.state.show(icon); runCurrent()
        r.state.show(logo); runCurrent()
        gate.complete(Unit); runCurrent()
        assertTrue(finished)
        assertEquals(logo, r.state.shown.value?.item)
        assertIs<PictureView.Shown>(r.state.shown.value?.picture)
    }

    // ---- The list ----

    @Test
    fun `reads nothing until the screen is opened`() = runTest {
        val r = rig(open = false)
        assertEquals(0, r.review.lists)
        r.section.value = Section.LeftOut; runCurrent()
        assertEquals(1, r.review.lists)
        assertEquals(unmarked(downloads), r.state.list.value)
    }

    @Test
    fun `is loading until the list has been read`() = runTest {
        val gate = CompletableDeferred<Unit>()
        val r = rig(open = false)
        r.review.beforeList = { gate.await() }
        r.section.value = Section.LeftOut; runCurrent()
        assertEquals(LeftOutList.Loading, r.state.list.value)
        gate.complete(Unit); runCurrent()
        assertIs<LeftOutList.Loaded>(r.state.list.value)
    }

    @Test
    fun `counts the images and the folders`() = runTest {
        val sent = LeftOutFolder(FolderId(11), "Pictures", "C:\\Pictures", listOf(LeftOutItem(PhotoId(3), "a.png")))
        val list = assertIs<LeftOutList.Loaded>(rig(folders = listOf(downloads, sent)).state.list.value)
        assertEquals(3 to 2, list.waiting to list.waitingFolders)
    }

    @Test
    fun `reads the list again each time it is opened, never showing the old one`() = runTest {
        val r = rig()
        r.section.value = Section.MyPhotos; runCurrent()
        assertEquals(LeftOutList.Loading, r.state.list.value)
        r.review.folders = emptyList()
        r.section.value = Section.LeftOut; runCurrent()
        assertEquals(2, r.review.lists)
        assertEquals(unmarked(), r.state.list.value)
    }

    // ---- Showing an image ----

    @Test
    fun `opens no image until show is pressed`() = runTest {
        val r = rig()
        assertNull(r.state.shown.value)
        assertEquals(0, r.review.shown.size)
    }

    @Test
    fun `show reads the image to fit the screen, loading meanwhile`() = runTest {
        val r = rig()
        val gate = CompletableDeferred<Unit>().also { r.review.gates[icon.id] = it }
        r.state.show(icon); runCurrent()
        assertEquals(ShownImage(icon, PictureView.Loading, press = 1, place = 1), r.state.shown.value)
        assertEquals(listOf(icon.id to target), r.review.shown)
        gate.complete(Unit); runCurrent()
        assertEquals(icon, r.state.shown.value!!.item)
        assertIs<PictureView.Shown>(r.state.shown.value!!.picture)
    }

    @Test
    fun `showing another image replaces the first and cancels its read`() = runTest {
        val r = rig()
        r.review.gates[icon.id] = CompletableDeferred()
        r.state.show(icon); runCurrent()
        r.state.show(logo); runCurrent()
        assertEquals(listOf(icon.id), r.review.cancelled)
        assertEquals(logo, r.state.shown.value!!.item)
        assertIs<PictureView.Shown>(r.state.shown.value!!.picture)
    }

    @Test
    fun `pressing show again on the image shown reads it again and is a new press`() = runTest {
        val r = rig()
        r.review.damaged += icon.id
        r.state.show(icon); runCurrent()
        assertEquals(PictureView.Damaged, r.state.shown.value!!.picture)
        r.review.damaged.clear()
        r.state.show(icon); runCurrent()
        assertIs<PictureView.Shown>(r.state.shown.value!!.picture)
        assertEquals(2, r.state.shown.value!!.press)
    }

    @Test
    fun `an image that can't be read says so and keeps its row`() = runTest {
        val r = rig()
        r.review.damaged += icon.id
        r.state.show(icon); runCurrent()
        assertEquals(PictureView.Damaged, r.state.shown.value!!.picture)
        assertEquals(unmarked(downloads), r.state.list.value)
    }

    @Test
    fun `leaving the screen drops the image and cancels its read, so nothing is shown when it opens again`() = runTest {
        val r = rig()
        r.review.gates[icon.id] = CompletableDeferred()
        r.state.show(icon); runCurrent()
        r.section.value = Section.MyPhotos; runCurrent()
        assertEquals(listOf(icon.id), r.review.cancelled)
        r.section.value = Section.LeftOut; runCurrent()
        assertNull(r.state.shown.value)
    }

    // ---- Marking one image ----

    private val sent = LeftOutFolder(FolderId(11), "Pictures", "C:\\Pictures", listOf(LeftOutItem(PhotoId(3), "a.png")))

    @Test
    fun `a marked image keeps its row, which says what it is now, and is no longer counted`() = runTest {
        val r = rig(folders = listOf(downloads, sent))
        r.state.markPhoto(icon.id); laterOn()
        r.state.markNotPhoto(PhotoId(3)); laterOn()
        assertEquals(listOf("photo [1]", "not photos [3]"), r.marks.calls)
        assertEquals(mapOf(1L to RowMark.Photo, 2L to RowMark.None, 3L to RowMark.NotPhoto), r.rows)
        assertEquals(1 to 1, r.loaded.waiting to r.loaded.waitingFolders)
        assertEquals(listOf(true, false), r.loaded.groups.map { it.canMarkAll }, "nothing waits in the second folder")
    }

    @Test
    fun `undo gives a row its buttons back, and the image counts again`() = runTest {
        val r = rig()
        r.state.markPhoto(icon.id); laterOn()
        r.state.undo(icon.id); laterOn()
        assertEquals(listOf("photo [1]", "undo [1]"), r.marks.calls)
        assertEquals(unmarked(downloads), r.state.list.value)
    }

    @Test
    fun `marked rows are gone when the screen is opened again, and nothing waiting is said when all were marked`() = runTest {
        val r = rig()
        r.state.markPhoto(icon.id); laterOn(); r.state.markNotPhoto(logo.id); laterOn()
        assertEquals(0, r.loaded.waiting)
        assertEquals(2, r.rows.size)
        r.section.value = Section.MyPhotos; runCurrent()
        r.section.value = Section.LeftOut; runCurrent()
        assertEquals(unmarked(), r.state.list.value)
    }

    @Test
    fun `a double-click never marks and undoes, nor marks twice`() = runTest {
        val r = rig()
        r.state.markPhoto(icon.id); runCurrent()
        // The second click lands on Undo, which has taken the button's place.
        r.state.undo(icon.id); runCurrent()
        // Or on another row, when the rows have moved.
        r.state.markPhoto(logo.id); runCurrent()
        assertEquals(listOf("photo [1]"), r.marks.calls)
    }

    @Test
    fun `a press on a row whose mark is still being saved is ignored`() = runTest {
        val r = rig()
        val gate = CompletableDeferred<Unit>()
        r.marks.answer = { gate.await(); SaveResult.Ok(Unit) }
        r.state.markPhoto(icon.id); laterOn()
        r.state.markNotPhoto(icon.id); laterOn()
        assertEquals(RowMark.None, r.rows[1])
        gate.complete(Unit); runCurrent()
        assertEquals(listOf("photo [1]"), r.marks.calls)
        assertEquals(RowMark.Photo, r.rows[1])
    }

    @Test
    fun `an image that no longer waits when it is marked loses its row`() = runTest {
        val r = rig()
        r.marks.unchangeable += icon.id
        r.review.folders = listOf(downloads.copy(images = listOf(logo)))
        r.state.markPhoto(icon.id); laterOn()
        assertEquals(mapOf<Long, RowMark>(2L to RowMark.None), r.rows)
    }

    // ---- Marking a whole folder ----

    @Test
    fun `none of these are photos marks the folder's waiting images at once, with one undo on the heading`() = runTest {
        val more = downloads.copy(images = downloads.images + LeftOutItem(PhotoId(5), "z.png"))
        val r = rig(folders = listOf(more, sent))
        r.state.markPhoto(icon.id); laterOn()
        r.state.markFolder(downloads.id); laterOn()
        assertEquals(listOf("photo [1]", "not photos [2, 5]"), r.marks.calls)
        assertEquals(listOf(2, null), r.loaded.groups.map { it.marked })
        val withFolder = RowMark.WithFolder
        assertEquals(mapOf(1L to RowMark.Photo, 2L to withFolder, 5L to withFolder, 3L to RowMark.None), r.rows)
        assertEquals(1 to 1, r.loaded.waiting to r.loaded.waitingFolders)
        r.state.undoFolder(downloads.id); laterOn()
        assertEquals("undo [2, 5]", r.marks.calls.last())
        assertEquals(mapOf(1L to RowMark.Photo, 2L to RowMark.None, 5L to RowMark.None, 3L to RowMark.None), r.rows)
        assertTrue(r.loaded.groups.first().canMarkAll)
    }

    @Test
    fun `a row undone after its folder was marked waits again, and the heading keeps its own undo`() = runTest {
        val r = rig()
        r.state.markPhoto(icon.id); laterOn()
        r.state.markFolder(downloads.id); laterOn()
        r.state.undo(icon.id); laterOn()
        assertEquals(mapOf(1L to RowMark.None, 2L to RowMark.WithFolder), r.rows)
        assertEquals(1, r.loaded.groups.single().marked)
    }

    @Test
    fun `a double-click on the folder's button marks it and leaves it marked`() = runTest {
        val r = rig()
        r.state.markFolder(downloads.id); runCurrent()
        r.state.undoFolder(downloads.id); r.state.markFolder(downloads.id); runCurrent()
        assertEquals(listOf("not photos [1, 2]"), r.marks.calls)
    }

    // ---- The list changing while it is open ----

    @Test
    fun `a change to the library brings in new images and drops those gone, while marked rows and the old list stay`() = runTest {
        val r = rig()
        r.state.markNotPhoto(icon.id); laterOn()
        val gate = CompletableDeferred<Unit>()
        r.review.beforeList = { gate.await() }
        r.review.folders = listOf(downloads.copy(images = listOf(icon)), sent)
        r.libraryChanged(); runCurrent()
        assertEquals(setOf(1L, 2L), r.rows.keys, "the old list shows until the new one is read")
        gate.complete(Unit); runCurrent()
        assertEquals(mapOf(1L to RowMark.NotPhoto, 3L to RowMark.None), r.rows)
    }

    @Test
    fun `an image marked while the list is being read keeps its row`() = runTest {
        val r = rig()
        val gate = CompletableDeferred<Unit>()
        r.review.beforeList = { gate.await() }
        r.libraryChanged(); runCurrent()
        r.state.markPhoto(icon.id); laterOn()
        gate.complete(Unit); runCurrent()
        assertEquals(mapOf(1L to RowMark.Photo, 2L to RowMark.None), r.rows)
    }

    @Test
    fun `the image shown goes with its row, and stays while its row does`() = runTest {
        val r = rig()
        r.state.show(icon); runCurrent()
        r.state.markPhoto(icon.id); laterOn()
        assertEquals(icon, r.state.shown.value?.item)
        r.state.show(logo); runCurrent()
        r.review.folders = listOf(downloads.copy(images = listOf(icon)))
        r.libraryChanged(); runCurrent()
        assertNull(r.state.shown.value)
        assertEquals(setOf(1L), r.rows.keys)
    }

    @Test
    fun `a mark still being saved when the screen is left is saved, and does not show at the next visit`() = runTest {
        val r = rig()
        val gate = CompletableDeferred<Unit>()
        r.marks.answer = { gate.await(); SaveResult.Ok(Unit) }
        r.state.markPhoto(icon.id); laterOn()
        r.section.value = Section.MyPhotos; runCurrent()
        r.section.value = Section.LeftOut; runCurrent()
        gate.complete(Unit); runCurrent()
        assertEquals(Verdict.PHOTO, r.marks.saved[icon.id])
        assertEquals(mapOf<Long, RowMark>(2L to RowMark.None), r.rows)
    }

    // ---- The message about a photo taken out ----

    @Test
    fun `marking the image a taken-out message is about removes the message`() = runTest {
        val r = rig()
        fun message(id: PhotoId) = ActionMessage.TakenOut("x.png", Mark(listOf(ChoiceMade(id, null, Verdict.LEFT_OUT))))
        r.messages.showAction(message(logo.id))
        r.state.markPhoto(icon.id); laterOn()
        assertEquals(message(logo.id), r.messages.action.value)
        r.state.markFolder(downloads.id); laterOn()
        assertNull(r.messages.action.value)
    }

    // ---- Something going wrong unexpectedly ----

    @Test
    fun `a mark or an undo that can't be saved leaves the list as it was, and is reported`() = runTest {
        for (failure in listOf<suspend () -> SaveResult<Unit>>({ SaveResult.DiskFull }, { error("broken") })) {
            val r = rig(folders = listOf(downloads, sent))
            r.state.markPhoto(icon.id); laterOn(); r.state.markFolder(sent.id); laterOn()
            val before = r.state.list.value
            r.marks.answer = failure
            r.state.markNotPhoto(logo.id); laterOn(); r.state.undo(icon.id); laterOn(); r.state.undoFolder(sent.id); laterOn()
            laterOn(); r.state.markFolder(downloads.id); laterOn()
            assertEquals(before, r.state.list.value)
            assertEquals(4, r.problems.size)
            r.marks.answer = { SaveResult.Ok(Unit) }
            laterOn(); r.state.markNotPhoto(logo.id); laterOn()
            assertEquals(RowMark.NotPhoto, r.rows[2], "it can be tried again")
        }
    }

    @Test
    fun `an unexpected failure reading the list or an image is not hidden`() = runTest {
        for (failing in listOf<(FakeReview, Throwable) -> Unit>(
            { review, e -> review.beforeList = { throw e } },
            { review, e -> review.beforeShow = { throw e } },
        )) {
            val failure = IllegalStateException("broken")
            val seen = mutableListOf<Throwable>()
            val scope = CoroutineScope(
                StandardTestDispatcher(testScheduler) + SupervisorJob() + CoroutineExceptionHandler { _, e -> seen += e },
            )
            val r = rig(open = false, scope = scope)
            failing(r.review, failure)
            r.section.value = Section.LeftOut; runCurrent()
            r.state.show(icon); runCurrent()
            assertEquals(failure.message, seen.single().message)
            scope.cancel()
        }
    }
}
