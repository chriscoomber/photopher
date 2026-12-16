package photopher.core.files

/** The image file names the scan takes. Pure. */
object SupportedFiles {
    private val extensions = setOf("jpg", "jpeg", "png", "heic", "heif", "webp")

    /**
     * True when the name's extension (the part after the last dot), ignoring case, is jpg, jpeg, png,
     * heic, heif or webp. The format itself is still decided from the file's bytes, never from the name.
     */
    fun isCandidate(fileName: String): Boolean {
        val dot = fileName.lastIndexOf('.')
        if (dot < 0) return false
        return fileName.substring(dot + 1).lowercase() in extensions
    }
}
