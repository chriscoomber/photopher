package photopher.services.tracking

import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import photopher.core.library.TrackedFolder
import photopher.core.place.DriveIdentity
import photopher.core.place.TrackedFolderId
import photopher.core.place.UpperCaseUtf16PathKeys
import photopher.core.ports.DriveDetails
import photopher.core.ports.KnownFolderKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

class TrackingSuggestionsTest {
    private fun TestScope.rig() = TrackingRig(this)

    private fun TrackingRig.threeKnownFolders() {
        known.folders = listOf(
            existing(KnownFolderKind.PICTURES, "Pictures"),
            existing(KnownFolderKind.DESKTOP, "Desktop"),
            existing(KnownFolderKind.DOWNLOADS, "Downloads"),
        )
    }

    @Test
    fun `suggests Pictures, Desktop and Downloads in that order`() = runTest {
        val rig = rig()
        rig.threeKnownFolders()
        // The first folder is the slowest to check, so finishing order would differ from the right order.
        rig.tree.onAttributes = { if (it.fileName.toString() == "Pictures") delay(500) }
        val suggestions = rig.tracking.suggestions()
        assertEquals(listOf(KnownFolderKind.PICTURES, KnownFolderKind.DESKTOP, KnownFolderKind.DOWNLOADS), suggestions.map { it.kind })
        assertEquals(listOf("Pictures", "Desktop", "Downloads").map { rig.base.resolve(it) }, suggestions.map { it.path })
    }

    @Test
    fun `carries the drive details it checked`() = runTest {
        val rig = rig()
        rig.threeKnownFolders()
        val details = DriveDetails(DriveIdentity("serial-1"), "Family disk")
        rig.drives.answer = { details }
        assertEquals(listOf(details, details, details), rig.tracking.suggestions().map { it.drive })
    }

    @Test
    fun `leaves out a known folder that does not exist`() = runTest {
        val rig = rig()
        rig.threeKnownFolders()
        rig.tree.remove(rig.base.resolve("Desktop"))
        assertEquals(listOf(KnownFolderKind.PICTURES, KnownFolderKind.DOWNLOADS), rig.tracking.suggestions().map { it.kind })
    }

    @Test
    fun `leaves out a known folder that is a file`() = runTest {
        val rig = rig()
        rig.threeKnownFolders()
        rig.tree.file(rig.base.resolve("Desktop"))
        assertEquals(listOf(KnownFolderKind.PICTURES, KnownFolderKind.DOWNLOADS), rig.tracking.suggestions().map { it.kind })
    }

    @Test
    fun `leaves out a known folder that is a link`() = runTest {
        val rig = rig()
        rig.threeKnownFolders()
        rig.tree.link(rig.base.resolve("Downloads"))
        assertEquals(listOf(KnownFolderKind.PICTURES, KnownFolderKind.DESKTOP), rig.tracking.suggestions().map { it.kind })
    }

    @Test
    fun `leaves out a known folder whose drive can't be read`() = runTest {
        val rig = rig()
        rig.threeKnownFolders()
        rig.drives.answer = { path -> if (path == rig.base.resolve("Pictures")) null else TrackingRig.DEFAULT_DRIVE }
        assertEquals(listOf(KnownFolderKind.DESKTOP, KnownFolderKind.DOWNLOADS), rig.tracking.suggestions().map { it.kind })
    }

    @Test
    fun `keeps a folder redirected into OneDrive with its real place`() = runTest {
        val rig = rig()
        val pictures = rig.existing(KnownFolderKind.PICTURES, "OneDrive", "Pictures")
        rig.known.folders = listOf(pictures)
        rig.known.syncRoots = listOf(rig.base.resolve("OneDrive"))
        val suggestions = rig.tracking.suggestions()
        assertEquals(listOf(pictures.path), suggestions.map { it.path })
        assertEquals(listOf("Pictures"), suggestions.map { it.name })
    }

    @Test
    fun `never suggests a known folder that is itself a sync root, whatever its capitals`() = runTest {
        val rig = rig()
        val desktop = rig.existing(KnownFolderKind.DESKTOP, "onedrive")
        rig.known.folders = listOf(rig.existing(KnownFolderKind.PICTURES, "Pictures"), desktop)
        rig.known.syncRoots = listOf(rig.base.resolve("ONEDRIVE"))
        assertEquals(listOf(KnownFolderKind.PICTURES), rig.tracking.suggestions().map { it.kind })
    }

    @Test
    fun `gives two known folders at the same place one suggestion`() = runTest {
        val rig = rig()
        rig.known.folders = listOf(
            rig.existing(KnownFolderKind.PICTURES, "Shared"),
            rig.existing(KnownFolderKind.DESKTOP, "SHARED"),
            rig.existing(KnownFolderKind.DOWNLOADS, "Downloads"),
        )
        val suggestions = rig.tracking.suggestions()
        assertEquals(listOf(KnownFolderKind.PICTURES, KnownFolderKind.DOWNLOADS), suggestions.map { it.kind })
        assertEquals(rig.base.resolve("Shared"), suggestions.first().path)
    }

    @Test
    fun `still suggests a folder stored only online`() = runTest {
        val rig = rig()
        rig.threeKnownFolders()
        rig.tree.onlineOnly(rig.base.resolve("Pictures"))
        assertEquals(3, rig.tracking.suggestions().size)
    }

    @Test
    fun `names each suggestion after its own folder`() = runTest {
        val rig = rig()
        rig.threeKnownFolders()
        assertEquals(listOf("Pictures", "Desktop", "Downloads"), rig.tracking.suggestions().map { it.name })
    }

    @Test
    fun `gives a clashing name a number so every name is different`() = runTest {
        val rig = rig()
        rig.known.folders = listOf(
            rig.existing(KnownFolderKind.PICTURES, "a", "Photos"),
            rig.existing(KnownFolderKind.DESKTOP, "b", "Photos"),
            rig.existing(KnownFolderKind.DOWNLOADS, "c", "PHOTOS"),
        )
        assertEquals(listOf("Photos", "Photos (2)", "PHOTOS (3)"), rig.tracking.suggestions().map { it.name })
    }

    @Test
    fun `keeps a numbered name within forty letters`() = runTest {
        val rig = rig()
        val long = "x".repeat(45)
        rig.known.folders = listOf(
            rig.existing(KnownFolderKind.PICTURES, "a", long),
            rig.existing(KnownFolderKind.DESKTOP, "b", long),
        )
        val names = rig.tracking.suggestions().map { it.name }
        assertEquals(listOf("x".repeat(40), "x".repeat(36) + " (2)"), names)
    }

    @Test
    fun `avoids names already used by tracked folders`() = runTest {
        val rig = rig()
        rig.threeKnownFolders()
        rig.catalog.seedTracked(
            TrackedFolder(
                TrackedFolderId(1), DriveIdentity("test-drive"), rig.base.resolve("elsewhere").toString(),
                UpperCaseUtf16PathKeys.keyOf(rig.base.resolve("elsewhere").toString()), "pictures ", false,
            ),
        )
        assertEquals(listOf("Pictures (2)", "Desktop", "Downloads"), rig.tracking.suggestions().map { it.name })
    }

    @Test
    fun `cuts a long folder name to forty letters`() = runTest {
        val rig = rig()
        rig.known.folders = listOf(rig.existing(KnownFolderKind.PICTURES, "y".repeat(60)))
        assertEquals("y".repeat(40), rig.tracking.suggestions().single().name)
    }

    @Test
    fun `names a folder with no last part after its path`() = runTest {
        val rig = rig()
        val top = rig.base.root
        rig.tree.dir(top)
        rig.known.folders = listOf(photopher.core.ports.KnownFolder(KnownFolderKind.DOWNLOADS, top))
        val expected = top.toString().trimEnd('\\', '/')
        assertEquals(listOf(expected), rig.tracking.suggestions().map { it.name })
    }

    @Test
    fun `checks existence with attributes only and lists or reads nothing`() = runTest {
        val rig = rig()
        rig.threeKnownFolders()
        rig.tracking.suggestions()
        assertEquals(emptyList(), rig.tree.lists.toList())
        assertEquals(emptyList(), rig.tree.reads.toList())
        assertEquals(3, rig.tree.attributeCalls.toSet().size)
    }

    @Test
    fun `drops a known folder whose check takes longer than two seconds and keeps the others`() = runTest {
        val rig = rig()
        rig.threeKnownFolders()
        val slow = rig.base.resolve("Desktop")
        rig.tree.onAttributes = { if (it == slow) awaitCancellation() }
        val suggestions = rig.tracking.suggestions()
        assertEquals(listOf(KnownFolderKind.PICTURES, KnownFolderKind.DOWNLOADS), suggestions.map { it.kind })
        assertEquals(2_000, testScheduler.currentTime)
    }

    @Test
    fun `checks the known folders at the same time, so one slow folder delays the list by at most two seconds`() = runTest {
        val rig = rig()
        rig.threeKnownFolders()
        rig.tree.onAttributes = { delay(1_500) }
        val suggestions = rig.tracking.suggestions()
        assertEquals(3, suggestions.size)
        assertTrue(testScheduler.currentTime in 1_500..2_000, "took ${testScheduler.currentTime} ms")
    }

    @Test
    fun `gives no suggestions when finding the known folders takes longer than two seconds`() = runTest {
        val rig = rig()
        rig.threeKnownFolders()
        rig.known.onSuggested = { awaitCancellation() }
        assertEquals(emptyList(), rig.tracking.suggestions())
        assertEquals(2_000, testScheduler.currentTime)
    }

    @Test
    fun `a check that ignores cancellation still lets the list come back after two seconds`() = runTest {
        val rig = rig()
        rig.threeKnownFolders()
        val stubborn = rig.base.resolve("Desktop")
        rig.tree.onAttributes = { if (it == stubborn) withContext(NonCancellable) { delay(10.seconds) } }
        val suggestions = rig.tracking.suggestions()
        assertEquals(listOf(KnownFolderKind.PICTURES, KnownFolderKind.DOWNLOADS), suggestions.map { it.kind })
        assertEquals(2_000, testScheduler.currentTime)
    }

    @Test
    fun `finding the known folders and checking them each get their own two seconds`() = runTest {
        val rig = rig()
        rig.threeKnownFolders()
        val slow = rig.base.resolve("Desktop")
        rig.known.onSuggested = { delay(1_900) }
        rig.tree.onAttributes = { if (it == slow) awaitCancellation() }
        val suggestions = rig.tracking.suggestions()
        assertEquals(listOf(KnownFolderKind.PICTURES, KnownFolderKind.DOWNLOADS), suggestions.map { it.kind })
        assertEquals(3_900, testScheduler.currentTime)
    }
}
