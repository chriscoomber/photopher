package photopher.tools.perfreport

import photopher.core.photo.Camera
import photopher.core.photo.ImageFormat
import photopher.core.photo.Orientation
import photopher.core.photo.Verdict
import photopher.tools.perfdata.files.ManifestEntry
import photopher.tools.perfdata.plan.FileKind
import kotlin.test.Test
import kotlin.test.assertEquals

class FilterCheckTest {
    private fun entry(path: String, kind: FileKind) =
        ManifestEntry(path, kind, ImageFormat.JPEG, null, Camera.NOT_RECORDED, Orientation.NORMAL, null, 1, 1)

    private val photo = entry("a.jpg", FileKind.PHOTO)
    private val lostPhoto = entry("b.jpg", FileKind.PHOTO)
    private val icon = entry("icon.png", FileKind.NON_PHOTO)
    private val graphic = entry("graphic.png", FileKind.NON_PHOTO)
    private val damaged = entry("broken.jpg", FileKind.DAMAGED)

    @Test
    fun `says how many photos were left out and how many non-photos were shown, of how many`() {
        val verdicts = mapOf(photo to Verdict.PHOTO, lostPhoto to Verdict.LEFT_OUT, icon to Verdict.LEFT_OUT, graphic to Verdict.PHOTO)
        assertEquals(
            "Photo filter: 1 of 2 photos left out by mistake, 1 of 2 non-photos shown as photos",
            FilterCheck.line(listOf(photo, lostPhoto, icon, graphic, damaged)) { verdicts[it] },
        )
    }

    @Test
    fun `files with no verdict, and damaged ones, count for nothing`() {
        assertEquals(
            "Photo filter: 0 of 0 photos left out by mistake, 0 of 1 non-photos shown as photos",
            FilterCheck.line(listOf(photo, icon, damaged)) { if (it == photo) null else Verdict.LEFT_OUT },
        )
    }
}
