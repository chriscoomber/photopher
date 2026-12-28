package photopher.ui.welcome

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import photopher.core.ports.KnownFolderKind
import photopher.core.ports.SaveResult
import photopher.core.tracking.Suggestion
import photopher.core.place.UpperCaseUtf16PathKeys
import photopher.ui.FakeFolderAdding
import photopher.ui.FakeFolderPicker
import photopher.ui.FakeFolderTracking
import photopher.ui.dialogs.FolderDialog
import photopher.ui.dialogs.FolderPickStep
import photopher.ui.dialogs.NamePurpose
import photopher.ui.dialogs.NameReason
import androidx.compose.ui.text.input.TextFieldValue
import java.nio.file.Path
import kotlin.test.assertIs
import kotlin.test.assertNull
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
        val picker: FakeFolderPicker,
        val adding: FakeFolderAdding,
        val state: WelcomeState,
        val problems: MutableList<String>,
    ) {
        var finished = 0
    }

    private fun TestScope.rig(suggestions: List<Suggestion>, scope: CoroutineScope = backgroundScope): Rig {
        val tracking = FakeFolderTracking(suggestions)
        val actions = FakeWelcomeActions()
        val picker = FakeFolderPicker()
        val adding = FakeFolderAdding()
        val problems = mutableListOf<String>()
        lateinit var rig: Rig
        val pickStep = FolderPickStep(picker, adding) { problems += it }
        val state = WelcomeState(tracking, actions, pickStep, UpperCaseUtf16PathKeys, { rig.finished++ }, scope) { problems += it }
        rig = Rig(tracking, actions, picker, adding, state, problems)
        return rig
    }

    /** Picks [path] with the folder picker, as **Choose a different folder…** does. */
    private fun TestScope.choose(r: Rig, path: String) {
        r.picker.answer = { Path.of(path) }
        r.state.chooseFolder()
        runCurrent()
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

    @Test
    fun `suggestions that fail to load show no suggestions and report the problem`() = runTest {
        val r = rig(listOf(pictures))
        val failure = IllegalStateException("catalog read failed")
        r.tracking.suggestionsAnswer = { throw failure }
        r.state.load()
        runCurrent()
        assertEquals(emptyList(), r.ready().rows)
        assertFalse(r.ready().hasSuggestions)
        assertEquals(listOf("Photopher could not find the folders to suggest: $failure"), r.problems)
        r.state.load()
        runCurrent()
        assertEquals(1, r.tracking.suggestionCalls, "a later load still does nothing")
        assertEquals(1, r.problems.size)
    }

    @Test
    fun `a system library that fails to link while loading shows no suggestions`() = runTest {
        val r = rig(listOf(pictures))
        val failure = UnsatisfiedLinkError("shell32 missing")
        r.tracking.suggestionsAnswer = { throw failure }
        r.state.load()
        runCurrent()
        assertEquals(emptyList(), r.ready().rows)
        assertEquals(listOf("Photopher could not find the folders to suggest: $failure"), r.problems)
    }

    @Test
    fun `a save that fails keeps the screen, reports the problem and lets the user press again`() = runTest {
        val r = loaded()
        r.state.toggle(pictures.path)
        runCurrent()
        val before = r.state.view.value
        val failure = IllegalStateException("name clash")
        r.actions.completeAnswer = { throw failure }
        r.state.lookForPhotos()
        runCurrent()
        assertEquals(0, r.finished)
        assertEquals(before, r.state.view.value)
        assertEquals(listOf("Photopher could not save: $failure"), r.problems)

        r.actions.completeAnswer = { SaveResult.Ok(Unit) }
        r.state.lookForPhotos()
        runCurrent()
        assertEquals(2, r.actions.completeCalls.size)
        assertEquals(1, r.finished)
    }

    @Test
    fun `a not now that fails keeps the screen, reports the problem and lets the user press again`() = runTest {
        val r = loaded()
        val before = r.state.view.value
        val failure = IllegalStateException("write failed")
        r.actions.skipAnswer = { throw failure }
        r.state.notNow()
        runCurrent()
        assertEquals(0, r.finished)
        assertEquals(before, r.state.view.value)
        assertEquals(listOf("Photopher could not save: $failure"), r.problems)

        r.actions.skipAnswer = { SaveResult.Ok(Unit) }
        r.state.notNow()
        runCurrent()
        assertEquals(2, r.actions.skipCalls)
        assertEquals(1, r.finished)
    }

    @Test
    fun `a cancelled load is not reported as a problem`() = runTest {
        val job = Job()
        val scope = CoroutineScope(StandardTestDispatcher(testScheduler) + job)
        val r = rig(listOf(pictures), scope)
        val gate = CompletableDeferred<List<Suggestion>>()
        r.tracking.suggestionsAnswer = { gate.await() }
        r.state.load()
        runCurrent()
        job.cancel(CancellationException("window closed"))
        runCurrent()
        assertTrue(r.problems.isEmpty(), r.problems.toString())
        assertEquals(WelcomeView.Loading, r.state.view.value)
    }

    @Test
    fun `an error other than a linkage error is not caught`() = runTest {
        val handled = mutableListOf<Throwable>()
        val scope = CoroutineScope(
            StandardTestDispatcher(testScheduler) + Job() + CoroutineExceptionHandler { _, e -> handled += e },
        )
        val r = rig(listOf(pictures), scope)
        val oom = OutOfMemoryError("test")
        r.tracking.suggestionsAnswer = { throw oom }
        r.state.load()
        runCurrent()
        assertEquals(listOf<Throwable>(oom), handled)
        assertEquals(WelcomeView.Loading, r.state.view.value)
        assertTrue(r.problems.isEmpty())
    }

    // ---- A folder of her own choosing ----

    @Test
    fun `choosing a different folder opens the naming dialog with Add to the list`() = runTest {
        val r = loaded()
        choose(r, "C:/Users/Mum/Holidays")
        val dialog = assertIs<FolderDialog.NameIt>(r.state.dialog.value)
        assertEquals(NamePurpose.ADD_TO_LIST, dialog.purpose)
        assertEquals("Holidays", dialog.name.field.text)
    }

    @Test
    fun `the name is checked against every row, ticked or not`() = runTest {
        val r = loaded()
        choose(r, "C:/Users/Mum/Holidays")
        val dialog = assertIs<FolderDialog.NameIt>(r.state.dialog.value)
        dialog.name.edit(TextFieldValue("desktop"))
        assertEquals(NameReason.Taken("Desktop"), dialog.name.reason)
    }

    @Test
    fun `the named folder becomes a new ticked row under that name, and the main button counts it`() = runTest {
        val r = loaded()
        choose(r, "C:/Users/Mum/Holidays")
        assertIs<FolderDialog.NameIt>(r.state.dialog.value).name.edit(TextFieldValue("Summer"))
        r.state.confirmDialog()
        runCurrent()
        assertNull(r.state.dialog.value)
        val last = r.ready().rows.last()
        assertEquals(Suggestion(null, Path.of("C:/Users/Mum/Holidays"), "Summer", photopher.ui.testDrive), last.suggestion)
        assertTrue(last.ticked)
        assertEquals(1, r.ready().tickedCount)
    }

    @Test
    fun `a picked row is passed on with the ticked suggestions`() = runTest {
        val r = loaded()
        choose(r, "C:/Users/Mum/Holidays")
        r.state.confirmDialog()
        runCurrent()
        r.state.lookForPhotos()
        runCurrent()
        assertEquals(listOf("Holidays"), r.actions.completeCalls.single().map { it.name })
    }

    @Test
    fun `cancelling the naming dialog adds no row`() = runTest {
        val r = loaded()
        choose(r, "C:/Users/Mum/Holidays")
        r.state.dismissDialog()
        runCurrent()
        assertEquals(3, r.ready().rows.size)
    }

    @Test
    fun `picking a suggested folder ticks its row, with no new row and no dialog`() = runTest {
        val r = loaded()
        choose(r, desktop.path.toString().uppercase())
        assertNull(r.state.dialog.value)
        assertEquals(listOf(false, true, false), r.ready().rows.map { it.ticked })
    }

    @Test
    fun `picking an already ticked row keeps it ticked`() = runTest {
        val r = loaded()
        r.state.toggle(desktop.path)
        choose(r, desktop.path.toString())
        assertEquals(listOf(false, true, false), r.ready().rows.map { it.ticked })
    }

    @Test
    fun `picking a folder picked before ticks its row again`() = runTest {
        val r = loaded()
        choose(r, "C:/Users/Mum/Holidays")
        r.state.confirmDialog()
        runCurrent()
        r.state.toggle(Path.of("C:/Users/Mum/Holidays"))
        choose(r, "C:/Users/Mum/Holidays")
        assertNull(r.state.dialog.value)
        assertEquals(4, r.ready().rows.size)
        assertTrue(r.ready().rows.last().ticked)
    }

    @Test
    fun `picking the top of a drive adds nothing and opens no dialog`() = runTest {
        val r = loaded()
        r.adding.checkAnswer = { photopher.core.tracking.AddCheck.DriveTop }
        choose(r, "E:/")
        assertNull(r.state.dialog.value)
        assertEquals(3, r.ready().rows.size)
    }

    @Test
    fun `with nothing to suggest, a picked folder shows as a ticked row with the main button, and the screen says none were found`() = runTest {
        val r = loaded(emptyList())
        assertFalse(r.ready().foundAny)
        choose(r, "C:/Users/Mum/Holidays")
        r.state.confirmDialog()
        runCurrent()
        assertTrue(r.ready().hasSuggestions)
        assertTrue(r.ready().mainButtonEnabled)
        assertFalse(r.ready().foundAny)
    }

    @Test
    fun `nothing is picked while a save runs`() = runTest {
        val r = loaded()
        val gate = CompletableDeferred<SaveResult<Unit>>()
        r.actions.skipAnswer = { gate.await() }
        r.state.notNow()
        runCurrent()
        choose(r, "C:/Users/Mum/Holidays")
        assertEquals(0, r.picker.opens)
        gate.complete(SaveResult.DiskFull)
    }
}
