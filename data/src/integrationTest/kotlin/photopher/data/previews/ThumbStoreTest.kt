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
    fun `stores and reads back a preview`() = runBlocking {
        val store = open()
        val original = preview(byteArrayOf(9, 8, 7))
        assertEquals(SaveResult.Ok(Unit), store.put(original))
        assertEquals(original, store.get(PhotoId(1)))
        store.close()
    }

    @Test
    fun `replaces a photo's preview on a second put`() = runBlocking {
        val store = open()
        store.put(preview(byteArrayOf(1)))
        val newer = preview(byteArrayOf(2, 2))
        store.put(newer)
        assertEquals(newer, store.get(PhotoId(1)))
        store.close()
    }

    @Test
    fun `returns DiskFull when the preview store is full`() = runBlocking {
        val store = open(mapOf("max_page_count" to "12"))
        var full = false
        var id = 0L
        while (!full && id < 1000) full = store.put(preview(ByteArray(20_000), ++id)) is SaveResult.DiskFull
        assertTrue(full, "the store never reported being full")
        store.close()
    }
}
