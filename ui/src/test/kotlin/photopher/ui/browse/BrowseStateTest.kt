package photopher.ui.browse

import io.mockk.every
import io.mockk.spyk
import io.mockk.verify
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import photopher.core.grouping.Grouping
import photopher.core.library.LibrarySnapshot
import photopher.core.work.LockKind
import photopher.core.work.LockState
import photopher.ui.RecordingDispatcher
import photopher.ui.folderNode
import photopher.ui.photoSummary
import photopher.ui.snapshotOf
import photopher.ui.trackedFolder
import java.time.Instant
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class BrowseStateTest {
    private val locked = LockState.Locked(LockKind.FIRST_SCAN, 0, 0, Instant.EPOCH)

    private class Rig(
        val snapshot: MutableStateFlow<LibrarySnapshot>,
        val lock: MutableStateFlow<LockState>,
        val grouping: Grouping,
        val cpu: RecordingDispatcher,
        val state: BrowseState,
    )

    private fun TestScope.rig(first: LibrarySnapshot, lockState: LockState = LockState.Idle): Rig {
        val snapshot = MutableStateFlow(first)
        val lock = MutableStateFlow(lockState)
        val cpu = RecordingDispatcher(StandardTestDispatcher(testScheduler))
        val grouping = spyk(Grouping(Grouping.nameOrderFor(Locale.ROOT)))
        val state = BrowseState(snapshot, lock, grouping, cpu, backgroundScope)
        runCurrent()
        return Rig(snapshot, lock, grouping, cpu, state)
    }

    private val pictures = trackedFolder(1, "C:\\Pictures", "Pictures")
    private val picturesNode = folderNode(10, "C:\\Pictures")

    private fun withPhotos(version: Long, count: Int) = snapshotOf(
        version,
        tracked = listOf(pictures),
        folders = listOf(picturesNode),
        photos = (1..count).map { photoSummary(it.toLong(), 10, "p$it.jpg") },
    )

    @Test
    fun `shows the no folders state when nothing is tracked`() = runTest {
        val r = rig(snapshotOf(1))
        assertEquals(BrowseView.NoFolders, r.state.view.value)
    }

    @Test
    fun `shows tiles from the snapshot`() = runTest {
        val r = rig(withPhotos(1, count = 3))
        val view = r.state.view.value as BrowseView.Tiles
        val tile = view.tiles.single()
        assertEquals("Pictures", tile.name)
        assertEquals(3, tile.photoCount)
        assertEquals(false, view.soFar)
    }

    @Test
    fun `marks counts as so far during a lock`() = runTest {
        val r = rig(withPhotos(1, count = 2), lockState = locked)
        assertEquals(true, (r.state.view.value as BrowseView.Tiles).soFar)
        r.lock.value = LockState.Idle
        runCurrent()
        assertEquals(false, (r.state.view.value as BrowseView.Tiles).soFar)
    }

    @Test
    fun `shows loading until the first snapshot is worked out`() = runTest {
        val cpu = RecordingDispatcher(StandardTestDispatcher(testScheduler))
        val state = BrowseState(
            MutableStateFlow(withPhotos(1, count = 2)), MutableStateFlow(LockState.Idle),
            Grouping(Grouping.nameOrderFor(Locale.ROOT)), cpu, backgroundScope,
        )
        assertEquals(BrowseView.Loading, state.view.value, "before the computation has run")
        runCurrent()
        assertTrue(state.view.value is BrowseView.Tiles, "after it")
    }

    @Test
    fun `shows loading while the snapshot is still version zero`() = runTest {
        val r = rig(withPhotos(0, count = 2))
        assertEquals(BrowseView.Loading, r.state.view.value)
    }

    @Test
    fun `shows loading for version zero even during a lock`() = runTest {
        val r = rig(snapshotOf(0), lockState = locked)
        assertEquals(BrowseView.Loading, r.state.view.value)
    }

    @Test
    fun `leaves loading when the first real snapshot arrives`() = runTest {
        val r = rig(snapshotOf(0))
        r.snapshot.value = withPhotos(1, count = 1)
        runCurrent()
        assertEquals(1, (r.state.view.value as BrowseView.Tiles).tiles.single().photoCount)
    }

    @Test
    fun `shows nothing yet during a lock even before the tracked folders arrive`() = runTest {
        val r = rig(snapshotOf(1), lockState = locked)
        assertEquals(BrowseView.StillLooking, r.state.view.value)
        r.lock.value = LockState.Idle
        runCurrent()
        assertEquals(BrowseView.NoFolders, r.state.view.value, "once the lock ends with still no tracked folders")
    }

    @Test
    fun `shows tiles during a lock before anything else`() = runTest {
        val r = rig(withPhotos(1, count = 1), lockState = locked)
        assertTrue(r.state.view.value is BrowseView.Tiles)
    }

    @Test
    fun `shows nothing yet while a lock is on and no tile exists`() = runTest {
        val r = rig(snapshotOf(1, tracked = listOf(pictures), folders = listOf(picturesNode)), lockState = locked)
        assertEquals(BrowseView.StillLooking, r.state.view.value)
    }

    @Test
    fun `shows the nothing found state after the lock when no tile exists`() = runTest {
        val r = rig(snapshotOf(1, tracked = listOf(pictures), folders = listOf(picturesNode)), lockState = locked)
        r.lock.value = LockState.Idle
        runCurrent()
        assertEquals(BrowseView.NothingFound, r.state.view.value)
    }

    @Test
    fun `fills in as a newer snapshot arrives`() = runTest {
        val r = rig(snapshotOf(1, tracked = listOf(pictures), folders = listOf(picturesNode)), lockState = locked)
        r.snapshot.value = withPhotos(2, count = 5)
        runCurrent()
        val view = r.state.view.value as BrowseView.Tiles
        assertEquals(5, view.tiles.single().photoCount)
        assertTrue(view.soFar)
    }

    @Test
    fun `works out the level only when the snapshot's version changes`() = runTest {
        val r = rig(withPhotos(1, count = 2))
        verify(exactly = 1) { r.grouping.folderTopLevel(any()) }

        r.lock.value = locked
        runCurrent()
        r.lock.value = LockState.Idle
        runCurrent()
        verify(exactly = 1) { r.grouping.folderTopLevel(any()) }

        r.snapshot.value = withPhotos(2, count = 3)
        runCurrent()
        verify(exactly = 2) { r.grouping.folderTopLevel(any()) }
    }

    @Test
    fun `works out the level on the CPU dispatcher`() = runTest {
        val onCpu = mutableListOf<Boolean>()
        val snapshot = MutableStateFlow(withPhotos(1, count = 2))
        val cpu = RecordingDispatcher(StandardTestDispatcher(testScheduler))
        val grouping = spyk(Grouping(Grouping.nameOrderFor(Locale.ROOT)))
        every { grouping.folderTopLevel(any()) } answers {
            onCpu += cpu.isRunningOnIt
            callOriginal()
        }
        BrowseState(snapshot, MutableStateFlow(LockState.Idle), grouping, cpu, backgroundScope)
        runCurrent()
        assertEquals(listOf(true), onCpu)
    }
}
