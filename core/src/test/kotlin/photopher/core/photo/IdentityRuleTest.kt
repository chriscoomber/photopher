package photopher.core.photo

import java.time.LocalDateTime
import kotlin.test.Test
import kotlin.test.assertEquals

class IdentityRuleTest {
    private val taken = LocalDateTime.of(2021, 6, 5, 14, 30, 12)
    private val canon = IdentityDetails(taken, "Canon", "EOS 450D")

    @Test
    fun `the same date taken, make and model is the same photo`() {
        assertEquals(SameOrDifferent.SAME, IdentityRule.judge(canon, canon.copy()))
    }

    @Test
    fun `another date taken is a different photo`() {
        assertEquals(SameOrDifferent.DIFFERENT, IdentityRule.judge(canon, canon.copy(takenAt = taken.plusSeconds(1))))
    }

    @Test
    fun `another camera make is a different photo`() {
        assertEquals(SameOrDifferent.DIFFERENT, IdentityRule.judge(canon, canon.copy(cameraMake = "Nikon")))
    }

    @Test
    fun `another camera model is a different photo`() {
        assertEquals(SameOrDifferent.DIFFERENT, IdentityRule.judge(canon, canon.copy(cameraModel = "EOS 5D")))
    }

    @Test
    fun `a make and model not recorded before and still not recorded count as a match`() {
        val unrecorded = IdentityDetails(taken, null, null)
        assertEquals(SameOrDifferent.SAME, IdentityRule.judge(unrecorded, unrecorded.copy()))
    }

    @Test
    fun `a make recorded on one side only is a different photo`() {
        assertEquals(SameOrDifferent.DIFFERENT, IdentityRule.judge(canon.copy(cameraMake = null), canon))
        assertEquals(SameOrDifferent.DIFFERENT, IdentityRule.judge(canon, canon.copy(cameraModel = null)))
    }

    @Test
    fun `no date taken before, now or both is a different photo`() {
        val undated = canon.copy(takenAt = null)
        assertEquals(SameOrDifferent.DIFFERENT, IdentityRule.judge(undated, canon))
        assertEquals(SameOrDifferent.DIFFERENT, IdentityRule.judge(canon, undated))
        assertEquals(SameOrDifferent.DIFFERENT, IdentityRule.judge(undated, undated.copy()))
    }

    @Test
    fun `dates are compared to the second, as the catalog keeps them`() {
        val withNanos = canon.copy(takenAt = taken.withNano(450_000_000))
        assertEquals(SameOrDifferent.SAME, IdentityRule.judge(canon, withNanos))
    }

    @Test
    fun `identity details are taken from a photo's recorded details`() {
        val details = PhotoDetails(taken.withNano(7), Camera("Canon", "EOS 450D"), Orientation.ROTATE_90_CW, PixelSize(4, 3))
        assertEquals(canon, IdentityDetails.of(details))
    }
}
