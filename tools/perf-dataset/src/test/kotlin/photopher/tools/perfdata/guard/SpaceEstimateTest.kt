package photopher.tools.perfdata.guard

import org.junit.jupiter.api.io.TempDir
import photopher.core.photo.PixelSize
import photopher.tools.perfdata.LibraryRequest
import photopher.tools.perfdata.LibraryTestSupport
import photopher.tools.perfdata.PerfLibraries
import photopher.tools.perfdata.PrepareResult
import photopher.tools.perfdata.plan.LibraryPlan
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class SpaceEstimateTest {
    @TempDir
    lateinit var temp: Path

    private val full = PixelSize(4000, 3000)
    private val heic = 1_760_000L

    private fun estimate(count: Int, seed: Long = 1) = LibraryPlan(seed, full).let { plan -> SpaceEstimate.bytesFor((0 until count).map(plan::file), full, heic) }

    @Test
    fun `the estimate grows with the count`() {
        assertTrue(estimate(2000) > estimate(1000))
        assertTrue(estimate(10_000) > 4 * estimate(2000))
    }

    @Test
    fun `ten thousand files need about twenty-four gigabytes`() {
        val gigabytes = estimate(10_000) / 1e9
        assertTrue(gigabytes in 22.0..30.0, "estimated $gigabytes GB")
    }

    @Test
    fun `smaller pictures need less room`() {
        val plan = LibraryPlan(1, PixelSize(64, 48))
        assertTrue(SpaceEstimate.bytesFor((0 until 100).map(plan::file), PixelSize(64, 48), heic) < estimate(100) / 10)
    }

    @Test
    fun `a library is refused when the drive has less free space than the estimate`() {
        val support = LibraryTestSupport(temp)
        val libraries = support.libraries { 1_000 }
        val result = libraries.prepare(support.request())
        val refusal = assertIs<Refusal.NotEnoughSpace>(assertIs<PrepareResult.Refused>(result).refusal)
        assertEquals(1_000, refusal.freeBytes)
        assertTrue(refusal.neededBytes > 1_000)
        assertTrue(!Files.exists(support.target), "nothing is left behind")
    }

    @Test
    fun `a library goes ahead when the drive has enough free space`() {
        val support = LibraryTestSupport(temp)
        val needed = support.libraries().estimatedBytes(support.request())
        assertIs<PrepareResult.Ready>(support.libraries { needed + 1 }.prepare(support.request()))
    }

    @Test
    fun `free space is read from the nearest existing folder above a target that does not exist`() {
        assertTrue(FreeSpace.ON_DISK.of(temp.resolve("not/yet/here")) > 0)
    }
}
