package photopher.ui.review

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import photopher.core.photo.PhotoId
import photopher.core.place.FolderId
import photopher.core.ports.RgbaPicture
import photopher.core.ports.TargetSize
import photopher.services.photo.ImageResult
import photopher.services.review.LeftOutFolder
import photopher.services.review.LeftOutItem
import photopher.services.review.LeftOutReview
import photopher.ui.nav.Section
import photopher.ui.photo.PictureView
import photopher.ui.previewBitmap
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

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
        val gates = mutableMapOf<PhotoId, CompletableDeferred<Unit>>()
        val cancelled = mutableListOf<PhotoId>()
        var beforeList: suspend () -> Unit = {}
        var beforeShow: suspend () -> Unit = {}

        override suspend fun leftOut(): List<LeftOutFolder> {
            lists++
            beforeList()
            return folders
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
            return if (id in damaged) ImageResult.Damaged else ImageResult.Loaded(RgbaPicture(1, 1, ByteArray(4)))
        }
    }

    private class Rig(val section: MutableStateFlow<Section>, val review: FakeReview, val state: ReviewState)

    private fun TestScope.rig(open: Boolean = true, folders: List<LeftOutFolder> = listOf(downloads), scope: CoroutineScope = backgroundScope): Rig {
        val section = MutableStateFlow(if (open) Section.LEFT_OUT else Section.MY_PHOTOS)
        val review = FakeReview(folders)
        val state = ReviewState(section, review, { previewBitmap(1) }, target, scope)
        runCurrent()
        return Rig(section, review, state)
    }

    // ---- The list ----

    @Test
    fun `reads nothing until the screen is opened`() = runTest {
        val r = rig(open = false)
        assertEquals(0, r.review.lists)
        r.section.value = Section.LEFT_OUT; runCurrent()
        assertEquals(1, r.review.lists)
        assertEquals(LeftOutList.Loaded(listOf(downloads)), r.state.list.value)
    }

    @Test
    fun `is loading until the list has been read`() = runTest {
        val gate = CompletableDeferred<Unit>()
        val r = rig(open = false)
        r.review.beforeList = { gate.await() }
        r.section.value = Section.LEFT_OUT; runCurrent()
        assertEquals(LeftOutList.Loading, r.state.list.value)
        gate.complete(Unit); runCurrent()
        assertIs<LeftOutList.Loaded>(r.state.list.value)
    }

    @Test
    fun `counts the images and the folders`() = runTest {
        val sent = LeftOutFolder(FolderId(11), "Pictures", "C:\\Pictures", listOf(LeftOutItem(PhotoId(3), "a.png")))
        val list = assertIs<LeftOutList.Loaded>(rig(folders = listOf(downloads, sent)).state.list.value)
        assertEquals(3, list.images)
    }

    @Test
    fun `reads the list again each time it is opened, never showing the old one`() = runTest {
        val r = rig()
        r.section.value = Section.MY_PHOTOS; runCurrent()
        assertEquals(LeftOutList.Loading, r.state.list.value)
        r.review.folders = emptyList()
        r.section.value = Section.LEFT_OUT; runCurrent()
        assertEquals(2, r.review.lists)
        assertEquals(LeftOutList.Loaded(emptyList()), r.state.list.value)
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
        assertEquals(ShownImage(icon, PictureView.Loading, press = 1), r.state.shown.value)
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
        assertEquals(LeftOutList.Loaded(listOf(downloads)), r.state.list.value)
    }

    @Test
    fun `leaving the screen drops the image and cancels its read, so nothing is shown when it opens again`() = runTest {
        val r = rig()
        r.review.gates[icon.id] = CompletableDeferred()
        r.state.show(icon); runCurrent()
        r.section.value = Section.MY_PHOTOS; runCurrent()
        assertEquals(listOf(icon.id), r.review.cancelled)
        r.section.value = Section.LEFT_OUT; runCurrent()
        assertNull(r.state.shown.value)
    }

    // ---- Something going wrong unexpectedly ----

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
            r.section.value = Section.LEFT_OUT; runCurrent()
            r.state.show(icon); runCurrent()
            assertEquals(failure.message, seen.single().message)
            scope.cancel()
        }
    }
}
