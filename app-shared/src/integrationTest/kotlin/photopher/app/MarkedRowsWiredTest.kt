package photopher.app

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.jupiter.api.condition.EnabledOnOs
import org.junit.jupiter.api.condition.OS
import org.junit.jupiter.api.io.TempDir
import photopher.core.grouping.Grouping
import photopher.core.photo.PhotoId
import photopher.core.place.UpperCaseUtf16PathKeys
import photopher.core.ports.SystemClock
import photopher.core.ports.TargetSize
import photopher.core.work.LockJob
import photopher.core.work.LockOutcome
import photopher.services.gone.GoneFile
import photopher.services.library.Library
import photopher.services.photo.PictureReader
import photopher.services.review.Marks
import photopher.services.review.PhotoPreviews
import photopher.services.review.Review
import photopher.services.scan.Reachability
import photopher.services.work.WorkQueue
import photopher.ui.nav.Section
import photopher.ui.photo.SkiaPictureConverter
import photopher.ui.review.LeftOutList
import photopher.ui.review.LeftOutRow
import photopher.ui.review.ReviewState
import photopher.ui.review.RowMark
import photopher.ui.shell.DoublePressGuard
import photopher.ui.shell.MessagesState
import java.nio.file.Files
import java.nio.file.Path
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.time.Duration.Companion.seconds

/**
 * The rows she has marked in Images left out while a look finds that their files went, came back or were replaced, over real
 * files, catalog, library and work queue. In each look nothing else in the library changes, so the list has only that to go by.
 */
@EnabledOnOs(OS.WINDOWS)
class MarkedRowsWiredTest {
    @TempDir
    lateinit var temp: Path

    private val pictures: Path get() = temp.resolve("Pictures")
    private val one: Path get() = pictures.resolve("Screenshot 1.jpg")
    private val two: Path get() = pictures.resolve("Screenshot 2.jpg")

    /** The list as it is on screen, with every press made on the thread the state holder belongs to. */
    private class Screen(val rig: ScanRig, val queue: WorkQueue, val scope: CoroutineScope, val state: ReviewState) {
        private val groups get() = (state.list.value as? LeftOutList.Loaded)?.groups.orEmpty()
        private val rows: List<LeftOutRow> get() = groups.flatMap { it.rows }

        fun row(name: String): LeftOutRow = rows.single { it.item.fileName == name }

        fun press(what: ReviewState.() -> Unit) = runBlocking { withContext(scope.coroutineContext.minusKey(Job)) { state.what() } }

        fun markFolder() = press { markFolder(groups.single().folder.id) }

        /** Waits for the list to have exactly the files [expected], each with its mark. */
        fun awaitRows(vararg expected: Pair<String, RowMark>) {
            fun now() = rows.map { it.item.fileName to it.mark }
            runBlocking { withTimeoutOrNull(10.seconds) { state.list.first { now() == expected.toList() } } }
            assertEquals(expected.toList(), now())
        }

        fun look() = runBlocking {
            val outcome = async(start = CoroutineStart.UNDISPATCHED) { queue.outcomes.first() }
            queue.send(LockJob.LookForNewPhotos)
            assertIs<LockOutcome.Finished>(withTimeout(60.seconds) { outcome.await() })
        }
    }

    /** Runs [body] with Images left out open over two images that wait there and one photo. */
    private fun onScreen(body: Screen.() -> Unit) {
        writeDatedPicture(one, TAKEN, 320, 240)
        writeDatedPicture(two, TAKEN, 321, 240)
        writeDatedPicture(pictures.resolve("holiday.jpg"), TAKEN, 322, 240)
        ScanRig(temp.resolve("appdata"), listOf(pictures)).use { rig ->
            rig.firstScan(rig.track(pictures))
            // Stands in for the main thread: one at a time.
            val scope = CoroutineScope(Job() + rig.dispatchers.cpu.limitedParallelism(1))
            val queue = WorkQueue(listOf(rig.assembly.scanner), SystemClock)
            val library = Library(rig.catalog, rig.catalog.changes, rig.catalog, queue.lockState, rig.dispatchers.library)
            try {
                runBlocking { library.start(scope) }
                queue.start(scope, library)
                val previews = PhotoPreviews(rig.catalog, rig.files, rig.assembly.metadata, rig.assembly.previewMaker, rig.previews, UpperCaseUtf16PathKeys, scope)
                val review = Review(
                    rig.catalog, library.snapshot, Grouping(Locale.US), Locale.US,
                    PictureReader(rig.catalog, rig.files, rig.assembly.metadata, rig.assembly.decoder), rig.dispatchers.cpu,
                )
                val state = ReviewState(
                    MutableStateFlow(Section.LeftOut), library.snapshot, review,
                    GoneFile(rig.catalog, rig.catalog, rig.files, Reachability(rig.files, rig.drives), UpperCaseUtf16PathKeys), Marks(rig.catalog, previews), MessagesState(), DoublePressGuard(scope),
                    SkiaPictureConverter(rig.dispatchers.cpu), TargetSize.FitWithin(1920, 1080), scope,
                )
                val screen = Screen(rig, queue, scope, state)
                screen.awaitRows(ONE to RowMark.None, TWO to RowMark.None)
                screen.body()
            } finally {
                scope.cancel()
            }
        }
    }

    @Test
    fun `a row marked not a photo goes when its file has gone, and is back with its mark when the file is`() {
        onScreen {
            val bytes = Files.readAllBytes(one)
            val id: PhotoId = row(ONE).item.id
            press { markNotPhoto(id) }
            awaitRows(ONE to RowMark.NotPhoto, TWO to RowMark.None)

            Files.delete(one)
            look()
            awaitRows(TWO to RowMark.None)

            Files.write(one, bytes)
            look()
            awaitRows(ONE to RowMark.NotPhoto, TWO to RowMark.None)
            assertEquals(id, row(ONE).item.id)
            // Not the second press of a double-click.
            runBlocking { delay(DoublePressGuard.HOLD_MILLIS + 100) }
            press { undo(id) }
            awaitRows(ONE to RowMark.None, TWO to RowMark.None)
        }
    }

    @Test
    fun `rows marked together with their folder go when their files have gone`() {
        onScreen {
            markFolder()
            awaitRows(ONE to RowMark.WithFolder, TWO to RowMark.WithFolder)
            Files.delete(one)
            look()
            awaitRows(TWO to RowMark.WithFolder)
            Files.delete(two)
            look()
            awaitRows()
        }
    }

    @Test
    fun `a different file in the place of a marked image waits with no mark`() {
        onScreen {
            val id = row(ONE).item.id
            press { markNotPhoto(id) }
            awaitRows(ONE to RowMark.NotPhoto, TWO to RowMark.None)
            // No date or camera, and another size: a different image.
            writePicture(one, width = 200, height = 100)
            look()
            awaitRows(ONE to RowMark.None, TWO to RowMark.None)
        }
    }

    @Test
    fun `a row marked as a photo goes when its file has gone, and is back when the file is`() {
        onScreen {
            val bytes = Files.readAllBytes(one)
            press { markPhoto(row(ONE).item.id) }
            awaitRows(ONE to RowMark.Photo, TWO to RowMark.None)
            Files.delete(one)
            look()
            awaitRows(TWO to RowMark.None)
            Files.write(one, bytes)
            look()
            awaitRows(ONE to RowMark.Photo, TWO to RowMark.None)
        }
    }

    private companion object {
        const val TAKEN = "2024:01:02 10:15:30"
        const val ONE = "Screenshot 1.jpg"
        const val TWO = "Screenshot 2.jpg"
    }
}
