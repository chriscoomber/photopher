package photopher.services.tracking

import photopher.core.tracking.NameRules
import java.nio.file.Path

/**
 * Fills in a name for each suggested folder: the folder's own name cut to 40 characters, and when it clashes
 * with a name already taken, " (2)", " (3)" and so on, with the name cut so the whole stays within 40. Pure.
 */
internal class SuggestionNamer(takenNames: Collection<String>) {
    private val takenKeys = takenNames.mapTo(HashSet()) { NameRules.nameKey(it) }

    /** The name for [path]; remembers it, so a later folder with the same name gets a number. */
    fun nameFor(path: Path): String {
        val base = NameRules.fit(path.fileName?.toString() ?: path.toString().trimEnd('\\', '/'))
        var candidate = base
        var number = 2
        while (NameRules.nameKey(candidate) in takenKeys) {
            val suffix = " ($number)"
            candidate = NameRules.fit(cutTo(base, NameRules.MAX_LENGTH - suffix.length)) + suffix
            number++
        }
        takenKeys += NameRules.nameKey(candidate)
        return candidate
    }

    private fun cutTo(text: String, codePoints: Int): String =
        if (text.codePointCount(0, text.length) <= codePoints) text else text.substring(0, text.offsetByCodePoints(0, codePoints))
}
