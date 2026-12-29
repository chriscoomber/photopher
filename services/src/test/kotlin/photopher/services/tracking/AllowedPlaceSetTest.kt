package photopher.services.tracking

import photopher.core.place.UpperCaseUtf16PathKeys
import java.nio.file.Path
import java.nio.file.Paths
import java.util.concurrent.CountDownLatch
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AllowedPlaceSetTest {
    private val base: Path = Paths.get("").toAbsolutePath().resolve("allowed-set-test")
    private val a: Path = base.resolve("a")
    private val b: Path = base.resolve("b")

    @Test
    fun `a new set allows nothing`() {
        assertFalse(AllowedPlaceSet(UpperCaseUtf16PathKeys).allows(a))
    }

    @Test
    fun `adding places allows them`() {
        val set = AllowedPlaceSet(UpperCaseUtf16PathKeys)
        set.add(listOf(a))
        assertTrue(set.allows(a))
        assertTrue(set.allows(a.resolve("sub").resolve("x.jpg")))
        assertFalse(set.allows(b))
    }

    @Test
    fun `adding places keeps the earlier ones`() {
        val set = AllowedPlaceSet(UpperCaseUtf16PathKeys)
        set.add(listOf(a))
        set.add(listOf(b))
        assertTrue(set.allows(a))
        assertTrue(set.allows(b))
    }

    @Test
    fun `a place taken away is no longer allowed, but what is inside another place still is`() {
        val set = AllowedPlaceSet(UpperCaseUtf16PathKeys)
        set.add(listOf(a, a.resolve("sub"), b))
        set.remove(a)
        assertFalse(set.allows(a) || set.allows(a.resolve("other")))
        assertTrue(set.allows(a.resolve("sub")) && set.allows(b))
        set.add(listOf(a))
        set.remove(a.resolve("SUB"))
        assertTrue(set.allows(a.resolve("sub")))
    }

    @Test
    fun `the same place tracked on two drives stays allowed until both are taken away`() {
        val set = AllowedPlaceSet(UpperCaseUtf16PathKeys)
        set.replaceAll(listOf(a, a))
        set.remove(a)
        assertTrue(set.allows(a))
        set.remove(a)
        assertFalse(set.allows(a))
    }

    @Test
    fun `replacing all places drops the old ones`() {
        val set = AllowedPlaceSet(UpperCaseUtf16PathKeys)
        set.add(listOf(a))
        set.replaceAll(listOf(b))
        assertFalse(set.allows(a))
        assertTrue(set.allows(b))
    }

    @Test
    fun `readers on other threads see either the old or the new set, never a mix`() {
        val set = AllowedPlaceSet(UpperCaseUtf16PathKeys)
        set.replaceAll(listOf(a))
        val start = CountDownLatch(1)
        val refusedA = AtomicInteger()
        val writer = Thread {
            start.await()
            repeat(10_000) {
                set.replaceAll(listOf(a))
                set.replaceAll(listOf(a, b))
            }
        }
        val readers = List(4) {
            Thread {
                start.await()
                repeat(100_000) {
                    set.allows(b)
                    // A is in both sets, so a reader must never see it refused.
                    if (!set.allows(a)) refusedA.incrementAndGet()
                }
            }
        }
        (readers + writer).forEach { it.start() }
        start.countDown()
        (readers + writer).forEach { it.join(30_000) }
        assertTrue((readers + writer).none { it.isAlive }, "every thread finished within 30 seconds")
        assertEquals(0, refusedA.get())
    }
}
