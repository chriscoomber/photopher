package photopher.build

import java.nio.ByteBuffer
import java.security.MessageDigest

/** Names a native build cache folder after the inputs that decide its content. */
object CacheKey {
    /** SHA-256 (hex, first 16 characters) over every file's length and bytes, in order. */
    fun of(files: List<ByteArray>): String {
        val digest = MessageDigest.getInstance("SHA-256")
        files.forEach { bytes ->
            digest.update(ByteBuffer.allocate(Long.SIZE_BYTES).putLong(bytes.size.toLong()).array())
            digest.update(bytes)
        }
        return digest.digest().toHex().take(16)
    }
}

/** Lower-case hex text of these bytes. */
fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }
