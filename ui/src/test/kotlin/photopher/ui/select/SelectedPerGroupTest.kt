package photopher.ui.select

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import photopher.core.grouping.GroupKey
import photopher.core.grouping.Grouping
import photopher.core.photo.PhotoId
import photopher.core.place.FolderId
import photopher.ui.folderNode
import photopher.ui.photoSummary
import photopher.ui.snapshotOf
import photopher.ui.trackedFolder
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)
class SelectedPerGroupTest {
    private fun library(version: Long, photos: LongRange) = snapshotOf(
        version, listOf(trackedFolder(1, "C:\\Pictures", "Pictures")), listOf(folderNode(10, "C:\\Pictures")), photos.map { photoSummary(it, 10, "p$it.jpg") },
    )

    private val snapshot = MutableStateFlow(library(1, 1L..5L))
    private val photos = MutableStateFlow<Set<PhotoId>?>(null)
    private val folder = GroupKey.Folder(FolderId(10))

    private fun TestScope.counts() = SelectedPerGroup(photos, snapshot, Grouping(Locale.ENGLISH), StandardTestDispatcher(testScheduler), backgroundScope).counts

    private fun ids(vararg ids: Long) = ids.map(::PhotoId).toSet()

    @Test
    fun `the counts follow every tick, and are empty while not selecting`() = runTest {
        val counts = counts()
        runCurrent()
        assertEquals(emptyMap(), counts.value)
        for ((ticked, count) in listOf(ids(1) to 1, ids(1, 2) to 2, ids(2) to 1)) {
            photos.value = ticked; runCurrent()
            assertEquals(mapOf<GroupKey, Int>(folder to count), counts.value)
        }
        photos.value = null; runCurrent()
        assertEquals(emptyMap(), counts.value)
    }

    @Test
    fun `a selected photo that leaves the library is not counted`() = runTest {
        val counts = counts()
        photos.value = ids(4, 5); runCurrent()
        snapshot.value = library(2, 1L..4L); runCurrent()
        assertEquals(mapOf<GroupKey, Int>(folder to 1), counts.value)
    }
}
