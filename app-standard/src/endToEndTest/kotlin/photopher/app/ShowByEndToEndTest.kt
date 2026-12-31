package photopher.app

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.jupiter.api.io.TempDir
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource
import photopher.core.grouping.GroupKey
import photopher.core.grouping.GroupLevel
import photopher.core.grouping.Grouping
import photopher.core.grouping.ShowBy
import photopher.core.ports.Clipboard
import photopher.core.ports.ClipboardResult
import photopher.core.ports.KnownFolder
import photopher.core.ports.KnownFolderKind
import photopher.core.ports.RgbaPicture
import photopher.core.work.LockKind
import photopher.core.work.LockState
import photopher.ui.browse.ShowByChoice
import photopher.ui.nav.NavState
import photopher.ui.shell.AfterChange
import photopher.ui.shell.FolderAddedNotice
import photopher.ui.shell.MessagesState
import java.nio.file.Files
import java.nio.file.Path
import java.util.Collections
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.time.Duration.Companion.seconds

/**
 * Show by kept from one start to the next: the wired app root and its real settings file, with the state holders the
 * window uses, over temp folders. No window is opened.
 */
class ShowByEndToEndTest {
    @TempDir
    lateinit var temp: Path

    private val appData by lazy { temp.resolve("appdata") }
    private val pictures by lazy { temp.resolve("Pictures") }

    private object NoClipboard : Clipboard {
        override suspend fun putImage(picture: RgbaPicture): ClipboardResult = ClipboardResult.Put
    }

    private fun <T> start(body: (StartedApp) -> T): T =
        WiredRun(appData, listOf(KnownFolder(KnownFolderKind.PICTURES, pictures)), NoClipboard, ProductionDispatchers.create()).start(body)

    private fun firstRun() {
        Files.createDirectories(pictures)
        for (n in 1..3) Files.write(pictures.resolve("p$n.jpg"), fixture("orientation/orientation-$n.jpg"))
        start { it.completeWelcome() }
    }

    /** The state holders over a started app, on one thread like the window's, with every level shown so far. */
    private class Window(app: StartedApp) : AutoCloseable {
        private val oneThread = Dispatchers.Default.limitedParallelism(1)
        private val scope = CoroutineScope(SupervisorJob() + oneThread)
        private val parts = app.parts
        private val grouping = Grouping(Locale.US)
        val levels: MutableList<GroupLevel> = Collections.synchronizedList(mutableListOf())
        val nav = NavState(parts.snapshot, grouping, parts.dispatchers.cpu, scope, parts.prefs.settings.value.showBy)
        private val choice = ShowByChoice(parts.prefs, nav, parts.lockState, scope)
        private val after = AfterChange(parts.outcomes, MessagesState(), nav, parts.snapshot, grouping, choice, parts.dispatchers.cpu, scope) {}

        init {
            scope.launch { nav.shown.filterNotNull().collect { levels += it.level } }
        }

        fun choose(showBy: ShowBy) = runBlocking {
            withContext(oneThread) { choice.choose(showBy) }
            await { it.key == GroupKey.Top(showBy) }
        }

        fun showThem(notice: FolderAddedNotice) = runBlocking { withContext(oneThread) { after.showThem(notice) } }

        fun await(condition: (GroupLevel) -> Boolean): GroupLevel = runBlocking {
            withTimeout(20.seconds) { nav.shown.filterNotNull().first { condition(it.level) }.level }
        }

        override fun close() = scope.cancel()
    }

    @ParameterizedTest
    @EnumSource(ShowBy::class)
    fun `the next start opens by the last choice from the first level on, during the startup check too`(showBy: ShowBy) {
        firstRun()
        start { app ->
            app.awaitScanEnd()
            Window(app).use { window ->
                // Leave Folder and come back for the Folder case, so each choice is really made and saved.
                if (showBy == ShowBy.FOLDER) window.choose(ShowBy.CAMERA)
                window.choose(showBy)
            }
        }
        start { app ->
            assertEquals(LockKind.STARTUP_CHECK, assertIs<LockState.Locked>(app.parts.lockState.value).kind)
            Window(app).use { window ->
                // The list of all photos has no groups; every other choice opens at its groups.
                if (showBy == ShowBy.ALL_PHOTOS) window.await { it.tiles.isEmpty() && it.photos.isNotEmpty() } else window.await { it.tiles.isNotEmpty() }
                app.awaitScanEnd()
                assertEquals(setOf<GroupKey>(GroupKey.Top(showBy)), window.levels.map { it.key }.toSet())
            }
        }
    }

    @Test
    fun `Show them goes to the folder and the next start opens by folder`() {
        firstRun()
        start { app ->
            app.awaitScanEnd()
            Window(app).use { window ->
                window.choose(ShowBy.CAMERA)
                val tracked = app.parts.snapshot.value.trackedFolders.single()
                window.showThem(FolderAddedNotice(tracked.id, tracked.name, FolderAddedNotice.Found(3)))
                assertEquals(3, window.await { it.key is GroupKey.Folder }.photos.size)
            }
        }
        start { app -> assertEquals(ShowBy.FOLDER, app.parts.prefs.settings.value.showBy) }
    }

    @Test
    fun `a settings file that can't be understood never stops the start`() {
        firstRun()
        Files.writeString(appData.resolve("settings.json"), "{\"showBy\":")
        start { app ->
            app.awaitScanEnd()
            Window(app).use { window -> assertEquals(1, window.await { it.key == GroupKey.Top(ShowBy.FOLDER) }.tiles.size) }
        }
    }
}
