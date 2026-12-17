package photopher.core.ports

/** What putting something on the computer's clipboard gave. */
sealed interface ClipboardResult {
    /** It is on the clipboard, ready to paste. */
    data object Put : ClipboardResult

    /** Another program kept the clipboard to itself for too long: nothing was put on it. */
    data object Busy : ClipboardResult
}

/**
 * Port for the computer's clipboard. Implementations switch to their own context; an expected failure (another
 * program holding the clipboard) is [ClipboardResult.Busy], never an exception.
 */
interface Clipboard {
    /** Puts [picture] (already upright and scaled) on the clipboard as a picture, replacing what was there. */
    suspend fun putImage(picture: RgbaPicture): ClipboardResult
}
