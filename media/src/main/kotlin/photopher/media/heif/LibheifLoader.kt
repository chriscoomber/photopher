package photopher.media.heif

import photopher.media.heif.bindings.Libheif
import photopher.media.heif.bindings.heif_error
import java.lang.foreign.Arena
import java.lang.foreign.MemorySegment
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.atomic.AtomicBoolean

/** The file names of the HEIC libraries (Windows names; other platforms add theirs when they are built). */
object HeifNativeFiles {
    const val LIBDE265 = "libde265.dll"
    const val LIBHEIF = "heif.dll"
}

/** The outcome of loading the HEIC libraries. */
sealed interface HeifLoadResult {
    /** The libraries are loaded; [decoder] decodes HEIC bytes. */
    data class Loaded(val decoder: HeicDecoder) : HeifLoadResult

    /** A library file is not in the native folder. */
    data class FileMissing(val file: Path) : HeifLoadResult

    /** A library file is there but could not be loaded or started; [reason] is for the log. */
    data class LoadFailed(val reason: String) : HeifLoadResult
}

/**
 * Loads libde265 then libheif from the app's own native folder with `System.load` and calls
 * `heif_init`. Loading libde265 first means Windows already has libheif's dependency in the process,
 * so no search path has to change.
 *
 * Loading is process-wide (`System.load` and `heif_init` act on the whole process), so the "already
 * loaded" flag is a process-wide static, not per instance: later calls return a decoder without
 * loading again. [loadLibrary] is injected so tests can simulate a load failure.
 */
class LibheifLoader(private val loadLibrary: (String) -> Unit = System::load) {
    /**
     * Loads the HEIC libraries from [nativeDir] (once per process; later calls just return a decoder).
     * Blocking (reads the file system and loads native code); call off the UI thread. A missing or
     * unloadable library is a [HeifLoadResult], never an exception.
     */
    fun load(nativeDir: Path): HeifLoadResult {
        if (loaded.get()) return HeifLoadResult.Loaded(LibheifDecoder())
        for (name in listOf(HeifNativeFiles.LIBDE265, HeifNativeFiles.LIBHEIF)) {
            val file = nativeDir.resolve(name)
            if (!Files.isRegularFile(file)) return HeifLoadResult.FileMissing(file)
            try {
                loadLibrary(file.toAbsolutePath().toString())
            } catch (e: UnsatisfiedLinkError) {
                return HeifLoadResult.LoadFailed(e.message ?: "could not load $name")
            }
        }
        val initFailure = initialise()
        if (initFailure != null) return HeifLoadResult.LoadFailed(initFailure)
        loaded.set(true)
        return HeifLoadResult.Loaded(LibheifDecoder())
    }

    /** Calls `heif_init`; returns a reason when it fails. */
    private fun initialise(): String? = try {
        Arena.ofConfined().use { arena ->
            val error = Libheif.heif_init(arena, MemorySegment.NULL)
            if (heif_error.code(error) == Libheif.heif_error_Ok()) null else "libheif could not start (code ${heif_error.code(error)})"
        }
    } catch (e: LinkageError) {
        e.message ?: "libheif's functions could not be found"
    }

    private companion object {
        val loaded = AtomicBoolean(false)
    }
}
