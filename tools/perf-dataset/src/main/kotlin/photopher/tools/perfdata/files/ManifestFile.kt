package photopher.tools.perfdata.files

import photopher.core.photo.Camera
import photopher.core.photo.ImageFormat
import photopher.core.photo.Orientation
import photopher.tools.perfdata.plan.FileKind
import photopher.tools.perfdata.plan.Gps
import java.nio.file.Files
import java.nio.file.Path
import java.time.LocalDateTime

/** What the generator knows about one file it made: the harness checks the app's results against it. */
data class ManifestEntry(
    val relativePath: String,
    val kind: FileKind,
    val format: ImageFormat,
    val takenAt: LocalDateTime?,
    val camera: Camera,
    val orientation: Orientation,
    val gps: Gps?,
    val sizeBytes: Long,
    val modifiedAtMillis: Long,
)

/** The manifest file in the target folder: UTF-8, a header line, then one tab-separated line per file in index order. */
object ManifestFile {
    const val NAME = "photopher-perf-manifest.tsv"
    private const val HEADER = "relativePath\tkind\tformat\ttakenAt\tmake\tmodel\torientation\tlatitude\tlongitude\tsizeBytes\tmodifiedAtMillis"

    /** Writes [entries] to [target] (the full file path), replacing it. */
    fun write(target: Path, entries: List<ManifestEntry>) {
        val lines = listOf(HEADER) + entries.map { e ->
            listOf(
                e.relativePath, e.kind.name, e.format.name, e.takenAt?.toString().orEmpty(), e.camera.make.orEmpty(), e.camera.model.orEmpty(),
                e.orientation.exifCode.toString(), e.gps?.latitude?.toString().orEmpty(), e.gps?.longitude?.toString().orEmpty(),
                e.sizeBytes.toString(), e.modifiedAtMillis.toString(),
            ).joinToString("\t")
        }
        Files.write(target, lines, Charsets.UTF_8)
    }

    /** The entries, or null when the file is missing or does not parse. */
    fun read(target: Path): List<ManifestEntry>? =
        try {
            Files.readAllLines(target, Charsets.UTF_8).drop(1).filter { it.isNotEmpty() }.map { line ->
                val f = line.split('\t')
                require(f.size == 11)
                val make = f[4].ifEmpty { null }
                val model = f[5].ifEmpty { null }
                ManifestEntry(
                    relativePath = f[0], kind = FileKind.valueOf(f[1]), format = ImageFormat.valueOf(f[2]),
                    takenAt = f[3].ifEmpty { null }?.let(LocalDateTime::parse), camera = Camera(make, model),
                    orientation = Orientation.fromExifCode(f[6].toInt()),
                    gps = if (f[7].isEmpty()) null else Gps(f[7].toDouble(), f[8].toDouble()),
                    sizeBytes = f[9].toLong(), modifiedAtMillis = f[10].toLong(),
                )
            }
        } catch (_: Exception) {
            null
        }
}
