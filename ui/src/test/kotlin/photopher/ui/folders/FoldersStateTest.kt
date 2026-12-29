package photopher.ui.folders

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import photopher.core.grouping.Grouping
import photopher.core.library.LibrarySnapshot
import photopher.ui.RecordingDispatcher
import photopher.ui.folderNode
import photopher.ui.nav.Section
import photopher.ui.photoSummary
import photopher.ui.snapshotOf
import photopher.ui.trackedFolder
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class FoldersStateTest {
    private fun library(version: Long, photos: Long, vararg names: String) = snapshotOf(
        version, names.mapIndexed { i, name -> trackedFolder(i + 1L, "C:\\$i", name) }, listOf(folderNode(10, "C:\\0")),
        (1L..photos).map { photoSummary(it, 10, "p$it.jpg") },
    )

    private class Rig(val snapshot: MutableStateFlow<LibrarySnapshot>, val section: MutableStateFlow<Section>, val cpu: RecordingDispatcher, val state: FoldersState) {
        fun shown() = state.rows.value?.map { it.folder.name to it.photoCount }
    }

    private fun TestScope.rig(first: LibrarySnapshot, section: Section = Section.Folders): Rig {
        val snapshot = MutableStateFlow(first)
        val sections = MutableStateFlow(section)
        val cpu = RecordingDispatcher(StandardTestDispatcher(testScheduler))
        return Rig(snapshot, sections, cpu, FoldersState(snapshot, sections, Grouping(Locale.ENGLISH), cpu, backgroundScope)).also { runCurrent() }
    }

    @Test
    fun `lists the folders A to Z with their counts and follows the library, working on the CPU context`() = runTest {
        val r = rig(library(1, photos = 1, "Pictures"))
        assertEquals(listOf("Pictures" to 1), r.shown())
        // A folder has just been added and its photos are being found.
        r.snapshot.value = library(2, photos = 3, "Pictures", "Desktop"); runCurrent()
        assertEquals(listOf("Desktop" to 0, "Pictures" to 3), r.shown())
        r.snapshot.value = library(3, photos = 3, "Albums", "Desktop"); runCurrent()
        assertEquals(listOf("Albums" to 3, "Desktop" to 0), r.shown())
        assertTrue(r.cpu.dispatchCount > 0)
    }

    @Test
    fun `works nothing out while she is elsewhere`() = runTest {
        val r = rig(library(1, photos = 1, "Pictures"), Section.MyPhotos)
        r.snapshot.value = library(2, photos = 2, "Pictures"); runCurrent()
        assertNull(r.shown())
        assertEquals(0, r.cpu.dispatchCount)
        r.section.value = Section.Folders; runCurrent()
        assertEquals(listOf("Pictures" to 2), r.shown())
        r.section.value = Section.Settings; runCurrent()
        assertNull(r.shown())
    }

    @Test
    fun `no folders is an empty list, but not before the library has been loaded`() = runTest {
        val r = rig(LibrarySnapshot.EMPTY)
        assertNull(r.shown())
        r.snapshot.value = snapshotOf(1); runCurrent()
        assertEquals(emptyList(), r.shown())
    }
}
