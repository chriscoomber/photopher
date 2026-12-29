package photopher.services.tracking

import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.assertThrows
import photopher.core.library.TrackedFolder
import photopher.core.place.DriveIdentity
import photopher.core.place.TrackedFolderId
import photopher.core.place.UpperCaseUtf16PathKeys
import photopher.core.ports.SaveResult
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class TrackingRenameTest {
    private val id = TrackedFolderId(1)

    /** A rig with `Holidays` tracked, and nothing allowed yet. */
    private fun kotlinx.coroutines.test.TestScope.rig() = TrackingRig(this).also {
        val path = it.base.resolve("Holidays").toString()
        it.catalog.seedTracked(TrackedFolder(id, DriveIdentity("drive-1"), path, UpperCaseUtf16PathKeys.keyOf(path), "Holidays", false))
    }

    @Test
    fun `the name is stored without its end spaces, and compared without its capitals`() = runTest {
        val rig = rig()
        assertEquals(SaveResult.Ok(true), rig.tracking.rename(id, "  Holiday Snaps "))
        assertEquals(listOf(Triple(id, "Holiday Snaps", "holiday snaps")), rig.catalog.folderRenames)
        assertEquals("Holiday Snaps", rig.catalog.trackedFolders().single().name)
    }

    @Test
    fun `it starts no look, reads no file and leaves the allowed places as they were`() = runTest {
        val rig = rig()
        rig.tracking.rename(id, "Summer")
        assertEquals(emptyList(), rig.jobs.sent)
        assertFalse(rig.allowed.allows(rig.base.resolve("Holidays")))
        assertEquals(emptyList(), rig.tree.reads + rig.tree.lists + rig.tree.attributeCalls)
    }

    @Test
    fun `a full disk is given back and changes nothing`() = runTest {
        val rig = rig()
        rig.catalog.diskFullOnTrackedFolders = true
        assertEquals(SaveResult.DiskFull, rig.tracking.rename(id, "Summer"))
        assertEquals("Holidays", rig.catalog.trackedFolders().single().name)
    }

    @Test
    fun `a folder that is not tracked is not renamed`() = runTest {
        assertEquals(SaveResult.Ok(false), rig().tracking.rename(TrackedFolderId(9), "Summer"))
    }

    @Test
    fun `an empty name is a mistake of the caller`() = runTest {
        val rig = rig()
        assertThrows<IllegalArgumentException> { kotlinx.coroutines.runBlocking { rig.tracking.rename(id, "  ") } }
        assertEquals(emptyList(), rig.catalog.folderRenames)
    }
}
