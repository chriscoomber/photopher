package photopher.media.metadata

/** Cleans the camera make and model text a photo records. */
internal object CameraText {
    /** Trims spaces and NULs from both ends; a blank result is "not recorded" (null). */
    fun clean(text: String?): String? = text?.trim { it == ' ' || it == '\u0000' }?.takeIf { it.isNotEmpty() }
}
