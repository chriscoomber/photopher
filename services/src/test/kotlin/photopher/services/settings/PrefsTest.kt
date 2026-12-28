package photopher.services.settings

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import photopher.core.grouping.ShowBy
import photopher.core.ports.SaveResult
import photopher.core.ports.SettingsFile
import photopher.core.ports.SettingsLoad
import photopher.core.settings.Settings
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

@OptIn(ExperimentalCoroutinesApi::class)
class PrefsTest {
    /** A settings file in memory whose saves can wait, fail or throw. */
    private class FakeFile(var content: SettingsLoad = SettingsLoad.Missing) : SettingsFile {
        val saved = mutableListOf<Settings>()
        var beforeSave: suspend () -> Unit = {}
        var full = false

        override suspend fun load(): SettingsLoad = content

        override suspend fun save(settings: Settings): SaveResult<Unit> {
            beforeSave()
            if (full) return SaveResult.DiskFull
            saved += settings
            return SaveResult.Ok(Unit)
        }
    }

    private val byCamera = Settings(ShowBy.CAMERA)

    @Test
    fun `starts with what the file holds`() = runTest {
        assertEquals(byCamera, Prefs.load(FakeFile(SettingsLoad.Ok(byCamera))).settings.value)
    }

    @Test
    fun `a missing or damaged file gives the defaults and nothing is written`() = runTest {
        for (load in listOf(SettingsLoad.Missing, SettingsLoad.Damaged("cut short"))) {
            val file = FakeFile(load)
            assertEquals(Settings(ShowBy.FOLDER), Prefs.load(file) {}.settings.value)
            assertEquals(emptyList(), file.saved)
        }
    }

    @Test
    fun `a damaged file is reported for whoever looks into it`() = runTest {
        val reported = mutableListOf<String>()
        Prefs.load(FakeFile(SettingsLoad.Damaged("cut short")), reported::add)
        assertEquals(1, reported.size)
    }

    @Test
    fun `a change shows only once it is saved`() = runTest {
        val file = FakeFile()
        val prefs = Prefs.load(file)
        val gate = CompletableDeferred<Unit>()
        file.beforeSave = { gate.await() }
        launch { prefs.update { it.copy(showBy = ShowBy.CAMERA) } }
        runCurrent()
        assertEquals(ShowBy.FOLDER, prefs.settings.value.showBy)
        gate.complete(Unit); runCurrent()
        assertEquals(ShowBy.CAMERA, prefs.settings.value.showBy)
        assertEquals(listOf(byCamera), file.saved)
    }

    @Test
    fun `a full disk changes nothing and says so`() = runTest {
        val prefs = Prefs.load(FakeFile().apply { full = true })
        assertEquals(SaveResult.DiskFull, prefs.update { byCamera })
        assertEquals(Settings(), prefs.settings.value)
    }

    @Test
    fun `a save that throws changes nothing, and the next one works`() = runTest {
        val file = FakeFile()
        val prefs = Prefs.load(file)
        file.beforeSave = { throw IOException("refused") }
        assertFailsWith<IOException> { prefs.update { byCamera } }
        assertEquals(Settings(), prefs.settings.value)
        file.beforeSave = {}
        assertEquals(SaveResult.Ok(Unit), prefs.update { byCamera })
        assertEquals(byCamera, prefs.settings.value)
    }

    @Test
    fun `an update that changes nothing is not written`() = runTest {
        val file = FakeFile(SettingsLoad.Ok(byCamera))
        assertEquals(SaveResult.Ok(Unit), Prefs.load(file).update { it.copy(showBy = ShowBy.CAMERA) })
        assertEquals(emptyList(), file.saved)
    }

    @Test
    fun `updates run one at a time in the order asked, each on top of the one before`() = runTest {
        val file = FakeFile()
        val prefs = Prefs.load(file)
        val gate = CompletableDeferred<Unit>()
        file.beforeSave = { gate.await() }
        val seen = mutableListOf<ShowBy>()
        for (next in listOf(ShowBy.CAMERA, ShowBy.DATE_TAKEN)) launch { prefs.update { seen += it.showBy; it.copy(showBy = next) } }
        runCurrent()
        assertEquals(listOf(ShowBy.FOLDER), seen, "the second update waits for the first")
        gate.complete(Unit); runCurrent()
        assertEquals(listOf(ShowBy.FOLDER, ShowBy.CAMERA), seen)
        assertEquals(ShowBy.DATE_TAKEN, prefs.settings.value.showBy)
    }
}
