package photopher.services.tracking

import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import photopher.core.library.TrackedFolder
import photopher.core.place.DriveIdentity
import photopher.core.place.TrackedFolderId
import photopher.core.place.UpperCaseUtf16PathKeys
import photopher.core.ports.DriveDetails
import photopher.core.ports.SaveResult
import photopher.core.tracking.AddCheck
import photopher.core.tracking.NameRules
import photopher.core.tracking.NewTrackedFolder
import photopher.core.tracking.PickedFolder
import photopher.core.work.LockJob
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class TrackingPickedFolderTest {
    private fun TestScope.rig() = TrackingRig(this)

    private val drive = TrackingRig.DEFAULT_DRIVE

    private fun TrackingRig.seed(id: Long, path: Path, name: String, reached: Boolean = false, on: DriveIdentity = drive.identity) =
        TrackedFolder(TrackedFolderId(id), on, path.toString(), UpperCaseUtf16PathKeys.keyOf(path.toString()), name, reached)
            .also { catalog.seedTracked(it) }

    private suspend fun TrackingRig.canAdd(path: Path): PickedFolder = assertIs<AddCheck.CanAdd>(tracking.checkAdd(path)).picked

    @Test
    fun `an ordinary folder can be added, with its drive, place, own name and the names in use`() = runTest {
        val rig = rig()
        rig.seed(1, rig.tree.dir(rig.base.resolve("Pictures")), "Pictures")
        val holidays = rig.tree.dir(rig.base.resolve("Holidays"))
        assertEquals(
            PickedFolder(holidays, UpperCaseUtf16PathKeys.keyOf(holidays.toString()), drive, "Holidays", listOf("Pictures")),
            rig.canAdd(holidays),
        )
    }

    @Test
    fun `the filled-in name is the folder's own name cut to forty letters`() = runTest {
        val rig = rig()
        val long = rig.tree.dir(rig.base.resolve("x".repeat(55)))
        assertEquals("x".repeat(40), rig.canAdd(long).filledName)
    }

    @Test
    fun `a folder already tracked on the same drive is already tracked, whatever its capitals`() = runTest {
        val rig = rig()
        val seeded = rig.seed(1, rig.tree.dir(rig.base.resolve("Holidays")), "Holiday snaps")
        val sameInCapitals = rig.tree.dir(rig.base.resolve("HOLIDAYS"))
        assertEquals(AddCheck.AlreadyTracked(seeded), rig.tracking.checkAdd(sameInCapitals))
    }

    @Test
    fun `the same place on another drive can be added`() = runTest {
        val rig = rig()
        val photos = rig.tree.dir(rig.base.resolve("Photos"))
        rig.seed(1, photos, "Holiday snaps", on = DriveIdentity("unplugged"))
        assertEquals(photos, rig.canAdd(photos).path)
    }

    @Test
    fun `the top of a drive is not added, until the whole-drive warning exists`() = runTest {
        val rig = rig()
        val top = rig.tree.dir(rig.base.root)
        rig.drives.driveTops = setOf(top)
        assertEquals(AddCheck.DriveTop, rig.tracking.checkAdd(top))
    }

    @Test
    fun `a place that is not a folder cannot be used`() = runTest {
        val rig = rig()
        val file = rig.tree.file(rig.base.resolve("photo.jpg"))
        assertIs<AddCheck.CantUse>(rig.tracking.checkAdd(file))
        assertIs<AddCheck.CantUse>(rig.tracking.checkAdd(rig.base.resolve("not there")))
    }

    @Test
    fun `a folder whose drive can't be read cannot be used`() = runTest {
        val rig = rig()
        val folder = rig.tree.dir(rig.base.resolve("Holidays"))
        rig.drives.answer = { null }
        assertIs<AddCheck.CantUse>(rig.tracking.checkAdd(folder))
    }

    @Test
    fun `checking a folder opens and lists nothing`() = runTest {
        val rig = rig()
        val folder = rig.tree.dir(rig.base.resolve("Holidays"))
        rig.tree.file(folder.resolve("a.jpg"))
        rig.tracking.checkAdd(folder)
        assertEquals(emptyList(), rig.tree.reads)
        assertEquals(emptyList(), rig.tree.lists)
    }

    @Test
    fun `adding writes the folder with its name, name key, drive and label`() = runTest {
        val rig = rig()
        val folder = rig.tree.dir(rig.base.resolve("Holidays"))
        rig.tracking.add(rig.canAdd(folder), "Summer")
        assertEquals(
            listOf(NewTrackedFolder(drive, folder.toString(), "Summer", NameRules.nameKey("Summer"), false, rig.nowMillis)),
            rig.catalog.trackedWrites.single().folders,
        )
    }

    @Test
    fun `adding drops the name's end spaces`() = runTest {
        val rig = rig()
        val folder = rig.tree.dir(rig.base.resolve("Holidays"))
        rig.tracking.add(rig.canAdd(folder), "  Summer ")
        assertEquals("Summer", rig.catalog.trackedWrites.single().folders.single().name)
    }

    @Test
    fun `a folder inside a tracked folder whose walk reaches it is reached`() = runTest {
        val rig = rig()
        val pictures = rig.tree.dir(rig.base.resolve("Pictures"))
        rig.seed(1, pictures, "Pictures")
        rig.tree.dir(pictures.resolve("2020"))
        val inner = rig.tree.dir(pictures.resolve("2020").resolve("Holidays"))
        rig.tracking.add(rig.canAdd(inner), "Holidays")
        assertTrue(rig.catalog.trackedWrites.single().folders.single().reachedByOuter)
    }

    @Test
    fun `a folder inside a hidden folder of a tracked folder is not reached`() = runTest {
        val rig = rig()
        val pictures = rig.tree.dir(rig.base.resolve("Pictures"))
        rig.seed(1, pictures, "Pictures")
        rig.tree.hidden(rig.tree.dir(pictures.resolve("Private")))
        val wedding = rig.tree.dir(pictures.resolve("Private").resolve("Wedding"))
        rig.tracking.add(rig.canAdd(wedding), "Wedding")
        assertEquals(false, rig.catalog.trackedWrites.single().folders.single().reachedByOuter)
    }

    @Test
    fun `a folder added around tracked folders makes them reached in the same write, but not one inside a hidden folder`() = runTest {
        val rig = rig()
        val outer = rig.tree.dir(rig.base.resolve("Photos"))
        val visible = rig.seed(1, rig.tree.dir(outer.resolve("Holidays")), "Holidays")
        rig.tree.hidden(rig.tree.dir(outer.resolve("Private")))
        val hidden = rig.seed(2, rig.tree.dir(outer.resolve("Private").resolve("Wedding")), "Wedding")
        rig.tracking.add(rig.canAdd(outer), "Photos")
        val write = rig.catalog.trackedWrites.single()
        assertEquals(mapOf(visible.id to true, hidden.id to false), write.reachedByOuterChanges)
    }

    @Test
    fun `a tracked folder whose innermost outer folder lies inside the new one keeps its flag`() = runTest {
        val rig = rig()
        val outer = rig.tree.dir(rig.base.resolve("Photos"))
        val middle = rig.seed(1, rig.tree.dir(outer.resolve("Pictures")), "Pictures")
        rig.tree.hidden(rig.tree.dir(outer.resolve("Pictures").resolve("Private")))
        val inner = rig.seed(2, rig.tree.dir(outer.resolve("Pictures").resolve("Private").resolve("Wedding")), "Wedding")
        rig.tracking.add(rig.canAdd(outer), "Photos")
        val changes = rig.catalog.trackedWrites.single().reachedByOuterChanges
        assertEquals(mapOf(middle.id to true), changes)
        assertEquals(false, inner.id in changes)
    }

    @Test
    fun `a tracked folder on another drive is never made reached`() = runTest {
        val rig = rig()
        val outer = rig.tree.dir(rig.base.resolve("Photos"))
        rig.seed(1, rig.tree.dir(outer.resolve("Holidays")), "Holidays", on = DriveIdentity("other"))
        rig.tracking.add(rig.canAdd(outer), "Photos")
        assertEquals(emptyMap(), rig.catalog.trackedWrites.single().reachedByOuterChanges)
    }

    @Test
    fun `the new folder is allowed before its first look is sent, and the look names it`() = runTest {
        val rig = rig()
        val folder = rig.tree.dir(rig.base.resolve("Holidays"))
        val id = assertIs<SaveResult.Ok<TrackedFolderId>>(rig.tracking.add(rig.canAdd(folder), "Summer")).value
        assertEquals(listOf<LockJob>(LockJob.FolderAdded(id, "Summer")), rig.jobs.sent)
        assertEquals(listOf(true), rig.jobs.allowedWhenSent)
    }

    @Test
    fun `a full disk adds nothing, allows nothing and sends nothing`() = runTest {
        val rig = rig()
        val folder = rig.tree.dir(rig.base.resolve("Holidays"))
        rig.catalog.diskFullOnTrackedFolders = true
        assertEquals(SaveResult.DiskFull, rig.tracking.add(rig.canAdd(folder), "Summer"))
        assertEquals(false, rig.allowed.allows(folder))
        assertEquals(emptyList(), rig.jobs.sent)
    }
}
