package photopher.ui.select

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import photopher.core.photo.PhotoId
import photopher.ui.folderNode
import photopher.ui.photoSummary
import photopher.ui.snapshotOf

@OptIn(ExperimentalCoroutinesApi::class)
class SelectionStateTest {
    private fun library(version: Long, photos: LongRange) =
        snapshotOf(version, folders = listOf(folderNode(10, "C:\\Pictures")), photos = photos.map { photoSummary(it, 10, "p$it.jpg") })

    private val snapshot = MutableStateFlow(library(1, 1L..5L))

    private fun TestScope.selection() = SelectionState(snapshot, backgroundScope).also { runCurrent() }

    private fun ids(vararg ids: Long) = ids.map(::PhotoId).toSet()

    @Test
    fun `she is not selecting until it starts, and a photo can't be ticked before`() = runTest {
        val selection = selection()
        selection.toggle(PhotoId(1))
        assertFalse(selection.isSelecting)
        assertNull(selection.photos.value)
    }

    @Test
    fun `a photo is ticked, counted once, and unticked by the next press`() = runTest {
        val selection = selection()
        selection.start(emptySet())
        assertEquals(emptySet(), selection.photos.value)
        for (id in listOf(1L, 2L, 3L)) selection.toggle(PhotoId(id))
        assertEquals(ids(1, 2, 3), selection.photos.value)
        selection.toggle(PhotoId(2))
        assertEquals(ids(1, 3), selection.photos.value)
    }

    @Test
    fun `stopping gives what was ticked, and nothing when she was not selecting`() = runTest {
        val selection = selection()
        assertNull(selection.stop())
        selection.start(ids(1, 2))
        assertEquals(ids(1, 2), selection.stop())
        assertFalse(selection.isSelecting)
    }

    @Test
    fun `starting with photos leaves out those that have gone, and replaces what was ticked`() = runTest {
        val selection = selection()
        selection.start(ids(1))
        selection.start(ids(2, 99))
        assertEquals(ids(2), selection.photos.value)
    }

    @Test
    fun `a ticked photo that leaves the library is no longer ticked, and is not ticked again when it returns`() = runTest {
        val selection = selection()
        selection.start(ids(2, 5))
        snapshot.value = library(2, 1L..4L); runCurrent()
        assertEquals(ids(2), selection.photos.value)
        snapshot.value = library(3, 1L..5L); runCurrent()
        assertEquals(ids(2), selection.photos.value)
    }

    @Test
    fun `she is still selecting when every ticked photo has gone`() = runTest {
        val selection = selection()
        selection.start(ids(5))
        snapshot.value = library(2, 1L..4L); runCurrent()
        assertTrue(selection.isSelecting)
        assertEquals(emptySet(), selection.photos.value)
    }

    @Test
    fun `a library change that takes none of them leaves the selection untouched`() = runTest {
        val selection = selection()
        selection.start(ids(1, 2))
        val before = selection.photos.value
        snapshot.value = library(2, 1L..9L); runCurrent()
        assertTrue(before === selection.photos.value)
    }
}
