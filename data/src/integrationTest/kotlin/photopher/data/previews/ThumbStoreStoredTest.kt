package photopher.data.previews

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.onSubscription
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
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
import java.sql.DriverManager
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** What the preview store tells listeners about the previews it has just committed. */
class ThumbStoreStoredTest {
    @TempDir
    lateinit var dir: Path

    private val file get() = dir.resolve("previews.db")
    private val identity = CatalogIdentity("cat")

    private fun open(extra: Map<String, String> = emptyMap()) = ThumbStore.open(file, identity, realDispatchers, extra).opened()

    private fun preview(id: Long, size: Int = 3) =
        StoredPreview(PhotoId(id), LocationKey("drive|folder/p$id"), Fingerprint(10, 20), ByteArray(size) { 7 })

    private class Collected(val sets: CopyOnWriteArrayList<Set<PhotoId>>, val job: Job) {
        suspend fun awaitCount(count: Int) = withTimeout(10_000) { while (sets.size < count) delay(10) }
    }

    private suspend fun CoroutineScope.collecting(store: ThumbStore, onEach: suspend (Set<PhotoId>) -> Unit = {}): Collected {
        val sets = CopyOnWriteArrayList<Set<PhotoId>>()
        val subscribed = CompletableDeferred<Unit>()
        val job = launch(Dispatchers.Default) {
            store.stored.onSubscription { subscribed.complete(Unit) }.collect {
                onEach(it)
                sets += it
            }
        }
        subscribed.await()
        return Collected(sets, job)
    }

    @Test
    fun `stored names exactly the photos of each committed transaction`() = runBlocking<Unit> {
        val store = open()
        val collected = collecting(store)

        store.put(preview(1))
        store.putAll(listOf(preview(2), preview(3), preview(4)))
        collected.awaitCount(2)
        delay(200)

        assertEquals(listOf(setOf(PhotoId(1)), setOf(PhotoId(2), PhotoId(3), PhotoId(4))), collected.sets.toList())
        collected.job.cancel()
        store.close()
    }

    @Test
    fun `stored is emitted after the commit`() = runBlocking<Unit> {
        val store = open()
        val readBack = CopyOnWriteArrayList<StoredPreview?>()
        val collected = collecting(store) { ids -> readBack += store.get(ids.first()) }

        store.put(preview(5))
        collected.awaitCount(1)

        assertNotNull(readBack.single())
        assertEquals(preview(5), readBack.single())
        collected.job.cancel()
        store.close()
    }

    @Test
    fun `nothing is emitted for a full disk`() = runBlocking<Unit> {
        val first = open()
        first.close()
        val pages = DriverManager.getConnection("jdbc:sqlite:$file").use { connection ->
            connection.createStatement().executeQuery("PRAGMA page_count").use { it.next(); it.getLong(1) }
        }
        val store = open(mapOf("max_page_count" to (pages + 6).toString()))
        val collected = collecting(store)

        assertEquals(SaveResult.DiskFull, store.putAll((1L..100L).map { preview(it, size = 20_000) }))
        assertEquals(SaveResult.DiskFull, store.put(preview(500, size = 200_000)))
        delay(300)

        assertEquals(emptyList(), collected.sets.toList())
        collected.job.cancel()
        store.close()
    }
}
