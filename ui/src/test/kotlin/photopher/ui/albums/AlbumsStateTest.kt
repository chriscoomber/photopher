package photopher.ui.albums

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import photopher.core.album.AlbumId
import photopher.core.grouping.Grouping
import photopher.core.library.LibrarySnapshot
import photopher.core.photo.PhotoId
import photopher.ui.RecordingDispatcher
import photopher.ui.album
import photopher.ui.folderNode
import photopher.ui.nav.Section
import photopher.ui.photoSummary
import photopher.ui.snapshotOf
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class AlbumsStateTest {
    private fun library(version: Long, vararg albums: photopher.core.album.Album) =
        snapshotOf(version, folders = listOf(folderNode(10, "C:\\Pictures")), photos = (1L..3L).map { photoSummary(it, 10, "p$it.jpg") }, albums = albums.toList())

    private class Rig(val snapshot: MutableStateFlow<LibrarySnapshot>, val section: MutableStateFlow<Section>, val cpu: RecordingDispatcher, val state: AlbumsState)

    private fun TestScope.rig(first: LibrarySnapshot): Rig {
        val snapshot = MutableStateFlow(first)
        val section = MutableStateFlow<Section>(Section.MyPhotos)
        val cpu = RecordingDispatcher(StandardTestDispatcher(testScheduler))
        return Rig(snapshot, section, cpu, AlbumsState(snapshot, section, Grouping(Locale.ENGLISH), cpu, backgroundScope)).also { runCurrent() }
    }

    @Test
    fun `lists the albums A to Z and follows the library, working on the CPU context`() = runTest {
        val r = rig(library(1, album(1, "Pets", 1), album(2, "Holiday")))
        assertEquals(listOf("Holiday" to 0, "Pets" to 1), r.state.list.value.map { it.name to it.photos.size })
        r.snapshot.value = library(2, album(1, "Pets", 1, 2), album(2, "Holiday"), album(3, "Garden")); runCurrent()
        assertEquals(listOf("Garden" to 0, "Holiday" to 0, "Pets" to 2), r.state.list.value.map { it.name to it.photos.size })
        assertTrue(r.cpu.dispatchCount > 0)
    }

    @Test
    fun `shows the album the user is in, with its photos in order, and none elsewhere`() = runTest {
        val r = rig(library(1, album(1, "Pets", 3, 1)))
        assertNull(r.state.open.value)
        r.section.value = Section.Album(AlbumId(1)); runCurrent()
        assertEquals(AlbumView(AlbumId(1), "Pets", listOf(1L, 3L).map(::PhotoId)), r.state.open.value)
        r.snapshot.value = library(2, album(1, "Pets", 3)); runCurrent()
        assertEquals(listOf(PhotoId(3)), r.state.open.value?.photos)
        r.section.value = Section.LeftOut; runCurrent()
        assertNull(r.state.open.value)
    }

    @Test
    fun `an album just made shows as soon as the library has it`() = runTest {
        val r = rig(library(1))
        r.section.value = Section.Album(AlbumId(5)); runCurrent()
        assertNull(r.state.open.value)
        r.snapshot.value = library(2, album(5, "New")); runCurrent()
        assertEquals("New", r.state.open.value?.name)
    }
}
