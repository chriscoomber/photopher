package photopher.tools.perfreport

import photopher.core.photo.ImageFormat
import photopher.tools.perfdata.files.ManifestEntry
import photopher.tools.perfdata.plan.FileKind

/** Which manifest photos each measurement uses. Only PHOTO entries, never non-photos or damaged files. Pure. */
object Samples {
    private fun photos(manifest: List<ManifestEntry>) = manifest.filter { it.kind == FileKind.PHOTO }

    /** The first [size] PHOTO entries, by name, of the folder that holds the most PHOTO entries. */
    fun screenful(manifest: List<ManifestEntry>, size: Int = 100): List<ManifestEntry> {
        val folders = photos(manifest).groupBy { it.relativePath.substringBeforeLast('/', "") }
        val biggest = folders.entries.sortedWith(compareByDescending<Map.Entry<String, List<ManifestEntry>>> { it.value.size }.thenBy { it.key }).firstOrNull() ?: return emptyList()
        return biggest.value.sortedBy { it.relativePath }.take(size)
    }

    /** The first [size] PHOTO entries of [format], in manifest order. */
    fun ofFormat(manifest: List<ManifestEntry>, format: ImageFormat, size: Int = 500): List<ManifestEntry> =
        photos(manifest).filter { it.format == format }.take(size)

    /** [size] PHOTO entries, JPEG and HEIC in the manifest's proportion, each format's evenly spaced in manifest order. */
    fun forQualitySweep(manifest: List<ManifestEntry>, size: Int = 1000): List<ManifestEntry> {
        val jpeg = photos(manifest).filter { it.format == ImageFormat.JPEG }
        val heic = photos(manifest).filter { it.format == ImageFormat.HEIC }
        val total = jpeg.size + heic.size
        if (total == 0) return emptyList()
        val wanted = minOf(size, total)
        val jpegShare = Math.round(wanted.toDouble() * jpeg.size / total).toInt().coerceAtMost(jpeg.size)
        val heicShare = (wanted - jpegShare).coerceAtMost(heic.size)
        return evenlySpaced(jpeg, jpegShare) + evenlySpaced(heic, heicShare)
    }

    private fun evenlySpaced(entries: List<ManifestEntry>, n: Int): List<ManifestEntry> =
        (0 until n).map { entries[(it.toLong() * entries.size / n).toInt()] }
}
