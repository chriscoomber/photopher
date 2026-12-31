package photopher.app

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.jupiter.api.io.TempDir
import photopher.core.album.AlbumId
import photopher.core.grouping.Grouping
import photopher.core.grouping.ShowBy
import photopher.core.photo.PhotoId
import photopher.core.ports.Clipboard
import photopher.core.ports.ClipboardResult
import photopher.core.ports.KnownFolder
import photopher.core.ports.KnownFolderKind
import photopher.core.ports.RgbaPicture
import photopher.ui.fullwindow.FullWindowState
import photopher.ui.nav.NavState
import photopher.ui.nav.Section
import photopher.ui.photo.PhotoSteps
import photopher.ui.photo.PhotoViewState
import photopher.ui.photo.PictureView
import photopher.ui.photo.SkiaPictureConverter
import photopher.ui.photo.StepResult
import photopher.ui.settings.ExplanationChoice
import photopher.ui.settings.SettingsState
import photopher.ui.shell.DoublePressGuard
import photopher.ui.shell.GoneOnUse
import photopher.ui.shell.MessagesState
import java.nio.file.Files
import java.nio.file.Path
import java.util.Locale
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

/**
 * Full window mode over the wired app root, with the state holders the window uses, over temp folders: whether it is
 * explained is kept from one start to the next, and it shows real photo files upright. No window is opened.
 */
class FullWindowEndToEndTest {
    @TempDir
    lateinit var temp: Path

    private object NoClipboard : Clipboard {
        override suspend fun putImage(picture: RgbaPicture): ClipboardResult = ClipboardResult.Put
    }

    private object OnePhoto : PhotoSteps {
        override fun previous() = StepResult.ONLY_PHOTO
        override fun next() = StepResult.ONLY_PHOTO
    }

    /** Starts the app, enters full window mode, and runs [body]; gives whether the mode was explained. */
    private fun entering(body: suspend (FullWindowState, SettingsState) -> Unit): Boolean =
        WiredRun(temp.resolve("appdata"), emptyList(), NoClipboard, ProductionDispatchers.create()).start { app ->
            val oneThread = Dispatchers.Default.limitedParallelism(1)
            val scope = CoroutineScope(SupervisorJob() + oneThread)
            val parts = app.parts
            try {
                runBlocking {
                    withContext(oneThread) {
                        val nav = NavState(parts.snapshot, Grouping(Locale.US), parts.dispatchers.cpu, scope, ShowBy.FOLDER)
                        val fullWindow = FullWindowState(nav, OnePhoto, parts.prefs, scope)
                        val settings = SettingsState(nav.section, parts.prefs, scope)
                        nav.goToAlbum(AlbumId(1))
                        nav.openAlbumPhoto(PhotoId(1))
                        fullWindow.enter()
                        fullWindow.explaining.value.also {
                            nav.goToSettings()
                            assertEquals(Section.Settings, nav.section.value)
                            body(fullWindow, settings)
                        }
                    }
                }
            } finally {
                scope.cancel()
            }
        }

    /** What full window mode shows for the two photos of the only folder: the photo it is entered at, and the next. */
    private fun bothInFullWindow(app: StartedApp): List<ImageBitmap> {
        val oneThread = Dispatchers.Default.limitedParallelism(1)
        val scope = CoroutineScope(SupervisorJob() + oneThread)
        val parts = app.parts
        val cpu = parts.dispatchers.cpu
        try {
            return runBlocking(oneThread) {
                val grouping = Grouping(Locale.US)
                val nav = NavState(parts.snapshot, grouping, cpu, scope, ShowBy.FOLDER)
                val messages = MessagesState()
                val doublePress = DoublePressGuard(scope)
                val photoView = PhotoViewState(
                    nav, parts.snapshot, grouping, parts.pictures, parts.facts, parts.sharing,
                    GoneOnUse(parts.gone, nav, parts.snapshot, grouping, messages, doublePress, cpu, scope), parts.marks, parts.albums,
                    SkiaPictureConverter(cpu), messages, doublePress, parts.viewTarget, cpu, scope,
                )
                val fullWindow = FullWindowState(nav, photoView, parts.prefs, scope)
                suspend fun picture(id: PhotoId) = withTimeout(20.seconds) {
                    photoView.screen.mapNotNull { screen -> (screen?.picture as? PictureView.Shown)?.bitmap.takeIf { screen?.photo == id } }.first()
                }
                withTimeout(20.seconds) { nav.shown.filterNotNull().first() }
                nav.showTopLevelFolder(app.tiles().single().key)
                val photos = withTimeout(20.seconds) { nav.shown.filterNotNull().first { it.level.photos.size == 2 }.level.photos }
                nav.openPhoto(photos[0])
                fullWindow.enter()
                val first = picture(photos[0])
                fullWindow.nextByKey()
                val second = picture(photos[1])
                assertTrue(nav.fullWindow.value)
                listOf(first, second)
            }
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun `a photo stored on its side is upright in full window mode`() {
        val pictures = Files.createDirectories(temp.resolve("Pictures"))
        for (n in listOf(1, 6)) Files.write(pictures.resolve("p$n.jpg"), fixture("orientation/orientation-$n.jpg"))
        WiredRun(temp.resolve("appdata"), listOf(KnownFolder(KnownFolderKind.PICTURES, pictures)), NoClipboard, ProductionDispatchers.create()).start { app ->
            app.completeWelcome()
            val (first, second) = bothInFullWindow(app).map { it.toPixelMap() }
            assertTrue(first.width != first.height, "a square picture can't show whether it was turned")
            assertEquals(first.width to first.height, second.width to second.height)
            for ((x, y) in listOf(1 to 1, 3 to 1, 1 to 3, 3 to 3)) {
                val expected = first[first.width * x / 4, first.height * y / 4]
                val actual = second[first.width * x / 4, first.height * y / 4]
                val off = maxOf(abs(expected.red - actual.red), abs(expected.green - actual.green), abs(expected.blue - actual.blue))
                assertTrue(off < 0.16f, "at $x/4, $y/4 it is $actual, not $expected")
            }
        }
    }

    @Test
    fun `turning the explanation off, and on again in Settings, both last over a restart`() {
        val explained = entering { fullWindow, settings ->
            fullWindow.dontExplainAgain()
            withTimeout(20.seconds) { settings.explanation.first { it == ExplanationChoice.NOT_SHOWN } }
        }
        assertEquals(true, explained)
        val afterTurningOff = entering { _, settings ->
            assertEquals(ExplanationChoice.NOT_SHOWN, settings.explanation.value)
            settings.explainAgain()
            withTimeout(20.seconds) { settings.explanation.first { it == ExplanationChoice.JUST_ASKED_FOR } }
        }
        assertEquals(false, afterTurningOff)
        assertEquals(true, entering { _, settings -> assertEquals(ExplanationChoice.SHOWN, settings.explanation.value) })
    }
}
