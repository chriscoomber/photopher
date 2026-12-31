package photopher.data.previews

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.jupiter.api.io.TempDir
import photopher.core.library.ChangeSet
import photopher.core.library.PhotoSummary
import photopher.core.photo.Fingerprint
import photopher.core.photo.Camera
import photopher.core.photo.PhotoId
import photopher.core.place.FolderId
import photopher.core.place.LocationKey
import photopher.core.place.PathKey
import photopher.core.ports.CatalogIdentity
import photopher.core.ports.StoredPreview
import photopher.data.opened
import photopher.data.realDispatchers
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** The preview store following the catalog's change sets: the previews of photos that leave are deleted. */
class ThumbStoreFollowTest {
    @TempDir
    lateinit var dir: Path

    private fun open() = ThumbStore.open(dir.resolve("previews.db"), CatalogIdentity("cat"), realDispatchers).opened()

    private fun preview(id: Long) = StoredPreview(PhotoId(id), LocationKey("drive|folder/p$id"), Fingerprint(10, 20), ByteArray(3) { 7 })

    private fun summary(id: Long) = PhotoSummary(PhotoId(id), FolderId(1), "p$id.jpg", PathKey("P$id.JPG"), null, Camera.NOT_RECORDED)

    /** Waits until [id]'s preview is gone, or fails after ten seconds. */
    private suspend fun ThumbStore.awaitGone(id: Long) = withTimeout(10_000) { while (get(PhotoId(id)) != null) delay(10) }

    @Test
    fun `deletes the previews of photos made missing, replaced, removed, now left out or said to be no photo, and keeps the rest`() = runBlocking<Unit> {
        val store = open()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val changes = MutableSharedFlow<ChangeSet>(extraBufferCapacity = 8)
        store.putAll((1L..6L).map(::preview))
        store.followCatalog(changes, scope)

        changes.emit(ChangeSet(photosMadeMissing = listOf(PhotoId(1))))
        changes.emit(ChangeSet(photosReplaced = listOf(PhotoId(2)), photosAdded = listOf(summary(9))))
        changes.emit(ChangeSet(photosRemoved = listOf(PhotoId(3))))
        changes.emit(ChangeSet(imagesLeftOut = listOf(PhotoId(4))))
        changes.emit(ChangeSet(imagesNotPhotos = listOf(PhotoId(6))))
        listOf(1L, 2L, 3L, 4L, 6L).forEach { store.awaitGone(it) }

        assertNotNull(store.get(PhotoId(5)))
        scope.cancel()
        store.close()
    }

    @Test
    fun `a change set with no photo leaving deletes nothing and announces nothing`() = runBlocking<Unit> {
        val store = open()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val changes = MutableSharedFlow<ChangeSet>(extraBufferCapacity = 8)
        store.putAll(listOf(preview(1)))
        store.followCatalog(changes, scope)
        changes.emit(ChangeSet(photosChanged = listOf(summary(1)), photosReturned = listOf(summary(2))))
        // Then one that deletes, so the test knows the first has been handled.
        store.putAll(listOf(preview(8)))
        changes.emit(ChangeSet(photosMadeMissing = listOf(PhotoId(8))))
        store.awaitGone(8)
        assertNotNull(store.get(PhotoId(1)))
        scope.cancel()
        store.close()
    }

    @Test
    fun `a change set emitted as soon as following has started is not missed`() = runBlocking<Unit> {
        val store = open()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val changes = MutableSharedFlow<ChangeSet>(extraBufferCapacity = 8)
        store.putAll(listOf(preview(1)))
        store.followCatalog(changes, scope)
        changes.emit(ChangeSet(photosMadeMissing = listOf(PhotoId(1))))
        store.awaitGone(1)
        assertNull(store.get(PhotoId(1)))
        scope.cancel()
        store.close()
    }
}
