package photopher.app

import kotlinx.coroutines.runBlocking
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Paint
import org.jetbrains.skia.Rect
import org.jetbrains.skia.Surface
import org.junit.jupiter.api.condition.EnabledOnOs
import org.junit.jupiter.api.condition.OS
import org.junit.jupiter.api.io.TempDir
import kotlinx.coroutines.flow.MutableStateFlow
import photopher.core.grouping.GroupKey
import photopher.core.grouping.GroupLevel
import photopher.core.grouping.Grouping
import photopher.core.grouping.ShowBy
import photopher.core.library.LibrarySnapshot
import photopher.core.photo.PhotoId
import photopher.core.ports.TargetSize
import photopher.services.photo.ImageResult
import photopher.services.photo.PictureReader
import photopher.services.review.LeftOutFolder
import photopher.services.review.Review
import java.nio.file.Files
import java.nio.file.Path
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Leaving out images that aren't photos, with the wired scan over real files: what shows, what is listed, and what is opened. */
@EnabledOnOs(OS.WINDOWS)
class LeftOutImagesWiredTest {
    @TempDir
    lateinit var temp: Path

    private val pictures get() = temp.resolve("Pictures")
    private val grouping = Grouping(Locale.US)
    private val target = TargetSize.FitWithin(1920, 1080)

    private fun fixture(name: String, into: Path, asName: String = name.substringAfterLast('/')): Path {
        Files.createDirectories(into)
        val bytes = checkNotNull(javaClass.getResourceAsStream("/fixtures/$name")) { "fixture $name is missing" }.use { it.readAllBytes() }
        return into.resolve(asName).also { Files.write(it, bytes) }
    }

    /**
     * Pictures holds a photo, a sticker and Chain › Holidays (Chain itself holds only a screenshot), and Icons, which
     * holds nothing but icons.
     */
    private fun mixedFolder() {
        writePicture(pictures.resolve("photo.jpg"))
        fixture("filter/clear/STK-20240102-WA0003.webp", pictures)
        fixture("filter/clear/Screenshot (12).png", pictures.resolve("Chain"))
        writePicture(pictures.resolve("Chain").resolve("Holidays").resolve("beach.jpg"))
        fixture("filter/clear/favicon.png", pictures.resolve("Icons"))
        fixture("filter/clear/button.webp", pictures.resolve("Icons").resolve("Buttons"))
    }

    private fun ScanRig.snapshot(): LibrarySnapshot = runBlocking {
        val held = catalog.loadLibrary()
        LibrarySnapshot(1, held.photos.associateBy { it.id }, held.folders.associateBy { it.id }, held.trackedFolders, held.leftOut.size)
    }

    private fun ScanRig.review(): Review = Review(
        catalog, MutableStateFlow(snapshot()), grouping, Locale.US,
        PictureReader(catalog, files, assembly.metadata, assembly.decoder), dispatchers.cpu,
    )

    private fun ScanRig.leftOut(): List<LeftOutFolder> = runBlocking { review().leftOut() }

    private fun ScanRig.leftOutId(fileName: String): PhotoId = leftOut().flatMap { it.images }.single { it.fileName == fileName }.id

    /** Every level of [library] shown by [showBy], from the top down. */
    private fun levels(library: LibrarySnapshot, showBy: ShowBy): List<GroupLevel> {
        fun from(level: GroupLevel): List<GroupLevel> =
            listOf(level) + level.tiles.flatMap { from(assertNotNull(grouping.level(library, it.key))) }
        return from(assertNotNull(grouping.level(library, GroupKey.Top(showBy))))
    }

    @Test
    fun `left-out images are in no group, count or collage of any Show by, and have no stored preview`() {
        mixedFolder()
        ScanRig(temp.resolve("appdata"), listOf(pictures)).use { rig ->
            val found = rig.firstScan(rig.track(pictures))
            assertEquals(2, found.result.newPhotos)
            val library = rig.snapshot()
            val leftOut = rig.leftOut().flatMap { it.images }.map { it.id }.toSet()
            assertEquals(4, leftOut.size)
            assertEquals(4, library.leftOutCount)
            for (showBy in ShowBy.entries) {
                val levels = levels(library, showBy)
                val shown = levels.flatMap { level -> level.photos + level.tiles.flatMap { it.collage } }.toSet()
                assertEquals(emptySet(), shown intersect leftOut, "$showBy")
                val top = levels.first()
                assertEquals(2, top.tiles.sumOf { it.photoCount } + top.photos.size, "$showBy: photos counted")
            }
            for (id in leftOut) assertNull(runBlocking { rig.previews.get(id) }, "$id has a preview")
            for (id in library.photos.keys) assertNotNull(runBlocking { rig.previews.get(id) }, "$id has no preview")
        }
    }

    @Test
    fun `a folder with only left-out images has no tile, and a chain holding some is still combined`() {
        mixedFolder()
        ScanRig(temp.resolve("appdata"), listOf(pictures)).use { rig ->
            rig.firstScan(rig.track(pictures))
            val names = levels(rig.snapshot(), ShowBy.FOLDER).flatMap { it.tiles }.map { it.name }
            assertEquals(listOf("Pictures", "Chain › Holidays"), names)
        }
    }

    @Test
    fun `small images that may be see-through are left out only when they are, and a cut-off one is a damaged photo`() {
        fixture("filter/clear/icon-128.png", pictures)
        fixture("filter/doubt/holiday-small.png", pictures)
        val cutOff = fixture("filter/clear/icon-128.png", pictures, "cut off.png")
        Files.write(cutOff, Files.readAllBytes(cutOff).let { it.copyOf(it.size - 30) })
        ScanRig(temp.resolve("appdata"), listOf(pictures)).use { rig ->
            assertEquals(1, rig.firstScan(rig.track(pictures)).result.newPhotos)
            assertEquals(listOf("icon-128.png"), rig.leftOut().flatMap { it.images }.map { it.fileName })
            assertEquals(listOf("HOLIDAY-SMALL.PNG"), rig.snapshot().photos.values.map { it.nameKey.value })
            assertEquals(listOf(SkippedRow(cutOff.toString(), "FILE", "DAMAGED")), rig.skippedItems())
            assertEquals(3, rig.files.read.size, "each file is opened once")
        }
    }

    @Test
    fun `a second check with no changes opens no file, left-out images included`() {
        mixedFolder()
        ScanRig(temp.resolve("appdata"), listOf(pictures)).use { rig ->
            rig.firstScan(rig.track(pictures))
            rig.files.read.clear()
            rig.startupCheck()
            assertEquals(emptyList(), rig.files.read.toList())
            assertEquals(4, rig.snapshot().leftOutCount)
        }
    }

    @Test
    fun `images are listed by folder, once each under overlapping folders, without hidden or online-only ones`() {
        mixedFolder()
        val hidden = pictures.resolve("Hidden")
        val wedding = hidden.resolve("Wedding")
        fixture("filter/clear/favicon.png", hidden)
        Files.setAttribute(hidden, "dos:hidden", true)
        fixture("filter/clear/toolbar-icon.png", wedding.resolve("Reception"))
        writePicture(wedding.resolve("cake.jpg"))
        val online = fixture("filter/clear/icon-128.png", pictures)
        val icons = pictures.resolve("Icons")
        ScanRig(temp.resolve("appdata"), listOf(pictures, wedding, icons)).use { rig ->
            rig.onlineOnly.add(online)
            rig.firstScan(listOf(rig.track(pictures), rig.track(wedding), rig.track(icons, "My icons", reachedByOuter = true)))
            assertEquals(
                listOf(
                    "Pictures" to listOf("STK-20240102-WA0003.webp"),
                    "Pictures › Chain" to listOf("Screenshot (12).png"),
                    "Pictures › Icons" to listOf("favicon.png"),
                    "Pictures › Icons › Buttons" to listOf("button.webp"),
                    "Wedding › Reception" to listOf("toolbar-icon.png"),
                ),
                rig.leftOut().map { folder -> folder.heading to folder.images.map { it.fileName } },
            )
            assertEquals(5, rig.snapshot().leftOutCount)
            assertEquals(emptyList(), rig.files.read.filter { it == online })
        }
    }

    /** A JPEG that is red on its left half and blue on its right, recorded as lying on its side (to be turned clockwise). */
    private fun writeTurnedPicture(path: Path) {
        Files.createDirectories(path.parent)
        val jpeg = Surface.makeRasterN32Premul(320, 240).use { surface ->
            surface.canvas.clear(0xFFE02020.toInt())
            Paint().use { blue -> surface.canvas.drawRect(Rect.makeXYWH(160f, 0f, 160f, 240f), blue.apply { color = 0xFF2020E0.toInt() }) }
            surface.makeImageSnapshot().use { checkNotNull(it.encodeToData(EncodedImageFormat.JPEG, 95)).bytes }
        }
        // The details hold only the orientation (6).
        val tiff = byteArrayOf(0x49, 0x49, 0x2A, 0, 8, 0, 0, 0, 1, 0, 0x12, 0x01, 3, 0, 1, 0, 0, 0, 6, 0, 0, 0, 0, 0, 0, 0)
        Files.write(path, jpegWithExif(jpeg, tiff))
    }

    @Test
    fun `showing an image reads it the right way up at that moment and stores nothing`() {
        writeTurnedPicture(pictures.resolve("Screenshot turned.jpg"))
        ScanRig(temp.resolve("appdata"), listOf(pictures)).use { rig ->
            rig.firstScan(rig.track(pictures))
            rig.files.read.clear()
            val review = rig.review()
            val id = rig.leftOutId("Screenshot turned.jpg")
            assertEquals(emptyList(), rig.files.read.toList(), "listing opened a file")
            val shown = assertIs<ImageResult.Loaded>(runBlocking { review.show(id, target) }).picture
            assertTrue(shown.height > shown.width, "${shown.width} x ${shown.height}")
            fun redAndBlueAt(y: Int): Pair<Int, Int> {
                val at = (y * shown.width + shown.width / 2) * 4
                return (shown.rgba[at].toInt() and 0xFF) to (shown.rgba[at + 2].toInt() and 0xFF)
            }
            assertTrue(redAndBlueAt(shown.height / 4).let { (red, blue) -> red > 150 && blue < 100 }, "the top is not red")
            assertTrue(redAndBlueAt(shown.height * 3 / 4).let { (red, blue) -> red < 100 && blue > 150 }, "the bottom is not blue")
            assertEquals(1, rig.files.read.size)
            assertNull(runBlocking { rig.previews.get(id) })
        }
    }

    @Test
    fun `an image that has since become online-only is never opened, and one spoilt since can't be shown`() {
        fixture("filter/clear/STK-20240102-WA0003.webp", pictures)
        val spoilt = fixture("filter/clear/toolbar-icon.png", pictures)
        ScanRig(temp.resolve("appdata"), listOf(pictures)).use { rig ->
            rig.firstScan(rig.track(pictures))
            val review = rig.review()
            val id = rig.leftOutId("STK-20240102-WA0003.webp")
            assertIs<ImageResult.Loaded>(runBlocking { review.show(id, target) })
            // The guard answers before opening: the file itself is still there and whole, so opening it would show it.
            rig.onlineOnly.add(pictures.resolve("STK-20240102-WA0003.webp"))
            assertEquals(ImageResult.NotThere, runBlocking { review.show(id, target) })
            fixture("problems/random-bytes.jpg", pictures, spoilt.fileName.toString())
            assertEquals(ImageResult.Damaged, runBlocking { review.show(rig.leftOutId("toolbar-icon.png"), target) })
            assertEquals(2, rig.leftOut().single().images.size, "showing alone changes nothing")
        }
    }
}
