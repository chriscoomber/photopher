package photopher.ui.fullwindow

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import photopher.core.album.AlbumId
import photopher.core.grouping.Grouping
import photopher.core.grouping.ShowBy
import photopher.core.photo.PhotoId
import photopher.core.ports.SaveResult
import photopher.core.ports.SettingsFile
import photopher.core.ports.SettingsLoad
import photopher.core.settings.Settings
import photopher.services.settings.Prefs
import photopher.ui.nav.NavState
import photopher.ui.photo.PhotoSteps
import photopher.ui.photo.StepResult
import photopher.ui.snapshotOf
import java.io.IOException
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class FullWindowStateTest {
    /** The photos 1 to [count], with photo [at] open; [taken] is every step that was asked for. */
    private class FakeSteps(var at: Int, val count: Int) : PhotoSteps {
        override fun previous() = step(-1)
        override fun next() = step(1)

        private fun step(by: Int): StepResult = when {
            count == 1 -> StepResult.ONLY_PHOTO
            at + by !in 1..count -> StepResult.AT_END
            else -> StepResult.STEPPED.also { at += by }
        }
    }

    private class FakeFile(var settings: Settings) : SettingsFile {
        var beforeSave: suspend () -> SaveResult<Unit> = { SaveResult.Ok(Unit) }

        override suspend fun load(): SettingsLoad = SettingsLoad.Ok(settings)
        override suspend fun save(settings: Settings): SaveResult<Unit> = beforeSave().also { if (it is SaveResult.Ok) this.settings = settings }
    }

    private class Rig(val nav: NavState, val steps: FakeSteps, val file: FakeFile, val prefs: Prefs, val problems: List<String>, val state: FullWindowState)

    /** A photo of an album is open, [at] of [count], in the photo view. */
    private suspend fun TestScope.rig(at: Int = 2, count: Int = 3, explain: Boolean = false): Rig {
        val nav = NavState(MutableStateFlow(snapshotOf(1)), Grouping(Locale.ENGLISH), StandardTestDispatcher(testScheduler), backgroundScope, ShowBy.FOLDER)
        nav.goToAlbum(AlbumId(1))
        nav.openAlbumPhoto(PhotoId(1))
        val steps = FakeSteps(at, count)
        val file = FakeFile(Settings(explainFullWindow = explain))
        val prefs = Prefs.load(file)
        val problems = mutableListOf<String>()
        return Rig(nav, steps, file, prefs, problems, FullWindowState(nav, steps, prefs, backgroundScope) { problems += it }).also { runCurrent() }
    }

    @Test
    fun `entering explains the mode until she asks not to be shown it again`() = runTest {
        val r = rig(explain = true)
        repeat(2) {
            r.state.enter()
            assertTrue(r.nav.fullWindow.value)
            assertTrue(r.state.explaining.value)
            r.state.closeExplanation()
            assertFalse(r.state.explaining.value)
            assertTrue(r.nav.fullWindow.value)
            r.state.leave()
        }
        r.state.enter()
        r.state.dontExplainAgain()
        assertFalse(r.state.explaining.value)
        runCurrent()
        assertFalse(r.file.settings.explainFullWindow)
        r.state.leave()
        r.state.enter()
        assertFalse(r.state.explaining.value)
    }

    @Test
    fun `it is not explained again while stepping in the same visit`() = runTest {
        val r = rig(at = 1, explain = true)
        r.state.enter()
        r.state.nextByKey()
        r.state.nextByKey()
        r.state.previousByKey()
        assertFalse(r.state.explaining.value)
    }

    @Test
    fun `an arrow or a click on Previous or Next closes the explanation and steps`() = runTest {
        val r = rig(at = 5, count = 9, explain = true)
        for ((step, at) in listOf(r.state::nextByKey to 6, r.state::previousByKey to 5, r.state::nextByClick to 6, r.state::previousByClick to 5)) {
            r.state.enter()
            step()
            assertFalse(r.state.explaining.value)
            assertTrue(r.nav.fullWindow.value)
            assertEquals(at, r.steps.at)
            r.state.leave()
        }
    }

    @Test
    fun `leaving with the explanation open counts as OK, so it shows the next time`() = runTest {
        val r = rig(explain = true)
        r.state.enter()
        r.state.leave()
        assertFalse(r.state.explaining.value)
        assertFalse(r.nav.fullWindow.value)
        assertTrue(r.prefs.settings.value.explainFullWindow)
    }

    @Test
    fun `when the choice can't be saved the explanation closes and shows again next time`() = runTest {
        val failures: List<suspend () -> SaveResult<Unit>> = listOf({ SaveResult.DiskFull }, { throw IOException("refused") })
        for (failure in failures) {
            val r = rig(explain = true)
            r.file.beforeSave = failure
            r.state.enter()
            r.state.dontExplainAgain()
            assertFalse(r.state.explaining.value)
            runCurrent()
            assertEquals(1, r.problems.size)
            r.state.leave()
            r.state.enter()
            assertTrue(r.state.explaining.value)
        }
    }

    @Test
    fun `an arrow past an end says which end it is and keeps saying so, without moving`() = runTest {
        for ((at, press, notice) in listOf(Triple(1, FullWindowState::previousByKey, EndNotice.FIRST), Triple(3, FullWindowState::nextByKey, EndNotice.LAST))) {
            val r = rig(at)
            r.state.enter()
            repeat(3) {
                press(r.state)
                assertEquals(notice, r.state.notice.value)
                assertEquals(at, r.steps.at)
            }
        }
    }

    @Test
    fun `with one photo either arrow says it is the only one`() = runTest {
        val r = rig(at = 1, count = 1)
        r.state.enter()
        for (press in listOf(r.state::previousByKey, r.state::nextByKey)) {
            press()
            assertEquals(EndNotice.ONLY, r.state.notice.value)
            r.state.dismissNotice()
            assertNull(r.state.notice.value)
        }
    }

    @Test
    fun `an arrow past an end closes the explanation and says so`() = runTest {
        val r = rig(at = 1, explain = true)
        r.state.enter()
        r.state.previousByKey()
        assertFalse(r.state.explaining.value)
        assertEquals(EndNotice.FIRST, r.state.notice.value)
    }

    @Test
    fun `stepping away takes the notice with it, and so does leaving`() = runTest {
        val r = rig(at = 3)
        r.state.enter()
        for (step in listOf(r.state::previousByKey, r.state::previousByClick, r.state::leave)) {
            r.steps.at = 3
            r.state.nextByKey()
            assertEquals(EndNotice.LAST, r.state.notice.value)
            step()
            assertNull(r.state.notice.value)
        }
    }

    @Test
    fun `a click past an end says nothing`() = runTest {
        val r = rig(at = 1)
        r.state.enter()
        r.state.previousByClick()
        assertNull(r.state.notice.value)
    }

    @Test
    fun `when the photo view closes by itself the mode is over, with its explanation and notice`() = runTest {
        val r = rig(at = 1, explain = true)
        r.state.enter()
        runCurrent()
        r.nav.closePhoto()
        runCurrent()
        assertFalse(r.state.explaining.value)
        r.nav.openAlbumPhoto(PhotoId(1))
        r.state.enter()
        r.state.previousByKey()
        runCurrent()
        r.nav.closePhoto()
        runCurrent()
        assertNull(r.state.notice.value)
    }

    @Test
    fun `with no photo open there is nothing to enter`() = runTest {
        val r = rig(explain = true)
        r.nav.closePhoto()
        r.state.enter()
        assertFalse(r.nav.fullWindow.value)
        assertFalse(r.state.explaining.value)
    }

    @Test
    fun `the choice is saved after the explanation has gone, not before`() = runTest {
        val r = rig(explain = true)
        val gate = CompletableDeferred<Unit>()
        r.file.beforeSave = { gate.await(); SaveResult.Ok(Unit) }
        r.state.enter()
        r.state.dontExplainAgain()
        runCurrent()
        assertFalse(r.state.explaining.value)
        r.state.nextByKey()
        assertEquals(3, r.steps.at)
        gate.complete(Unit)
        runCurrent()
        assertFalse(r.prefs.settings.value.explainFullWindow)
    }
}
