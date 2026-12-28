package photopher.media

import kotlinx.coroutines.Dispatchers
import photopher.media.heif.HeicDecoder
import photopher.media.heif.HeifLoadResult
import photopher.media.heif.LibheifLoader
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.assertIs

/** The committed fixture files, read from the test classpath as bytes. */
object Fixtures {
    fun bytes(path: String): ByteArray =
        checkNotNull(Fixtures::class.java.getResourceAsStream("/fixtures/$path")) { "fixture $path is missing" }.use { it.readAllBytes() }

    /** The paths of every fixture in [folder] and below it. */
    fun names(folder: String): List<String> {
        val root = Path.of(checkNotNull(Fixtures::class.java.getResource("/fixtures")) { "the fixtures are missing" }.toURI())
        return Files.walk(root.resolve(folder)).use { paths ->
            paths.filter(Files::isRegularFile).map { root.relativize(it).joinToString("/") }.toList()
        }
    }
}

/** The real libheif from the prepared natives folder, loaded once for the whole test JVM. */
object RealHeif {
    val decoder: HeicDecoder by lazy {
        val dir = Path.of(requireNotNull(System.getProperty("photopher.nativeDir")) { "photopher.nativeDir is not set" })
        assertIs<HeifLoadResult.Loaded>(LibheifLoader().load(dir)).decoder
    }
}

val cpu = Dispatchers.Default
