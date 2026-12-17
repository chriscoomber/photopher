package photopher.services.tracking

import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import photopher.core.library.TrackedFolder
import photopher.core.place.DriveIdentity
import photopher.core.place.TrackedFolderId
import photopher.core.place.UpperCaseUtf16PathKeys
import photopher.core.ports.DriveDetails
import photopher.core.ports.KnownFolderKind
import photopher.core.ports.SaveResult
import photopher.core.tracking.NameRules
import photopher.core.tracking.NewTrackedFolder
import photopher.core.tracking.Suggestion
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class TrackingAddTest {
    private fun TestScope.rig() = TrackingRig(this)

    private val driveOne = DriveDetails(DriveIdentity("drive-1"), "Main disk")
    private val driveTwo = DriveDetails(DriveIdentity("drive-2"), null)

    private fun TrackingRig.suggestion(path: Path, name: String, drive: DriveDetails = driveOne) =
        Suggestion(KnownFolderKind.PICTURES, path, name, drive)

    private fun TrackingRig.writtenFlags(): Map<String, Boolean> =
        catalog.trackedWrites.single().folders.associate { it.path to it.reachedByOuter }

    @Test
    fun `writes every chosen folder in one call with its drive, label, name and name key`() = runTest {
        val rig = rig()
        val first = rig.suggestion(rig.base.resolve("Pictures"), "My Pictures", driveOne)
        val second = rig.suggestion(rig.base.resolve("Desktop"), "Desktop", driveTwo)
        rig.tracking.addSuggested(listOf(first, second), completingWelcome = true)
        assertEquals(
            listOf(
                NewTrackedFolder(driveOne, first.path.toString(), "My Pictures", NameRules.nameKey("My Pictures"), false, rig.nowMillis),
                NewTrackedFolder(driveTwo, second.path.toString(), "Desktop", NameRules.nameKey("Desktop"), false, rig.nowMillis),
            ),
            rig.catalog.trackedWrites.single().folders,
        )
    }

    @Test
    fun `returns the IDs the catalog gave, in order`() = runTest {
        val rig = rig()
        val chosen = listOf(rig.suggestion(rig.base.resolve("a"), "A"), rig.suggestion(rig.base.resolve("b"), "B"))
        val result = assertIs<SaveResult.Ok<List<TrackedFolderId>>>(rig.tracking.addSuggested(chosen, completingWelcome = false))
        assertEquals(listOf(TrackedFolderId(1), TrackedFolderId(2)), result.value)
    }

    @Test
    fun `passes the Welcome flag through to the write`() = runTest {
        val rig = rig()
        rig.tracking.addSuggested(listOf(rig.suggestion(rig.base.resolve("a"), "A")), completingWelcome = true)
        rig.tracking.addSuggested(listOf(rig.suggestion(rig.base.resolve("b"), "B")), completingWelcome = false)
        assertEquals(listOf(true, false), rig.catalog.trackedWrites.map { it.completingWelcome })
    }

    @Test
    fun `adds the folders to the allowed places after the write and before returning`() = runTest {
        val rig = rig()
        val folder = rig.base.resolve("Pictures")
        var allowedDuringWrite = true
        rig.catalog.onAddTrackedFolders = { allowedDuringWrite = rig.allowed.allows(folder) }
        rig.tracking.addSuggested(listOf(rig.suggestion(folder, "Pictures")), completingWelcome = true)
        assertFalse(allowedDuringWrite, "not allowed before the write is committed")
        assertTrue(rig.allowed.allows(folder.resolve("2020").resolve("a.jpg")), "allowed as soon as the call returns")
    }

    @Test
    fun `a full disk leaves the allowed places unchanged`() = runTest {
        val rig = rig()
        val folder = rig.base.resolve("Pictures")
        rig.catalog.diskFullOnTrackedFolders = true
        val result = rig.tracking.addSuggested(listOf(rig.suggestion(folder, "Pictures")), completingWelcome = true)
        assertEquals(SaveResult.DiskFull, result)
        assertFalse(rig.allowed.allows(folder))
    }

    @Test
    fun `a folder with no tracked folder around it is not reached by an outer walk`() = runTest {
        val rig = rig()
        val folder = rig.tree.dir(rig.base.resolve("Pictures"))
        rig.tracking.addSuggested(listOf(rig.suggestion(folder, "Pictures")), completingWelcome = true)
        assertEquals(mapOf(folder.toString() to false), rig.writtenFlags())
    }

    private val outerName = "outer"

    private fun TrackingRig.nested(): Triple<Path, Path, Path> {
        val outer = tree.dir(base.resolve(outerName))
        val mid = tree.dir(outer.resolve("mid"))
        val inner = tree.dir(mid.resolve("inner"))
        return Triple(outer, mid, inner)
    }

    @Test
    fun `a folder inside another chosen folder with nothing hidden between is reached`() = runTest {
        val rig = rig()
        val (outer, _, inner) = rig.nested()
        rig.tracking.addSuggested(listOf(rig.suggestion(outer, "Outer"), rig.suggestion(inner, "Inner")), completingWelcome = true)
        assertEquals(mapOf(outer.toString() to false, inner.toString() to true), rig.writtenFlags())
    }

    @Test
    fun `a folder inside an already tracked folder with nothing hidden between is reached`() = runTest {
        val rig = rig()
        val (outer, _, inner) = rig.nested()
        rig.catalog.seedTracked(
            TrackedFolder(TrackedFolderId(1), driveOne.identity, outer.toString(), UpperCaseUtf16PathKeys.keyOf(outer.toString()), "Outer", false),
        )
        rig.tracking.addSuggested(listOf(rig.suggestion(inner, "Inner")), completingWelcome = false)
        assertEquals(mapOf(inner.toString() to true), rig.writtenFlags())
    }

    @Test
    fun `a folder under a hidden folder of another is not reached`() = runTest {
        val rig = rig()
        val (outer, mid, inner) = rig.nested()
        rig.tree.hidden(mid)
        rig.tracking.addSuggested(listOf(rig.suggestion(outer, "Outer"), rig.suggestion(inner, "Inner")), completingWelcome = true)
        assertEquals(false, rig.writtenFlags().getValue(inner.toString()))
    }

    @Test
    fun `a folder under a system folder of another is not reached`() = runTest {
        val rig = rig()
        val (outer, mid, inner) = rig.nested()
        rig.tree.system(mid)
        rig.tracking.addSuggested(listOf(rig.suggestion(outer, "Outer"), rig.suggestion(inner, "Inner")), completingWelcome = true)
        assertEquals(false, rig.writtenFlags().getValue(inner.toString()))
    }

    @Test
    fun `a hidden folder inside another is not reached`() = runTest {
        val rig = rig()
        val (outer, _, inner) = rig.nested()
        rig.tree.hidden(inner)
        rig.tracking.addSuggested(listOf(rig.suggestion(outer, "Outer"), rig.suggestion(inner, "Inner")), completingWelcome = true)
        assertEquals(false, rig.writtenFlags().getValue(inner.toString()))
    }

    @Test
    fun `a folder between that can't be read counts as not reached`() = runTest {
        val rig = rig()
        val (outer, mid, inner) = rig.nested()
        rig.tree.remove(mid)
        rig.tracking.addSuggested(listOf(rig.suggestion(outer, "Outer"), rig.suggestion(inner, "Inner")), completingWelcome = true)
        assertEquals(false, rig.writtenFlags().getValue(inner.toString()))
    }

    @Test
    fun `a folder on another drive at a containing place is not reached`() = runTest {
        val rig = rig()
        val (outer, _, inner) = rig.nested()
        rig.tracking.addSuggested(
            listOf(rig.suggestion(outer, "Outer", driveOne), rig.suggestion(inner, "Inner", driveTwo)),
            completingWelcome = true,
        )
        assertEquals(false, rig.writtenFlags().getValue(inner.toString()))
    }

    @Test
    fun `loading the allowed places takes every tracked folder`() = runTest {
        val rig = rig()
        val one = rig.base.resolve("one")
        val two = rig.base.resolve("two")
        rig.catalog.seedTracked(
            TrackedFolder(TrackedFolderId(1), driveOne.identity, one.toString(), UpperCaseUtf16PathKeys.keyOf(one.toString()), "One", false),
            TrackedFolder(TrackedFolderId(2), driveOne.identity, two.toString(), UpperCaseUtf16PathKeys.keyOf(two.toString()), "Two", false),
        )
        rig.tracking.loadAllowedPlaces()
        assertTrue(rig.allowed.allows(one.resolve("a.jpg")))
        assertTrue(rig.allowed.allows(two))
        assertFalse(rig.allowed.allows(rig.base.resolve("three")))
    }

    @Test
    fun `nothing is allowed before the places are loaded`() = runTest {
        val rig = rig()
        val one = rig.base.resolve("one")
        rig.catalog.seedTracked(
            TrackedFolder(TrackedFolderId(1), driveOne.identity, one.toString(), UpperCaseUtf16PathKeys.keyOf(one.toString()), "One", false),
        )
        assertFalse(rig.allowed.allows(one))
    }
}
