package photopher.ui.browse

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import photopher.core.photo.PhotoId
import photopher.ui.FakePreviewDecoder
import photopher.ui.FakeThumbnailStore
import photopher.ui.RecordingDispatcher
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class ThumbCacheTest {
    private val one = PhotoId(1)
    private val two = PhotoId(2)
    private val three = PhotoId(3)

    private class Rig(val io: RecordingDispatcher, val store: FakeThumbnailStore, val decoder: FakePreviewDecoder, val cache: ThumbCache)

    private fun TestScope.rig(maxBytes: Long = 64L * 1024 * 1024): Rig {
        val io = RecordingDispatcher(StandardTestDispatcher(testScheduler))
        val store = FakeThumbnailStore(io)
        val decoder = FakePreviewDecoder()
        return Rig(io, store, decoder, ThumbCache(store, decoder, io, maxBytes))
    }

    @Test
    fun `gives a preview from memory without reading the store`() = runTest {
        val r = rig()
        r.store.add(one)
        assertNull(r.cache.cached(one))
        val loaded = assertNotNull(r.cache.preview(one))
        assertSame(loaded, r.cache.cached(one))
        assertSame(loaded, r.cache.preview(one))
        assertEquals(1, r.store.getCalls)
        assertEquals(1, r.decoder.decodeCalls)
    }

    @Test
    fun `reads the store on the IO dispatcher and decodes`() = runTest {
        val r = rig()
        r.store.add(one)
        assertNotNull(r.cache.preview(one))
        assertEquals(listOf(true), r.store.readsRanOnIo)
        assertEquals(1, r.decoder.decodeCalls)
    }

    @Test
    fun `keeps previews within the byte limit, dropping the least recently used`() = runTest {
        val r = rig(maxBytes = FakePreviewDecoder.PREVIEW_BYTES * 2 + 1_000)
        r.store.add(one)
        r.store.add(two)
        r.store.add(three)
        r.cache.preview(one)
        r.cache.preview(two)
        r.cache.preview(one) // one is now the most recently used
        r.cache.preview(three)
        assertNotNull(r.cache.cached(one))
        assertNull(r.cache.cached(two))
        assertNotNull(r.cache.cached(three))
    }

    @Test
    fun `a photo with no preview yet is loaded when stored names it`() = runTest {
        val r = rig()
        val pending = async { r.cache.preview(one) }
        runCurrent()
        assertFalse(pending.isCompleted)
        r.store.add(one)
        r.store.emitStored(setOf(one))
        runCurrent()
        assertTrue(pending.isCompleted)
        assertNotNull(pending.await())
    }

    @Test
    fun `a photo with no preview yet is not read again until stored names it`() = runTest {
        val r = rig()
        val pending = async { r.cache.preview(one) }
        runCurrent()
        assertEquals(1, r.store.getCalls)
        r.store.emitStored(setOf(two))
        runCurrent()
        assertEquals(1, r.store.getCalls)
        assertFalse(pending.isCompleted)
        r.store.add(one)
        r.store.emitStored(setOf(one, two))
        runCurrent()
        assertEquals(2, r.store.getCalls)
        assertNotNull(pending.await())
    }

    @Test
    fun `a preview stored between the read and the wait is not missed`() = runTest {
        val r = rig()
        // The first read finds nothing; before it answers, the preview is stored and announced.
        r.store.duringGet = { id, callNumber ->
            if (callNumber == 1) {
                r.store.add(id)
                r.store.emitStored(setOf(id))
            }
        }
        val pending = async { r.cache.preview(one) }
        runCurrent()
        assertTrue(pending.isCompleted)
        assertNotNull(pending.await())
    }

    @Test
    fun `cancelling a load cancels the read`() = runTest {
        val r = rig()
        r.store.add(one)
        r.store.getGate = CompletableDeferred()
        val pending = async { r.cache.preview(one) }
        runCurrent()
        assertEquals(1, r.store.getCalls)
        pending.cancel()
        runCurrent()
        assertTrue(r.store.getWasCancelled)
        assertEquals(0, r.decoder.decodeCalls)
    }

    @Test
    fun `cancelling a load cancels the wait`() = runTest {
        val r = rig()
        val pending = async { r.cache.preview(one) }
        runCurrent()
        assertEquals(1, r.store.storedSubscribers)
        pending.cancel()
        runCurrent()
        assertEquals(0, r.store.storedSubscribers)
        r.store.add(one)
        r.store.emitStored(setOf(one))
        runCurrent()
        assertEquals(1, r.store.getCalls)
        assertEquals(0, r.decoder.decodeCalls)
    }

    @Test
    fun `a preview that can't be decoded gives nothing and is read again next time`() = runTest {
        val r = rig()
        r.store.add(one)
        r.decoder.answer = { null }
        assertNull(r.cache.preview(one))
        assertNull(r.cache.cached(one))
        assertEquals(1, r.store.getCalls)
        assertEquals(1, r.decoder.decodeCalls)

        assertNull(r.cache.preview(one))
        assertEquals(2, r.store.getCalls, "the second request reads the store again")
        assertEquals(2, r.decoder.decodeCalls, "and decodes again")
    }

    @Test
    fun `a preview that failed to decode comes back once its bytes decode`() = runTest {
        val r = rig()
        r.store.add(one)
        r.decoder.answer = { null }
        assertNull(r.cache.preview(one))

        r.decoder.answer = { androidx.compose.ui.graphics.ImageBitmap(FakePreviewDecoder.PREVIEW_EDGE, FakePreviewDecoder.PREVIEW_EDGE) }
        assertNotNull(r.cache.preview(one))
        assertNotNull(r.cache.cached(one))
    }

    @Test
    fun `one request does not wait for the store to announce a preview that failed to decode`() = runTest {
        val r = rig()
        r.store.add(one)
        r.decoder.answer = { null }
        val pending = async { r.cache.preview(one) }
        runCurrent()
        assertTrue(pending.isCompleted)
        assertNull(pending.await())
        assertEquals(0, r.store.storedSubscribers)
    }
}
