package photopher.tools.perfdata.plan

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class MutationPlanTest {
    private val plan = LibraryPlan(seed = 3)
    private val count = 2000

    private fun round(round: Int, share: Double, earlier: List<MutationRound> = emptyList()) = MutationPlan.round(plan, count, round, share, earlier)

    private fun all(r: MutationRound) = r.changed + r.replaced + r.deleted + r.restored

    @Test
    fun `the same seed, round and share give the same round`() {
        assertEquals(round(1, 5.0), round(1, 5.0))
        assertNotEquals(round(1, 5.0), round(2, 5.0))
    }

    @Test
    fun `a round's share is split into changed, replaced and deleted files`() {
        val r = round(1, 5.0)
        assertEquals(100, all(r).size)
        assertEquals(25, r.deleted.size)
        assertEquals(25, r.replaced.size)
        assertEquals(50, r.changed.size)
        assertEquals(r.changed.sorted(), r.changed)
    }

    @Test
    fun `the first round restores nothing and changes the rest`() {
        val r = round(1, 5.0)
        assertTrue(r.restored.isEmpty())
        assertEquals(count / 20 - 2 * (count / 20 / 4), r.changed.size)
    }

    @Test
    fun `a later round restores files deleted earlier, oldest first`() {
        val first = round(1, 5.0)
        val second = round(2, 5.0, listOf(first))
        assertEquals(first.deleted.take(25).sorted(), second.restored)
        assertEquals(100, all(second).size)
        val third = round(3, 2.0, listOf(first, second))
        // Everything the first round deleted is back, so the third round restores from the second's deletions.
        assertEquals(second.deleted.take(10), third.restored)
    }

    @Test
    fun `files touched in an earlier round are not chosen again`() {
        val first = round(1, 5.0)
        val second = round(2, 5.0, listOf(first))
        val touched = (first.changed + first.replaced + first.deleted).toSet()
        assertTrue((second.changed + second.replaced + second.deleted).none { it in touched })
    }

    @Test
    fun `only photos are chosen`() {
        assertTrue(all(round(1, 10.0)).all { plan.file(it).kind == FileKind.PHOTO })
    }

    @Test
    fun `a changed file keeps its date and camera and gets new pixels and a new time`() {
        val file = plan.file((0 until count).first { plan.file(it).picture == PictureKind.JPEG_PHOTO && plan.file(it).details.takenAt != null })
        val changed = MutationPlan.mutated(file, 2, replaced = false)
        assertEquals(file.details, changed.details)
        assertNotEquals(file.pictureSeed, changed.pictureSeed)
        assertEquals(file.modifiedAtMillis + 2 * 86_400_000L, changed.modifiedAtMillis)
        assertEquals(file.relativePath, changed.relativePath)
    }

    @Test
    fun `a replaced file gets a different date`() {
        val file = plan.file((0 until count).first { plan.file(it).details.takenAt != null })
        val replaced = MutationPlan.mutated(file, 1, replaced = true)
        assertEquals(file.details.takenAt!!.plusDays(401), replaced.details.takenAt)
        assertEquals(file.details.camera, replaced.details.camera)
    }

    @Test
    fun `an undated replaced file gets a date`() {
        val file = plan.file((0 until 100_000).first { plan.file(it).kind == FileKind.PHOTO && plan.file(it).details.takenAt == null })
        assertEquals(java.time.LocalDateTime.of(2016, 6, 3, 12, 0, 0), MutationPlan.mutated(file, 2, replaced = true).details.takenAt)
    }

    @Test
    fun `a changed HEIC keeps its details and changes its padding`() {
        val file = plan.file((0 until count).first { plan.file(it).picture == PictureKind.HEIC_PHOTO })
        val changed = MutationPlan.mutated(file, 1, replaced = false)
        assertEquals(file.details, changed.details)
        assertTrue(changed.spacePadded && !file.spacePadded)
    }
}
