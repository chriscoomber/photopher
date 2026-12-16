package photopher.core.tracking

import photopher.core.ports.DriveDetails
import photopher.core.ports.KnownFolderKind
import java.nio.file.Path
import java.util.Locale

/** A folder offered on Welcome: where it is, its filled-in name and the drive it was checked on. */
data class Suggestion(val kind: KnownFolderKind, val path: Path, val name: String, val drive: DriveDetails)

/** A folder to record as tracked. */
data class NewTrackedFolder(
    val drive: DriveDetails,
    val path: String,
    val name: String,
    val nameKey: String,
    val reachedByOuter: Boolean,
    val addedAtMillis: Long,
)

/** The rules for a tracked folder's name. Pure. */
object NameRules {
    /** The longest a name may be, in code points. */
    const val MAX_LENGTH = 40

    /**
     * The comparison key: end whitespace dropped, then upper-cased and lower-cased with [Locale.ROOT]
     * (so a sharp s and "SS" compare equal).
     */
    fun nameKey(text: String): String = text.trim().uppercase(Locale.ROOT).lowercase(Locale.ROOT)

    /** [text] with end whitespace dropped and cut to [MAX_LENGTH] code points. */
    fun fit(text: String): String {
        val trimmed = text.trim()
        if (trimmed.codePointCount(0, trimmed.length) <= MAX_LENGTH) return trimmed
        return trimmed.substring(0, trimmed.offsetByCodePoints(0, MAX_LENGTH))
    }
}
