package photopher.tools.perfdata.guard

import photopher.core.photo.PixelSize
import photopher.tools.perfdata.plan.PictureKind
import photopher.tools.perfdata.plan.PlannedFile
import java.nio.file.Files
import java.nio.file.Path

/**
 * How much disk space a set of planned files needs, worked out from the plan before anything is written. Pure.
 *
 * The figures come from the sizes measured on generated libraries: a 12 MP texture JPEG at quality 90 is 2.4 to
 * 2.8 MB (the top is used), the HEIC template is its own length, and the small PNGs are well under 64 KB. The sum
 * is raised by [MARGIN_PERCENT] percent for folders and the manifest.
 */
object SpaceEstimate {
    /** Bytes of a 12 MP texture JPEG, the top of the measured range. */
    const val JPEG_BYTES_AT_12_MP: Long = 2_800_000

    /** Upper bound of an icon, screenshot or graphic PNG. */
    const val PNG_BYTES: Long = 64_000

    /** Added to the sum. */
    const val MARGIN_PERCENT: Int = 10

    private const val PIXELS_12_MP = 12_000_000L
    private const val SMALLEST_JPEG_BYTES = 4_000L

    /** Bytes [files] need, with the margin; [heicBytes] is the HEIC template's length. */
    fun bytesFor(files: List<PlannedFile>, photoSize: PixelSize, heicBytes: Long): Long {
        val jpeg = maxOf(SMALLEST_JPEG_BYTES, JPEG_BYTES_AT_12_MP * photoSize.width * photoSize.height / PIXELS_12_MP)
        val sum = files.sumOf { file ->
            when (file.picture) {
                PictureKind.JPEG_PHOTO -> jpeg
                PictureKind.DAMAGED_JPEG -> jpeg * 60 / 100
                PictureKind.HEIC_PHOTO -> heicBytes
                PictureKind.ICON_PNG, PictureKind.SCREENSHOT_PNG, PictureKind.GRAPHIC_PNG -> PNG_BYTES
            }
        }
        return sum + sum * MARGIN_PERCENT / 100
    }
}

/** Free space on the drive a target will be written to. */
fun interface FreeSpace {
    /** Usable bytes on the drive holding [target], read on its nearest existing ancestor; 0 when it cannot be read. */
    fun of(target: Path): Long

    companion object {
        /** The real disk. */
        val ON_DISK = FreeSpace { target ->
            var existing: Path? = target.toAbsolutePath().normalize()
            while (existing != null && !Files.exists(existing)) existing = existing.parent
            try {
                existing?.let { Files.getFileStore(it).usableSpace } ?: 0L
            } catch (_: java.io.IOException) {
                0L
            }
        }
    }
}
