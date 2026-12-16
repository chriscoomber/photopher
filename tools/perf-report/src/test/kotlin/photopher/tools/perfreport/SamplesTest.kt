package photopher.tools.perfreport

import photopher.core.photo.Camera
import photopher.core.photo.ImageFormat
import photopher.core.photo.Orientation
import photopher.tools.perfdata.files.ManifestEntry
import photopher.tools.perfdata.plan.FileKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SamplesTest {
    private fun entry(path: String, format: ImageFormat = ImageFormat.JPEG, kind: FileKind = FileKind.PHOTO) =
        ManifestEntry(path, kind, format, null, Camera.NOT_RECORDED, Orientation.NORMAL, null, 1, 0)

    @Test
    fun `a screenful is the first hundred photos of the folder with the most photos`() {
        val big = (0 until 150).map { entry("Camera roll/IMG_%03d.jpg".format(149 - it)) }
        val small = (0 until 60).map { entry("Photos/a/IMG_$it.jpg") }
        val result = Samples.screenful(small + big)
        assertEquals(100, result.size)
        assertTrue(result.all { it.relativePath.startsWith("Camera roll/") })
        assertEquals((0 until 100).map { "Camera roll/IMG_%03d.jpg".format(it) }, result.map { it.relativePath })
    }

    @Test
    fun `a format sample takes the first photos of that format in order`() {
        val manifest = (0 until 20).map { entry("f/$it.${if (it % 2 == 0) "jpg" else "HEIC"}", if (it % 2 == 0) ImageFormat.JPEG else ImageFormat.HEIC) }
        assertEquals(listOf("f/1.HEIC", "f/3.HEIC", "f/5.HEIC"), Samples.ofFormat(manifest, ImageFormat.HEIC, 3).map { it.relativePath })
        assertEquals(10, Samples.ofFormat(manifest, ImageFormat.JPEG).size)
    }

    @Test
    fun `the quality sample keeps the library's share of JPEG and HEIC`() {
        val manifest = (0 until 5000).map { if (it % 10 == 0) entry("h/$it.HEIC", ImageFormat.HEIC) else entry("j/$it.jpg") }
        val sample = Samples.forQualitySweep(manifest)
        assertEquals(1000, sample.size)
        assertEquals(100, sample.count { it.format == ImageFormat.HEIC })
        assertEquals(sample.distinct().size, sample.size)
        val heicIndices = sample.filter { it.format == ImageFormat.HEIC }.map { manifest.indexOf(it) }
        assertTrue(heicIndices.last() - heicIndices.first() > 4000, "evenly spaced across the library")
    }

    @Test
    fun `samples never include non-photos or damaged files`() {
        val manifest = listOf(
            entry("a.png", ImageFormat.PNG, FileKind.NON_PHOTO), entry("b.jpg", kind = FileKind.DAMAGED), entry("c.jpg"),
            entry("d.HEIC", ImageFormat.HEIC), entry("e.png", ImageFormat.PNG, FileKind.NON_PHOTO),
        )
        val all = Samples.screenful(manifest) + Samples.ofFormat(manifest, ImageFormat.JPEG) + Samples.ofFormat(manifest, ImageFormat.HEIC) + Samples.forQualitySweep(manifest)
        assertTrue(all.isNotEmpty() && all.all { it.kind == FileKind.PHOTO })
    }
}
