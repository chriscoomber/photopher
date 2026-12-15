package photopher.media.heif

import org.junit.jupiter.api.io.TempDir
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

/**
 * These run with an injected `loadLibrary` and never really load libheif, so the loader's
 * process-wide "already loaded" flag is never set here (the integration tests do the real load).
 */
class LibheifLoaderTest {
    @TempDir
    lateinit var nativeDir: Path

    private fun put(name: String) = Files.writeString(nativeDir.resolve(name), "not really a library")

    @ParameterizedTest
    @ValueSource(strings = [HeifNativeFiles.LIBDE265, HeifNativeFiles.LIBHEIF])
    fun `reports a missing libde265 or libheif file`(missing: String) {
        listOf(HeifNativeFiles.LIBDE265, HeifNativeFiles.LIBHEIF).filter { it != missing }.forEach(::put)
        val loaded = mutableListOf<String>()

        val result = LibheifLoader { loaded += Path.of(it).fileName.toString() }.load(nativeDir)

        assertEquals(HeifLoadResult.FileMissing(nativeDir.resolve(missing)), result)
        assertEquals(false, missing in loaded, "must not try to load the missing file")
    }

    @Test
    fun `reports a library that will not load`() {
        put(HeifNativeFiles.LIBDE265)
        put(HeifNativeFiles.LIBHEIF)

        val result = LibheifLoader { throw UnsatisfiedLinkError("bad") }.load(nativeDir)

        assertEquals(HeifLoadResult.LoadFailed("bad"), result)
    }

    @Test
    fun `loads libde265 before libheif`() {
        put(HeifNativeFiles.LIBDE265)
        put(HeifNativeFiles.LIBHEIF)
        val order = mutableListOf<String>()

        // Fail the second load, so the test stops before heif_init is ever reached.
        val result = LibheifLoader {
            order += Path.of(it).fileName.toString()
            if (order.size == 2) throw UnsatisfiedLinkError("stop here")
        }.load(nativeDir)

        assertIs<HeifLoadResult.LoadFailed>(result)
        assertEquals(listOf(HeifNativeFiles.LIBDE265, HeifNativeFiles.LIBHEIF), order)
    }
}
