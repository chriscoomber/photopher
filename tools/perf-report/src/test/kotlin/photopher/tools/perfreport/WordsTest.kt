package photopher.tools.perfreport

import kotlin.test.Test
import kotlin.test.assertEquals

class WordsTest {
    @Test
    fun `a margin of at least one and a half is within target`() {
        assertEquals("within target", Words.againstTarget(150.0, 100.0))
        assertEquals("within target", Words.againstTarget(300.0, 100.0))
    }

    @Test
    fun `a margin from one to one and a half is within target with little margin`() {
        assertEquals("within target, little margin", Words.againstTarget(149.0, 100.0))
        assertEquals("within target, little margin", Words.againstTarget(100.0, 100.0))
    }

    @Test
    fun `a margin below one misses the target`() {
        assertEquals("misses target", Words.againstTarget(99.0, 100.0))
    }

    @Test
    fun `a measured value of zero is within target`() {
        assertEquals("within target", Words.againstTarget(100.0, 0.0))
        assertEquals("within target", Words.againstTarget(100.0, -1.0))
    }

    @Test
    fun `at or under the top of the estimate is as estimated`() {
        val estimate = Estimate.range(15.0, 45.0)
        assertEquals("as estimated", Words.againstEstimate(estimate, 45.0))
        assertEquals("as estimated", Words.againstEstimate(estimate, 3.0))
    }

    @Test
    fun `above the estimate says how many times slower, to one decimal`() {
        assertEquals("slower than estimated (2.5 times)", Words.againstEstimate(Estimate.range(15.0, 40.0), 100.0))
        assertEquals("slower than estimated (1.1 times)", Words.againstEstimate(Estimate.under(100.0), 110.0))
    }

    @Test
    fun `about an amount means a quarter either side`() {
        assertEquals(Estimate(75.0, 125.0), Estimate.about(100.0))
        assertEquals(Estimate(0.0, 500.0), Estimate.under(500.0))
    }
}
