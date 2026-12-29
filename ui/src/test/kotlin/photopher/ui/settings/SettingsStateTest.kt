package photopher.ui.settings

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import photopher.core.ports.SaveResult
import photopher.core.ports.SettingsFile
import photopher.core.ports.SettingsLoad
import photopher.core.settings.Settings
import photopher.services.settings.Prefs
import photopher.ui.nav.Section
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsStateTest {
    private class FakeFile(var settings: Settings) : SettingsFile {
        var answer: () -> SaveResult<Unit> = { SaveResult.Ok(Unit) }

        override suspend fun load(): SettingsLoad = SettingsLoad.Ok(settings)
        override suspend fun save(settings: Settings): SaveResult<Unit> = answer().also { if (it is SaveResult.Ok) this.settings = settings }
    }

    private class Rig(val file: FakeFile, val prefs: Prefs, val section: MutableStateFlow<Section>, val problems: List<String>, val state: SettingsState)

    private suspend fun TestScope.rig(explain: Boolean): Rig {
        val file = FakeFile(Settings(explainFullWindow = explain))
        val prefs = Prefs.load(file)
        val section = MutableStateFlow<Section>(Section.Settings)
        val problems = mutableListOf<String>()
        return Rig(file, prefs, section, problems, SettingsState(section, prefs, backgroundScope) { problems += it }).also { runCurrent() }
    }

    @Test
    fun `it says whether the full window explanation is shown`() = runTest {
        assertEquals(ExplanationChoice.SHOWN, rig(explain = true).state.explanation.value)
        assertEquals(ExplanationChoice.NOT_SHOWN, rig(explain = false).state.explanation.value)
    }

    @Test
    fun `it follows a choice made in full window mode`() = runTest {
        val r = rig(explain = true)
        r.prefs.update { it.copy(explainFullWindow = false) }
        runCurrent()
        assertEquals(ExplanationChoice.NOT_SHOWN, r.state.explanation.value)
    }

    @Test
    fun `asking for the explanation again saves that and says so until she leaves Settings`() = runTest {
        val r = rig(explain = false)
        r.state.explainAgain()
        runCurrent()
        assertEquals(ExplanationChoice.JUST_ASKED_FOR, r.state.explanation.value)
        assertTrue(r.file.settings.explainFullWindow)
        r.section.value = Section.MyPhotos
        runCurrent()
        r.section.value = Section.Settings
        runCurrent()
        assertEquals(ExplanationChoice.SHOWN, r.state.explanation.value)
    }

    @Test
    fun `when it can't be saved nothing changes, and it can be tried again`() = runTest {
        for (failure in listOf<() -> SaveResult<Unit>>({ SaveResult.DiskFull }, { throw IOException("refused") })) {
            val r = rig(explain = false)
            r.file.answer = failure
            r.state.explainAgain()
            runCurrent()
            assertEquals(ExplanationChoice.NOT_SHOWN, r.state.explanation.value)
            assertEquals(1, r.problems.size)
            r.file.answer = { SaveResult.Ok(Unit) }
            r.state.explainAgain()
            runCurrent()
            assertEquals(ExplanationChoice.JUST_ASKED_FOR, r.state.explanation.value)
        }
    }
}
