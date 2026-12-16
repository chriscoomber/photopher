package photopher.tools.perfdata

import photopher.core.photo.PixelSize
import photopher.platform.files.RawAttributeReader
import photopher.platform.files.RawAttributesResult
import java.nio.file.Files
import java.nio.file.Path

/** Small libraries in temp folders: tiny pictures, so the tests stay quick. */
class LibraryTestSupport(private val temp: Path) {
    val repo: Path = Files.createDirectories(temp.resolve("repo"))
    val target: Path = temp.resolve("perf target")
    val photoSize = PixelSize(64, 48)
    val noAttributes = RawAttributeReader { RawAttributesResult.Absent }
    val logLines = mutableListOf<String>()

    fun libraries(freeSpace: photopher.tools.perfdata.guard.FreeSpace = photopher.tools.perfdata.guard.FreeSpace { Long.MAX_VALUE }) =
        PerfLibraries(repo, noAttributes, { null }, parallelism = 2, log = { synchronized(logLines) { logLines += it } }, photoSize = photoSize, freeSpace = freeSpace)

    fun request(count: Int = 40, seed: Long = 1) = LibraryRequest(target, count, seed)

    fun ready(count: Int = 40, seed: Long = 1) = libraries().prepare(request(count, seed)) as PrepareResult.Ready

    /** Every file under the library with its size and modified time. */
    fun snapshot(library: GeneratedLibrary): Map<String, Pair<Long, Long>> =
        Files.walk(library.libraryDir).use { stream ->
            stream.filter { Files.isRegularFile(it) }.toList().associate {
                library.libraryDir.relativize(it).toString().replace('\\', '/') to (Files.size(it) to Files.getLastModifiedTime(it).toMillis())
            }
        }

    /** A digest of every file's bytes (small to compare and to print when a test fails). */
    fun bytes(library: GeneratedLibrary): Map<String, String> =
        Files.walk(library.libraryDir).use { stream ->
            stream.filter { Files.isRegularFile(it) }.toList().associate {
                library.libraryDir.relativize(it).toString().replace('\\', '/') to
                    java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(it)))
            }
        }
}
