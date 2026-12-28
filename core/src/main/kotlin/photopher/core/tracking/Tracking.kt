package photopher.core.tracking

import photopher.core.library.TrackedFolder
import photopher.core.place.PathKey
import photopher.core.ports.DriveDetails
import photopher.core.ports.KnownFolderKind
import java.nio.file.Path
import java.util.Locale

/**
 * A folder offered on Welcome: where it is, its filled-in name and the drive it was checked on. [kind] is the known
 * folder it is, or null for a folder the user picked with the folder picker.
 */
data class Suggestion(val kind: KnownFolderKind?, val path: Path, val name: String, val drive: DriveDetails)

/**
 * A folder the user picked that can be added: where it is ([path], absolute and normalised, and its [pathKey]), the
 * drive it is on, the name to fill the name box with (its own name, cut to 40 letters) and the friendly names
 * already in use, which the new name must not repeat.
 */
data class PickedFolder(
    val path: Path,
    val pathKey: PathKey,
    val drive: DriveDetails,
    val filledName: String,
    val namesInUse: List<String>,
)

/** What checking a picked folder found. */
sealed interface AddCheck {
    /** The folder is already tracked as [folder] (same drive, same place): nothing more to do. */
    data class AlreadyTracked(val folder: TrackedFolder) : AddCheck

    /**
     * The folder is the top of a drive. Until the whole-drive warning exists, such a folder is not added and
     * nothing is shown.
     */
    data object DriveTop : AddCheck

    /** The folder can be added once it is named. */
    data class CanAdd(val picked: PickedFolder) : AddCheck

    /** The place is not a folder, or its drive can't be read; [reason] is for a developer. Nothing happens. */
    data class CantUse(val reason: String) : AddCheck
}

/** A folder to record as tracked. */
data class NewTrackedFolder(
    val drive: DriveDetails,
    val path: String,
    val name: String,
    val nameKey: String,
    val reachedByOuter: Boolean,
    val addedAtMillis: Long,
)

/** Whether a name for a tracked folder or an album can be used, as the user types it. */
sealed interface NameCheck {
    /**
     * The name can be used. [name] is the text with its end spaces dropped; [atLimit] is true when the box holds
     * as many letters as it takes, so the user is told why typing more does nothing.
     */
    data class Ok(val name: String, val atLimit: Boolean) : NameCheck

    /** Nothing but spaces: the main button stays greyed out. */
    data object Empty : NameCheck

    /** Another folder, or another album, already has this name; [existing] is that one's name as it is written. */
    data class Taken(val existing: String) : NameCheck
}

/** The rules for the names of tracked folders and of albums. Pure. */
object NameRules {
    /** The longest a name may be, in code points. */
    const val MAX_LENGTH = 40

    /**
     * The comparison key: end whitespace dropped, then upper-cased and lower-cased with [Locale.ROOT]
     * (so a sharp s and "SS" compare equal).
     */
    fun nameKey(text: String): String = text.trim().uppercase(Locale.ROOT).lowercase(Locale.ROOT)

    /**
     * Checks the text in a name box against the rules: not empty once its end spaces are dropped, and not the
     * name of any of [others] (compared by [nameKey]). [text] is what the box holds, already cut by [cutToLimit].
     */
    fun checkFolderName(text: String, others: Collection<String>): NameCheck = check(text, others)

    /** As [checkFolderName], for an album's name: [others] are the other albums'. An album may share a folder's name. */
    fun checkAlbumName(text: String, others: Collection<String>): NameCheck = check(text, others)

    private fun check(text: String, others: Collection<String>): NameCheck {
        val name = text.trim()
        if (name.isEmpty()) return NameCheck.Empty
        val key = nameKey(name)
        others.firstOrNull { nameKey(it) == key }?.let { return NameCheck.Taken(it) }
        return NameCheck.Ok(name, atLimit = text.codePointCount(0, text.length) >= MAX_LENGTH)
    }

    /** What a name box keeps of [text]: its first [MAX_LENGTH] letters (code points), spaces included. */
    fun cutToLimit(text: String): String =
        if (text.codePointCount(0, text.length) <= MAX_LENGTH) text else text.substring(0, text.offsetByCodePoints(0, MAX_LENGTH))

    /** [text] with end whitespace dropped and cut to [MAX_LENGTH] code points. */
    fun fit(text: String): String {
        val trimmed = text.trim()
        if (trimmed.codePointCount(0, trimmed.length) <= MAX_LENGTH) return trimmed
        return trimmed.substring(0, trimmed.offsetByCodePoints(0, MAX_LENGTH))
    }
}
