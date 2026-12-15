package photopher.app.skeleton

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

/**
 * Reads a classpath resource's bytes with [Class.getResourceAsStream] (never a URL connection) on
 * [io]. Returns null when the resource is absent.
 */
class ClasspathResources(
    private val io: CoroutineDispatcher,
    private val anchor: Class<*> = ClasspathResources::class.java,
) {
    suspend fun read(path: String): ByteArray? = withContext(io) {
        anchor.getResourceAsStream(path)?.use { it.readBytes() }
    }
}
