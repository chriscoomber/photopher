package photopher.data.previews

import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.io.TempDir
import photopher.core.photo.Fingerprint
import photopher.core.photo.PhotoId
import photopher.core.place.LocationKey
import photopher.core.ports.CatalogIdentity
import photopher.core.ports.SaveResult
import photopher.core.ports.StoredPreview
import photopher.data.opened
import photopher.data.realDispatchers
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ThumbStoreTest {
    @TempDir
    lateinit var dir: Path

    private val identity = CatalogIdentity("cat")

    private fun open(extra: Map<String, String> = emptyMap()) =
        ThumbStore.open(dir.resolve("previews.db"), identity, realDispatchers, extra).opened()

    private fun preview(bytes: ByteArray, id: Long = 1) = StoredPreview(PhotoId(id), LocationKey("drive|folder/a"), Fingerprint(10, 20), bytes)

    @Test
    fun `stores and reads back a preview`() = runBlocking<Unit> {
        val store = open()
        val original = preview(byteArrayOf(9, 8, 7))
        assertEquals(SaveResult.Ok(Unit), store.put(original))
        assertEquals(original, store.get(PhotoId(1)))
        store.close()
    }

    @Test
    fun `replaces a photo's preview on a second put`() = runBlocking<Unit> {
        val store = open()
        store.put(preview(byteArrayOf(1)))
        val newer = preview(byteArrayOf(2, 2))
        store.put(newer)
        assertEquals(newer, store.get(PhotoId(1)))
        store.close()
    }

    @Test
    fun `returns DiskFull when the preview store is full`() = runBlocking<Unit> {
        val store = open(mapOf("max_page_count" to "40"))
        var full = false
        var id = 0L
        while (!full && id < 1000) full = store.put(preview(ByteArray(20_000), ++id)) is SaveResult.DiskFull
        assertTrue(full, "the store never reported being full")
        store.close()
    }

    @Test
    fun `put all writes every preview`() = runBlocking<Unit> {
        val store = open()
        val previews = (1L..5L).map { preview(byteArrayOf(it.toByte()), it) }
        assertEquals(SaveResult.Ok(Unit), store.putAll(previews))
        previews.forEach { assertEquals(it, store.get(it.photoId)) }
        store.close()
    }

    @Test
    fun `removes the previews asked for, stored or not, and keeps the others`() = runBlocking<Unit> {
        val store = open()
        val second = StoredPreview(PhotoId(2), LocationKey("k2"), Fingerprint(1, 2), byteArrayOf(2))
        store.putAll(listOf(second.copy(photoId = PhotoId(1)), second, second.copy(photoId = PhotoId(3))))
        assertEquals(SaveResult.Ok(Unit), store.remove(listOf(PhotoId(1), PhotoId(3), PhotoId(99))))
        assertEquals(listOf(null, second, null), (1L..3L).map { store.get(PhotoId(it)) })
        store.close()
    }

    @Test
    fun `put all on a full disk writes none`() = runBlocking<Unit> {
        val store = open(mapOf("max_page_count" to "40"))
        val previews = (1L..100L).map { preview(ByteArray(20_000), it) }
        assertEquals(SaveResult.DiskFull, store.putAll(previews))
        assertEquals(emptyMap(), store.previewFingerprints(previews.map { it.photoId }))
        store.close()
    }

    @Test
    fun `preview fingerprints give the fingerprint of each stored preview and leave out the others`() = runBlocking<Unit> {
        val store = open()
        store.put(StoredPreview(PhotoId(1), LocationKey("k"), Fingerprint(5, 6), byteArrayOf(1)))
        store.put(StoredPreview(PhotoId(3), LocationKey("k"), Fingerprint(7, 8), byteArrayOf(1)))
        assertEquals(
            mapOf(PhotoId(1) to Fingerprint(5, 6), PhotoId(3) to Fingerprint(7, 8)),
            store.previewFingerprints(listOf(PhotoId(1), PhotoId(2), PhotoId(3))),
        )
        store.close()
    }

    @Test
    fun `preview fingerprints work for thousands of IDs`() = runBlocking<Unit> {
        val store = open()
        store.putAll((1L..3000L).map { preview(byteArrayOf(1), it) })
        val found = store.previewFingerprints((1L..4000L).map { PhotoId(it) })
        assertEquals(3000, found.size)
        store.close()
    }
}
