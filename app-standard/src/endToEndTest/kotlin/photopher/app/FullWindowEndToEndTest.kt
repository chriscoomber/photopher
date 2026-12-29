package photopher.app

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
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
import photopher.core.ports.RgbaPicture
import photopher.ui.fullwindow.FullWindowState
import photopher.ui.nav.NavState
import photopher.ui.nav.Section
import photopher.ui.photo.PhotoSteps
import photopher.ui.photo.StepResult
import photopher.ui.settings.ExplanationChoice
import photopher.ui.settings.SettingsState
import java.nio.file.Path
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.seconds

/**
 * Whether full window mode is explained, kept from one start to the next: the wired app root and its real settings file,
 * with the state holders the window uses, over a temp folder. No window is opened.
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
