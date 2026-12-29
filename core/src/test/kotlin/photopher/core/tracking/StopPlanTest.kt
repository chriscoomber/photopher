package photopher.core.tracking

import photopher.core.library.TrackedFolder
import photopher.core.place.DriveIdentity
import photopher.core.place.TrackedFolderId
import photopher.core.place.UpperCaseUtf16PathKeys
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class StopPlanTest {
    private fun folder(id: Long, path: String, reached: Boolean = false, drive: String = "C") =
        TrackedFolder(TrackedFolderId(id), DriveIdentity(drive), path, UpperCaseUtf16PathKeys.keyOf(path), "Folder $id", reached)

    private fun plan(stop: Long, vararg tracked: TrackedFolder): StopPlan = assertNotNull(StopPlan.of(TrackedFolderId(stop), tracked.toList()))

    private fun StopPlan.forgets(path: String) = forgets(UpperCaseUtf16PathKeys.keyOf(path))

    private fun ids(folders: List<TrackedFolder>) = folders.map { it.id.value }

    @Test
    fun `there is no plan for a folder that is not tracked`() {
        assertNull(StopPlan.of(TrackedFolderId(9), listOf(folder(1, "C:\\Pictures"))))
    }

    @Test
    fun `a folder on its own is forgotten with everything below it, and nothing beside it`() {
        val plan = plan(1, folder(1, "C:\\Pics"), folder(2, "D:\\Pics\\Old", drive = "D"), folder(3, "C:\\PicsOld"))
        assertTrue(plan.forgets("C:\\Pics"))
        assertTrue(plan.forgets("c:\\pics\\2019\\May"))
        assertFalse(plan.forgets("C:\\PicsOld"))
        assertFalse(plan.forgets("C:\\"))
        assertEquals(emptyList(), plan.staying + plan.keptPlaces)
        assertEquals(emptyMap(), plan.flagChanges)
    }

    @Test
    fun `the top of a drive is forgotten with everything on it`() {
        assertTrue(plan(1, folder(1, "D:\\")).forgets("D:\\Scans"))
    }

    @Test
    fun `nothing is forgotten when the folder around it reaches it`() {
        val plan = plan(2, folder(1, "C:\\Pics"), folder(2, "C:\\Pics\\Holidays", reached = true))
        assertEquals(1L, plan.stillInside?.id?.value)
        assertFalse(plan.forgets("C:\\Pics\\Holidays"))
        assertEquals(emptyMap(), plan.flagChanges)
    }

    @Test
    fun `a folder inside a hidden folder of another is forgotten although its place is inside that one`() {
        val plan = plan(2, folder(1, "C:\\Pics"), folder(2, "C:\\Pics\\Private\\Wedding", reached = false))
        assertNull(plan.stillInside)
        assertTrue(plan.forgets("C:\\Pics\\Private\\Wedding\\Day two"))
        assertFalse(plan.forgets("C:\\Pics\\Private"))
    }

    @Test
    fun `chosen folders inside keep what is theirs, and only one that was reached is said to stay`() {
        val plan = plan(
            1, folder(1, "C:\\Pics"), folder(2, "C:\\Pics\\Years\\Holidays", reached = true), folder(3, "C:\\Pics\\Private\\Wedding", reached = false),
        )
        assertTrue(plan.forgets("C:\\Pics\\Years"))
        assertFalse(plan.forgets("C:\\Pics\\Years\\Holidays"))
        assertFalse(plan.forgets("C:\\Pics\\Private\\Wedding\\Day two"))
        assertEquals(listOf(2L), ids(plan.staying))
        assertEquals(listOf("C:\\Pics\\Years\\Holidays", "C:\\Pics\\Private\\Wedding"), plan.keptPlaces)
        assertEquals(mapOf(TrackedFolderId(2) to false), plan.flagChanges)
    }

    @Test
    fun `with three inside each other, all reached, only the outermost has anything to forget`() {
        val all = arrayOf(folder(1, "C:\\A"), folder(2, "C:\\A\\B", reached = true), folder(3, "C:\\A\\B\\C", reached = true))
        val outer = plan(1, *all)
        assertTrue(outer.forgets("C:\\A\\x"))
        assertFalse(outer.forgets("C:\\A\\B\\C"))
        // The innermost is part of the middle one, which is the one named.
        assertEquals(listOf(2L), ids(outer.staying))
        assertEquals(mapOf(TrackedFolderId(2) to false), outer.flagChanges)

        val middle = plan(2, *all)
        assertEquals(1L, middle.stillInside?.id?.value)
        assertFalse(middle.forgets("C:\\A\\B\\x"))
        assertEquals(emptyMap(), middle.flagChanges, "the outermost reaches the innermost through the middle one")

        assertEquals(2L, plan(3, *all).stillInside?.id?.value)
    }

    @Test
    fun `the innermost is on its own when the outermost never reached the middle one that is stopped`() {
        val plan = plan(2, folder(1, "C:\\A"), folder(2, "C:\\A\\hidden\\B", reached = false), folder(3, "C:\\A\\hidden\\B\\C", reached = true))
        assertNull(plan.stillInside)
        assertTrue(plan.forgets("C:\\A\\hidden\\B\\x"))
        assertFalse(plan.forgets("C:\\A\\hidden\\B\\C\\y"))
        assertEquals(mapOf(TrackedFolderId(3) to false), plan.flagChanges)
        assertEquals(listOf(3L), ids(plan.staying))
    }

    @Test
    fun `the innermost stays on its own when the middle one that is stopped never reached it`() {
        val plan = plan(2, folder(1, "C:\\A"), folder(2, "C:\\A\\B", reached = true), folder(3, "C:\\A\\B\\hidden\\C", reached = false))
        assertEquals(1L, plan.stillInside?.id?.value)
        assertFalse(plan.forgets("C:\\A\\B\\x"))
        assertEquals(emptyMap(), plan.flagChanges)
    }

    @Test
    fun `the nearest folder around is the one that counts, and a flag alone puts a folder inside nothing`() {
        val all = listOf(folder(1, "C:\\A"), folder(2, "C:\\A\\B"), folder(3, "C:\\A\\B\\C", reached = true), folder(4, "D:\\A\\B", reached = true, drive = "D"))
        assertEquals(2L, all.nearestReaching(all[2])?.id?.value)
        assertEquals(1L, all.nearestAround(all[1])?.id?.value)
        assertNull(all.nearestReaching(all[1]))
        assertNull(all.nearestReaching(all[3]))
    }
}
