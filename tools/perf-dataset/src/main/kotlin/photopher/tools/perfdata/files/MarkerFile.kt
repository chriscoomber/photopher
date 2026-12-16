package photopher.tools.perfdata.files

import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.util.Properties

/** One mutation round recorded in the marker. */
data class RoundRecord(val round: Int, val sharePercent: Double)

/** What the target folder says about the library in it. */
data class LibraryMarker(val generatorVersion: Int, val seed: Long, val count: Int, val finished: Boolean, val rounds: List<RoundRecord>)

/** What reading the marker gave. */
sealed interface MarkerRead {
    /** The marker. */
    data class Found(val marker: LibraryMarker) : MarkerRead

    /** There is no marker file. */
    data object Missing : MarkerRead

    /** The file is there but does not parse. */
    data object Unreadable : MarkerRead
}

/** The marker file in the target folder, a properties file. */
object MarkerFile {
    const val NAME = "photopher-perf-library.properties"

    /** Writes the marker into the folder [target]: to a `.tmp` first, then moved over the real one, so it is never half written. */
    fun write(target: Path, marker: LibraryMarker) {
        val properties = Properties()
        properties["generatorVersion"] = marker.generatorVersion.toString()
        properties["seed"] = marker.seed.toString()
        properties["count"] = marker.count.toString()
        properties["finished"] = marker.finished.toString()
        properties["rounds"] = marker.rounds.joinToString(";") { "${it.round}:${it.sharePercent}" }
        val temporary = target.resolve("$NAME.tmp")
        Files.newBufferedWriter(temporary, Charsets.UTF_8).use { properties.store(it, null) }
        Files.move(temporary, target.resolve(NAME), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
    }

    /** Reads the marker in the folder [target]. */
    fun read(target: Path): MarkerRead {
        val file = target.resolve(NAME)
        if (!Files.exists(file)) return MarkerRead.Missing
        return try {
            val properties = Properties()
            Files.newBufferedReader(file, Charsets.UTF_8).use { properties.load(it) }
            fun value(key: String) = requireNotNull(properties.getProperty(key)) { key }
            val rounds = value("rounds").split(';').filter { it.isNotEmpty() }.map {
                RoundRecord(it.substringBefore(':').toInt(), it.substringAfter(':').toDouble())
            }
            MarkerRead.Found(LibraryMarker(value("generatorVersion").toInt(), value("seed").toLong(), value("count").toInt(), value("finished").toStrictBoolean(), rounds))
        } catch (_: Exception) {
            MarkerRead.Unreadable
        }
    }

    private fun String.toStrictBoolean(): Boolean = when (this) {
        "true" -> true
        "false" -> false
        else -> throw IllegalArgumentException(this)
    }
}
