package photopher.tools.perfreport

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class JpegRouteSectionTest {
    private val times = DecodeTimes(full12Mp = 50.0, full48Mp = 200.0, scaled12Mp = 20.0, scaled48Mp = 60.0)

    private fun text(
        times: DecodeTimes = this.times, offered: Boolean = true, inUse: Boolean = false, firstScan: Double? = 40.0, target: Double = 144.0,
    ) = JpegRouteSection.lines(times, offered, inUse, firstScan, target)

    @Test
    fun `the 48 MP projection scales the first scan's time by the full decoding times when scaling is not in use`() {
        assertEquals(160.0, JpegRouteSection.projectedMsAt48Mp(40.0, times, scaledInUse = false))
        assertTrue("First scan if every photo were 48 MP: 160 ms per file | target 144 ms | misses target" in text())
    }

    @Test
    fun `the 48 MP projection uses the scaled times when scaling is in use`() {
        assertEquals(120.0, JpegRouteSection.projectedMsAt48Mp(40.0, times, scaledInUse = true))
        assertTrue("First scan if every photo were 48 MP: 120 ms per file | target 144 ms | within target, little margin" in text(inUse = true))
    }

    @Test
    fun `scaled times are shown only when Skiko offers scaled decoding`() {
        val without = text(times = DecodeTimes(50.0, 200.0, null, null), offered = false)
        assertEquals("Scaled JPEG decoding offered by Skiko: no.", without[0])
        assertEquals("12 MP to a preview: full 50.0 ms", without[1])
        assertEquals("48 MP to a preview: full 200.0 ms", without[2])
        assertEquals("12 MP to a preview: full 50.0 ms, scaled 20.0 ms", text()[1])
        assertEquals("48 MP to a preview: full 200.0 ms, scaled 60.0 ms", text()[2])
    }

    private val ownerSentence = "Whether another JPEG decoding route is wanted is the owner's decision at this gate."

    @Test
    fun `a projection that misses the target adds the owner's decision sentence`() {
        assertTrue(ownerSentence in text())
    }

    @Test
    fun `a projection within target with little margin adds the owner's decision sentence`() {
        assertTrue(ownerSentence in text(inUse = true))
    }

    @Test
    fun `a projection comfortably within target leaves the owner's decision sentence out`() {
        val lines = text(inUse = true, firstScan = 10.0)
        assertTrue("within target" in lines.single { it.startsWith("First scan if") })
        assertFalse(ownerSentence in lines)
    }

    @Test
    fun `scaled decoding in use but measured slower is flagged`() {
        val slower = DecodeTimes(50.0, 200.0, 55.0, 60.0)
        assertTrue("Scaled decoding is in use but measured slower here: the setting should be checked." in text(times = slower, inUse = true))
        assertFalse("Scaled decoding is in use but measured slower here: the setting should be checked." in text(times = slower, inUse = false))
    }

    @Test
    fun `without a first scan the projection and the owner's decision sentence are left out`() {
        val lines = text(firstScan = null)
        assertEquals(4, lines.size)
        assertEquals("Scaled decoding in use: no.", lines.last())
    }
}
