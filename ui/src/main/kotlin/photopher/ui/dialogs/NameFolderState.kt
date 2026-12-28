package photopher.ui.dialogs

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import photopher.core.tracking.NameCheck
import photopher.core.tracking.NameRules

/** Why a folder name gets a line under its box, if it does. */
sealed interface NameReason {
    /** The box is empty or holds only spaces: guidance, not a problem. The main button is greyed out. */
    data object Empty : NameReason

    /** Another folder, [existing] (its name as written), already has this name: a problem. Greyed out. */
    data class Taken(val existing: String) : NameReason

    /** The box holds as many letters as it takes: guidance, and the main button still works. */
    data object AtLimit : NameReason
}

/**
 * The name box of the naming dialog: the text, its reason line and whether the name can be used. It opens with
 * [filledName] all selected, so typing replaces it. Every change is cut to the longest name allowed (a long paste
 * included), counting a letter made of two characters as one. [place] is the folder's place, shown under the box.
 * [otherNames] are the names the new one must not repeat.
 *
 * Main thread only. [field] is Compose state, so the dialog redraws as the user types.
 */
class NameFolderState(filledName: String, val place: String, private val otherNames: List<String>) {
    /** What the box holds, with its selection. */
    var field: TextFieldValue by mutableStateOf(TextFieldValue(filledName, TextRange(0, filledName.length)))
        private set

    // "this." because a bare "field" in a getter would mean the getter's own backing field.
    private val check: NameCheck get() = NameRules.checkFolderName(this.field.text, otherNames)

    /** The line under the box, or null when there is nothing to say. */
    val reason: NameReason?
        get() = when (val c = check) {
            NameCheck.Empty -> NameReason.Empty
            is NameCheck.Taken -> NameReason.Taken(c.existing)
            is NameCheck.Ok -> if (c.atLimit) NameReason.AtLimit else null
        }

    /** True while the name can be used, so the main button works. */
    val canConfirm: Boolean get() = check is NameCheck.Ok

    /** Takes what the user typed, cut to the longest name allowed. */
    fun edit(value: TextFieldValue) {
        val text = NameRules.cutToLimit(value.text)
        if (text.length == value.text.length) {
            field = value
            return
        }
        // Cut: keep the selection inside what is left.
        val end = text.length
        field = value.copy(text = text, selection = TextRange(value.selection.start.coerceAtMost(end), value.selection.end.coerceAtMost(end)))
    }

    /** The name to give the folder (end spaces dropped), or null while it can't be used. */
    fun confirmedName(): String? = (check as? NameCheck.Ok)?.name
}
