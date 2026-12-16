package photopher.ui.welcome

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import photopher.core.ports.KnownFolderKind
import photopher.core.ports.SaveResult
import photopher.core.tracking.Suggestion
import photopher.ui.FakeFolderTracking
import photopher.ui.FakeWelcomeActions
import photopher.ui.suggestion
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class WelcomeStateTest {
    private val pictures = suggestion("Pictures", KnownFolderKind.PICTURES)
    private val desktop = suggestion("Desktop", KnownFolderKind.DESKTOP)
    private val downloads = suggestion("Downloads", KnownFolderKind.DOWNLOADS)

    private class Rig(
        val tracking: FakeFolderTracking,
        val actions: FakeWelcomeActions,
        val state: WelcomeState,
        val problems: MutableList<String>,
    ) {
        var finished = 0
    }

    private fun TestScope.rig(suggestions: List<Suggestion>): Rig {
        val tracking = FakeFolderTracking(suggestions)
        val actions = FakeWelcomeActions()
        val problems = mutableListOf<String>()
        lateinit var rig: Rig
        val state = WelcomeState(tracking, actions, { rig.finished++ }, backgroundScope) { problems += it }
        rig = Rig(tracking, actions, state, problems)
        return rig
    }

    private fun Rig.ready(): WelcomeView.Ready = state.view.value as WelcomeView.Ready

    private fun TestScope.loaded(suggestions: List<Suggestion> = listOf(pictures, desktop, downloads)): Rig =
        rig(suggestions).also {
            it.state.load()
            runCurrent()
        }

    @Test
    fun `is loading until the suggestions arrive`() = runTest {
        val r = rig(listOf(pictures))
        assertEquals(WelcomeView.Loading, r.state.view.value)
    }

    @Test
    fun `loads the suggestions with none ticked, in order`() = runTest {
        val r = loaded()
        assertEquals(
            listOf(WelcomeRow(pictures, false), WelcomeRow(desktop, false), WelcomeRow(downloads, false)),
            r.ready().rows,
        )
    }

    @Test
    fun `ticking a row ticks it and unticking unticks it`() = runTest {
        val r = loaded()
        r.state.toggle(desktop.path)
        runCurrent()
        assertEquals(listOf(false, true, false), r.ready().rows.map { it.ticked })
        r.state.toggle(desktop.path)
        runCurrent()
        assertEquals(listOf(false, false, false), r.ready().rows.map { it.ticked })
    }

    @Test
    fun `the main button is enabled only while a row is ticked`() = runTest {
        val r = loaded()
        assertFalse(r.ready().mainButtonEnabled)
        r.state.toggle(pictures.path)
        runCurrent()
        assertTrue(r.ready().mainButtonEnabled)
        r.state.toggle(pictures.path)
        runCurrent()
        assertFalse(r.ready().mainButtonEnabled)
    }

    @Test
    fun `counts the ticked rows`() = runTest {
        val r = loaded()
        assertEquals(0, r.ready().tickedCount)
        r.state.toggle(pictures.path)
        r.state.toggle(downloads.path)
        runCurrent()
        assertEquals(2, r.ready().tickedCount)
    }

    @Test
    fun `looking for photos passes the ticked suggestions in their order and finishes`() = runTest {
        val r = loaded()
        r.state.toggle(downloads.path)
        r.state.toggle(pictures.path)
        runCurrent()
        r.state.lookForPhotos()
        runCurrent()
        assertEquals(listOf(pictures, downloads), r.actions.completeCalls.single())
        assertEquals(1, r.finished)
    }

    @Test
    fun `a full disk keeps the screen and lets the user press again`() = runTest {
        val r = loaded()
        r.state.toggle(pictures.path)
        runCurrent()
        r.actions.completeAnswer = { SaveResult.DiskFull }
        r.state.lookForPhotos()
        runCurrent()
        assertEquals(0, r.finished)
        assertEquals(1, r.problems.size)
        assertTrue(r.problems.single().contains("the disk is full"), r.problems.single())
        assertEquals(listOf(true, false, false), r.ready().rows.map { it.ticked })

        r.actions.completeAnswer = { SaveResult.Ok(Unit) }
        r.state.lookForPhotos()
        runCurrent()
        assertEquals(2, r.actions.completeCalls.size)
        assertEquals(1, r.finished)
    }

    @Test
    fun `not now skips and finishes`() = runTest {
        val r = loaded()
        r.state.notNow()
        runCurrent()
        assertEquals(1, r.actions.skipCalls)
        assertEquals(1, r.finished)
        assertTrue(r.actions.completeCalls.isEmpty())
    }

    @Test
    fun `a full disk on not now keeps the screen and reports it`() = runTest {
        val r = loaded()
        r.actions.skipAnswer = { SaveResult.DiskFull }
        r.state.notNow()
        runCurrent()
        assertEquals(0, r.finished)
        assertEquals(1, r.problems.size)
        assertTrue(r.state.view.value is WelcomeView.Ready)
    }

    @Test
    fun `a second press while saving is ignored`() = runTest {
        val r = loaded()
        r.state.toggle(pictures.path)
        runCurrent()
        val release = CompletableDeferred<Unit>()
        r.actions.completeAnswer = {
            release.await()
            SaveResult.Ok(Unit)
        }
        r.state.lookForPhotos()
        runCurrent()
        r.state.lookForPhotos()
        runCurrent()
        assertEquals(1, r.actions.completeCalls.size)
        release.complete(Unit)
        runCurrent()
        assertEquals(1, r.actions.completeCalls.size)
        assertEquals(1, r.finished)
    }

    @Test
    fun `looking for photos with nothing ticked does nothing`() = runTest {
        val r = loaded()
        val before = r.state.view.value
        r.state.lookForPhotos()
        runCurrent()
        assertTrue(r.actions.completeCalls.isEmpty(), "no call to save")
        assertEquals(0, r.finished)
        assertTrue(r.problems.isEmpty())
        assertEquals(before, r.state.view.value)
    }

    @Test
    fun `looking for photos after everything is unticked again does nothing`() = runTest {
        val r = loaded()
        r.state.toggle(pictures.path)
        r.state.toggle(pictures.path)
        runCurrent()
        r.state.lookForPhotos()
        runCurrent()
        assertTrue(r.actions.completeCalls.isEmpty())
        assertEquals(0, r.finished)
    }

    @Test
    fun `with no suggestions there are no rows`() = runTest {
        val r = loaded(emptyList())
        assertEquals(emptyList(), r.ready().rows)
        assertFalse(r.ready().hasSuggestions)
        assertFalse(r.ready().mainButtonEnabled)
        assertEquals(0, r.ready().tickedCount)
    }

    @Test
    fun `with suggestions the screen has suggestions`() = runTest {
        val r = loaded()
        assertTrue(r.ready().hasSuggestions)
    }

    @Test
    fun `loading twice loads once`() = runTest {
        val r = rig(listOf(pictures))
        r.state.load()
        r.state.load()
        runCurrent()
        r.state.load()
        runCurrent()
        assertEquals(1, r.tracking.suggestionCalls)
    }
}
