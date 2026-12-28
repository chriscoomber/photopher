package photopher.ui.browse

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import photopher.core.grouping.GroupKey
import photopher.core.grouping.GroupLevel
import photopher.core.grouping.GroupTile
import photopher.core.grouping.PathPart
import photopher.core.grouping.ShowBy
import photopher.core.photo.PhotoId
import photopher.core.place.FolderId
import photopher.core.work.LockKind
import photopher.core.work.LockState
import photopher.ui.nav.NavState
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class BrowseStateTest {
    private val locked = LockState.Locked(LockKind.FIRST_SCAN, 0, 0, Instant.EPOCH)

    private val picturesTile = GroupTile(GroupKey.Folder(FolderId(10)), "Pictures", 3, listOf(PhotoId(1)), "C:\\Pictures")
    private val topWithTile = GroupLevel(GroupKey.Top(ShowBy.FOLDER), listOf(picturesTile), emptyList())
    private val emptyTop = GroupLevel(GroupKey.Top(ShowBy.FOLDER), emptyList(), emptyList())
    private val inside = GroupLevel(
        GroupKey.Folder(FolderId(10)), emptyList(), listOf(PhotoId(1)), listOf(PathPart("Pictures", GroupKey.Folder(FolderId(10)))), "C:\\Pictures",
    )

    private class Rig(val shown: MutableStateFlow<NavState.Shown?>, val lock: MutableStateFlow<LockState>, val state: BrowseState)

    private fun TestScope.rig(first: NavState.Shown?, lockState: LockState = LockState.Idle): Rig {
        val shown = MutableStateFlow(first)
        val lock = MutableStateFlow(lockState)
        val state = BrowseState(shown, lock, backgroundScope)
        runCurrent()
        return Rig(shown, lock, state)
    }

    @Test
    fun `shows loading until the first level is worked out`() = runTest {
        val r = rig(null)
        assertEquals(BrowseView.Loading, r.state.view.value)
        r.shown.value = NavState.Shown(topWithTile, anyTracked = true)
        runCurrent()
        assertTrue(r.state.view.value is BrowseView.Level)
    }

    @Test
    fun `shows loading before the first level even during a lock`() = runTest {
        val r = rig(null, lockState = locked)
        assertEquals(BrowseView.Loading, r.state.view.value)
    }

    @Test
    fun `shows the no folders state when nothing is tracked`() = runTest {
        val r = rig(NavState.Shown(emptyTop, anyTracked = false))
        assertEquals(BrowseView.NoFolders, r.state.view.value)
    }

    @Test
    fun `shows the level's tiles`() = runTest {
        val r = rig(NavState.Shown(topWithTile, anyTracked = true))
        val view = r.state.view.value as BrowseView.Level
        assertEquals(listOf(picturesTile), view.level.tiles)
        assertEquals(false, view.soFar)
    }

    @Test
    fun `shows a level with only photos`() = runTest {
        val r = rig(NavState.Shown(inside, anyTracked = true))
        assertEquals(inside, (r.state.view.value as BrowseView.Level).level)
    }

    @Test
    fun `marks counts as so far during a lock`() = runTest {
        val r = rig(NavState.Shown(topWithTile, anyTracked = true), lockState = locked)
        assertEquals(true, (r.state.view.value as BrowseView.Level).soFar)
        r.lock.value = LockState.Idle
        runCurrent()
        assertEquals(false, (r.state.view.value as BrowseView.Level).soFar)
    }

    @Test
    fun `shows nothing yet during a lock even before the tracked folders arrive`() = runTest {
        val r = rig(NavState.Shown(emptyTop, anyTracked = false), lockState = locked)
        assertEquals(BrowseView.StillLooking, r.state.view.value)
        r.lock.value = LockState.Idle
        runCurrent()
        assertEquals(BrowseView.NoFolders, r.state.view.value, "once the lock ends with still no tracked folders")
    }

    @Test
    fun `shows nothing yet while a lock is on and no tile exists`() = runTest {
        val r = rig(NavState.Shown(emptyTop, anyTracked = true), lockState = locked)
        assertEquals(BrowseView.StillLooking, r.state.view.value)
    }

    @Test
    fun `shows the nothing found state after the lock when no tile exists`() = runTest {
        val r = rig(NavState.Shown(emptyTop, anyTracked = true), lockState = locked)
        r.lock.value = LockState.Idle
        runCurrent()
        assertEquals(BrowseView.NothingFound(leftOut = 0), r.state.view.value)
    }

    @Test
    fun `the nothing found state says how many images were left out, in every Show by`() = runTest {
        for (showBy in ShowBy.entries) {
            val empty = GroupLevel(GroupKey.Top(showBy), emptyList(), emptyList())
            val r = rig(NavState.Shown(empty, anyTracked = true, leftOut = 4))
            assertEquals(BrowseView.NothingFound(leftOut = 4), r.state.view.value, "$showBy")
        }
    }

    @Test
    fun `fills in as a newer level arrives during a lock`() = runTest {
        val r = rig(NavState.Shown(emptyTop, anyTracked = true), lockState = locked)
        r.shown.value = NavState.Shown(topWithTile, anyTracked = true)
        runCurrent()
        val view = r.state.view.value as BrowseView.Level
        assertEquals(3, view.level.tiles.single().photoCount)
        assertTrue(view.soFar)
    }
}
