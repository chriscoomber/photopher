package photopher.tools.perfdata.files

import org.junit.jupiter.api.io.TempDir
import photopher.core.photo.Camera
import photopher.core.photo.ImageFormat
import photopher.core.photo.Orientation
import photopher.tools.perfdata.plan.FileKind
import photopher.tools.perfdata.plan.Gps
import java.nio.file.Path
import java.time.LocalDateTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ManifestFileTest {
    @TempDir
    lateinit var folder: Path

    @Test
    fun `a manifest written is read back the same, missing values included`() {
        val entries = listOf(
            ManifestEntry("Photos/2020/a b/IMG_000001.jpg", FileKind.PHOTO, ImageFormat.JPEG, LocalDateTime.of(2020, 5, 1, 10, 0, 7), Camera("Canon", "EOS"), Orientation.ROTATE_90_CW, Gps(-12.345678, 100.5), 2_500_000, 1_600_000_000_000),
            ManifestEntry("Downloads/icons/icon-3.png", FileKind.NON_PHOTO, ImageFormat.PNG, null, Camera.NOT_RECORDED, Orientation.NORMAL, null, 900, 1_577_836_800_000),
            ManifestEntry("x.jpg", FileKind.PHOTO, ImageFormat.JPEG, null, Camera("Apple", null), Orientation.NORMAL, null, 1, 2),
        )
        val file = folder.resolve(ManifestFile.NAME)
        ManifestFile.write(file, entries)
        assertEquals(entries, ManifestFile.read(file))
        assertNull(ManifestFile.read(folder.resolve("missing.tsv")))
    }
}
