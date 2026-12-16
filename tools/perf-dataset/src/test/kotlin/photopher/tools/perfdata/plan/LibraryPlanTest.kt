package photopher.tools.perfdata.plan

import photopher.core.photo.Orientation
import java.time.LocalDateTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class LibraryPlanTest {
    private val plan = LibraryPlan(seed = 1)
    private val files by lazy { (0 until 10_000).map { plan.file(it) } }
    private val photos get() = files.filter { it.kind == FileKind.PHOTO }
    private val jpegs get() = files.filter { it.picture == PictureKind.JPEG_PHOTO }

    private fun share(count: Int) = count * 100.0 / files.size

    @Test
    fun `the same seed and index give the same planned file`() {
        assertEquals(LibraryPlan(7).file(1234), LibraryPlan(7).file(1234))
    }

    @Test
    fun `a file's plan does not depend on how many files the library has`() {
        // The plan is asked for one index at a time; nothing about the count can reach it.
        assertEquals(plan.file(99), LibraryPlan(1).file(99))
        assertEquals((0 until 50).map { plan.file(it) }, (49 downTo 0).map { plan.file(it) }.reversed())
    }

    @Test
    fun `different seeds give different libraries`() {
        assertNotEquals((0 until 50).map { LibraryPlan(1).file(it).relativePath }, (0 until 50).map { LibraryPlan(2).file(it).relativePath })
        assertNotEquals(LibraryPlan(1).file(20).pictureSeed, LibraryPlan(2).file(20).pictureSeed)
    }

    @Test
    fun `every name in a library of 10,000 is unique`() {
        assertEquals(files.size, files.map { it.relativePath.uppercase() }.toSet().size)
    }

    @Test
    fun `the mix of 10,000 files is within half a percentage point of the plan's shares`() {
        fun near(expected: Double, actual: Double) = assertTrue(kotlin.math.abs(expected - actual) <= 0.5, "expected $expected, got $actual")
        near(0.1, share(files.count { it.kind == FileKind.DAMAGED }))
        near(4.9, share(files.count { it.kind == FileKind.NON_PHOTO }))
        near(8.0, share(files.count { it.picture == PictureKind.HEIC_PHOTO }))
        near(86.9, share(files.count { it.picture == PictureKind.JPEG_PHOTO }))
    }

    @Test
    fun `about one percent of files are undated photos`() {
        val undated = share(photos.count { it.details.takenAt == null })
        assertTrue(undated in 0.5..1.6, "undated share $undated")
    }

    @Test
    fun `dates taken fall within the twenty years`() {
        val dates = photos.mapNotNull { it.details.takenAt }
        assertTrue(dates.all { it >= LocalDateTime.of(2006, 1, 1, 0, 0) && it <= LocalDateTime.of(2025, 12, 31, 23, 59, 59) })
        assertTrue(dates.any { it.year == 2006 } && dates.any { it.year == 2025 })
    }

    @Test
    fun `all fifteen cameras are used`() {
        assertEquals(15, LibraryPlan.CAMERAS.size)
        assertEquals(LibraryPlan.CAMERAS.toSet(), photos.map { it.details.camera }.toSet())
        assertTrue(LibraryPlan.CAMERAS.all { it.make!!.length <= 30 && it.model!!.length <= 30 })
    }

    @Test
    fun `about sixty percent of JPEG photos record a position`() {
        val withGps = jpegs.count { it.details.gps != null } * 100.0 / jpegs.size
        assertTrue(withGps in 57.0..63.0, "with position $withGps")
    }

    @Test
    fun `all eight orientations occur among JPEG photos`() {
        assertEquals(Orientation.entries.toSet(), jpegs.map { it.details.orientation }.toSet())
    }

    @Test
    fun `HEIC photos sit in the phone folders with an upper-case extension`() {
        val heics = files.filter { it.picture == PictureKind.HEIC_PHOTO }
        assertTrue(heics.isNotEmpty())
        assertTrue(heics.all { Regex("iPhone/DCIM/10[0-4]APPLE/IMG_\\d{6}\\.HEIC").matches(it.relativePath) })
    }

    @Test
    fun `the huge folder holds at least five percent of the files`() {
        assertTrue(share(files.count { it.relativePath.startsWith("Camera roll/") }) >= 5.0)
    }

    @Test
    fun `the phone backup and old disk folders are chains of single folders`() {
        val backup = files.filter { it.relativePath.startsWith("Phone backup/") }
        assertTrue(backup.isNotEmpty() && backup.all { it.relativePath.startsWith("Phone backup/DCIM/Camera/IMG_") })
        val old = files.filter { it.relativePath.startsWith("Old disk/") }
        assertTrue(old.isNotEmpty() && old.all { Regex("Old disk/Backup/Pictures/(\\d{4}|Unsorted)/DSC\\d{6}\\.JPG").matches(it.relativePath) })
    }

    @Test
    fun `some photos sit in hidden folders, and those folders are listed as hidden`() {
        val hidden = files.filter { it.relativePath.contains("/.thumbnails/") }
        assertTrue(hidden.isNotEmpty())
        assertTrue(hidden.all { it.hiddenFolders == listOf(it.relativePath.substringBeforeLast('/')) })
        assertTrue(files.filter { !it.relativePath.contains("/.thumbnails/") }.all { it.hiddenFolders.isEmpty() })
    }

    @Test
    fun `event folders hold photos from the same day`() {
        val events = jpegs.filter { it.relativePath.startsWith("Photos/") && !it.relativePath.contains(".thumbnails") && it.details.takenAt != null }
            .groupBy { it.relativePath.substringBeforeLast('/') }
        assertTrue(events.isNotEmpty())
        for ((folder, inFolder) in events) {
            val folderDay = Regex("(\\d{4}-\\d{2}-\\d{2})").find(folder)!!.value
            assertTrue(inFolder.all { it.details.takenAt!!.toLocalDate().toString() == folderDay }, folder)
        }
    }

    @Test
    fun `modified times are whole seconds and depend only on the file`() {
        assertTrue(files.all { it.modifiedAtMillis % 1000 == 0L })
        assertEquals(plan.file(77).modifiedAtMillis, LibraryPlan(1).file(77).modifiedAtMillis)
    }
}
