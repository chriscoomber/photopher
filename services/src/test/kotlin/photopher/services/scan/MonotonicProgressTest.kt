package photopher.services.scan

import photopher.core.ports.LockProgress
import java.util.Collections
import java.util.concurrent.CountDownLatch
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MonotonicProgressTest {
    private val seen: MutableList<Pair<Int, Int>> = Collections.synchronizedList(mutableListOf())
    private val target = LockProgress { done, aboutTotal -> seen += done to aboutTotal }

    @Test
    fun `progress snapshots arriving out of order never lower the total or the done count`() {
        val progress = MonotonicProgress(target)
        progress.update(5, 10)
        progress.update(3, 8)
        assertEquals(5 to 10, seen.last())
    }

    @Test
    fun `done is capped at the total`() {
        val progress = MonotonicProgress(target)
        progress.update(12, 10)
        assertEquals(10 to 10, seen.last())
    }

    @Test
    fun `an unchanged value is not forwarded again`() {
        val progress = MonotonicProgress(target)
        progress.update(2, 6)
        progress.update(2, 6)
        progress.update(1, 4)
        assertEquals(listOf(2 to 6), seen.toList())
    }

    @Test
    fun `a rise in only one of the numbers is forwarded with the other kept`() {
        val progress = MonotonicProgress(target)
        progress.update(5, 10)
        progress.update(4, 20)
        progress.update(9, 15)
        assertEquals(listOf(5 to 10, 5 to 20, 9 to 20), seen.toList())
    }

    @Test
    fun `updates from many threads leave the highest values`() {
        val progress = MonotonicProgress(target)
        val start = CountDownLatch(1)
        val threads = List(8) { index ->
            Thread {
                start.await()
                // Each thread sends increasing values; the threads run side by side.
                for (value in 1..10_000) progress.update(value, value + index)
            }
        }
        threads.forEach { it.start() }
        start.countDown()
        threads.forEach { it.join(30_000) }
        assertTrue(threads.none { it.isAlive }, "every thread finished within 30 seconds")
        val recorded = seen.toList()
        assertTrue(recorded.zipWithNext().all { (before, after) -> after.first >= before.first && after.second >= before.second })
        assertEquals(10_000 to 10_007, recorded.last())
    }
}
