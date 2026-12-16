package photopher.app.start

/** Why the app could not start. The window shows it, because an installed app has no console. */
sealed interface StartProblem {
    /** The place for the app data folder could not be worked out; [reason] is for the log. */
    data class AppDataNotFound(val reason: String) : StartProblem

    /** The app data folder could not be created (an IOException or SecurityException from creating it). */
    data class AppDataNotWritable(val detail: String) : StartProblem

    /** The folder of files bundled with the app (natives, models, licences) is missing. */
    data object BundledFilesNotFound : StartProblem

    /** The catalog store could not be opened; [detail] is for the log. */
    data class CatalogUnusable(val detail: String) : StartProblem

    /** The preview store could not be opened; [detail] is for the log. */
    data class PreviewsUnusable(val detail: String) : StartProblem

    /** The HEIC libraries did not load; [detail] is for the log. */
    data class HeicDecoderUnavailable(val detail: String) : StartProblem
}
