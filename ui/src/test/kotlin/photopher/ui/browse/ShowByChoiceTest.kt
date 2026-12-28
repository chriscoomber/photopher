package photopher.ui.browse

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import photopher.core.grouping.GroupKey
import photopher.core.grouping.Grouping
import photopher.core.grouping.ShowBy
import photopher.core.photo.Camera
import photopher.core.place.FolderId
import photopher.core.ports.SaveResult
import photopher.core.settings.Settings
import photopher.core.work.LockKind
import photopher.core.work.LockState
import photopher.services.settings.Prefs
import photopher.ui.FakeSettingsFile
import photopher.ui.folderNode
import photopher.ui.nav.NavState
import photopher.ui.photoSummary
import photopher.ui.snapshotOf
import photopher.ui.trackedFolder
import java.io.IOException
import java.time.Instant
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)
class ShowByChoiceTest {
    private class Rig(
        val choice: ShowByChoice,
        val nav: NavState,
        val file: FakeSettingsFile,
        val prefs: Prefs,
        val lock: MutableStateFlow<LockState>,
        val problems: List<String>,
    ) {
        val shownKey: GroupKey get() = nav.shown.value!!.level.key
    }

    private suspend fun TestScope.rig(): Rig {
        val snapshot = snapshotOf(
            1, listOf(trackedFolder(1, "C:\\Pictures", "Pictures")), listOf(folderNode(10, "C:\\Pictures")),
            listOf(photoSummary(1, 10, "a.jpg", camera = Camera("Canon", "EOS"))),
        )
        val file = FakeSettingsFile()
        val prefs = Prefs.load(file)
        val nav = NavState(MutableStateFlow(snapshot), Grouping(Locale.ROOT), StandardTestDispatcher(testScheduler), backgroundScope, ShowBy.FOLDER)
        val lock = MutableStateFlow<LockState>(LockState.Idle)
        val problems = mutableListOf<String>()
        val choice = ShowByChoice(prefs, nav, lock, backgroundScope, problems::add)
        runCurrent()
        return Rig(choice, nav, file, prefs, lock, problems)
    }

    @Test
    fun `a choice is saved and then shows the top level of the new grouping`() = runTest {
        val r = rig()
        r.nav.open(GroupKey.Folder(FolderId(10))); runCurrent()
        val gate = CompletableDeferred<Unit>()
        r.file.answer = { gate.await(); SaveResult.Ok(Unit) }
        r.choice.choose(ShowBy.CAMERA); runCurrent()
        assertEquals(GroupKey.Folder(FolderId(10)), r.shownKey, "nothing moves before the choice is saved")
        gate.complete(Unit); runCurrent()
        assertEquals(GroupKey.Top(ShowBy.CAMERA), r.shownKey)
        assertEquals(Settings(ShowBy.CAMERA), r.file.content)
    }

    @Test
    fun `the choice already in force does nothing, inside a group too`() = runTest {
        val r = rig()
        r.nav.open(GroupKey.Folder(FolderId(10))); runCurrent()
        r.choice.choose(ShowBy.FOLDER); runCurrent()
        assertEquals(GroupKey.Folder(FolderId(10)), r.shownKey)
        assertEquals(emptyList(), r.file.saved)
    }

    @Test
    fun `a full disk or a refused save leaves the grouping on screen and the file as they were, and the next choice works`() = runTest {
        val r = rig()
        for (failure in listOf<suspend () -> SaveResult<Unit>>({ SaveResult.DiskFull }, { throw IOException("refused") })) {
            r.file.answer = failure
            r.choice.choose(ShowBy.CAMERA); runCurrent()
            assertEquals(GroupKey.Top(ShowBy.FOLDER), r.shownKey)
            assertEquals(ShowBy.FOLDER, r.prefs.settings.value.showBy)
            assertEquals(Settings(), r.file.content)
        }
        assertEquals(2, r.problems.size, "each failure is reported once")
        r.file.answer = { SaveResult.Ok(Unit) }
        r.choice.choose(ShowBy.CAMERA); runCurrent()
        assertEquals(GroupKey.Top(ShowBy.CAMERA), r.shownKey)
    }

    @Test
    fun `the last of several quick choices wins, even when it is the one that was in force`() = runTest {
        val r = rig()
        val gate = CompletableDeferred<Unit>()
        r.file.answer = { gate.await(); SaveResult.Ok(Unit) }
        r.choice.choose(ShowBy.CAMERA); runCurrent()
        r.choice.choose(ShowBy.FOLDER); runCurrent()
        gate.complete(Unit); runCurrent()
        assertEquals(GroupKey.Top(ShowBy.FOLDER), r.shownKey)
        assertEquals(Settings(ShowBy.FOLDER), r.file.content)
    }

    @Test
    fun `nothing changes during a lock`() = runTest {
        val r = rig()
        r.lock.value = LockState.Locked(LockKind.STARTUP_CHECK, 0, 0, Instant.EPOCH)
        r.choice.choose(ShowBy.CAMERA); runCurrent()
        assertEquals(GroupKey.Top(ShowBy.FOLDER), r.shownKey)
        assertEquals(emptyList(), r.file.saved)
    }
}
