package photopher.ui.dialogs

/** Which naming dialog it is: the one that adds the folder, or Welcome's, which adds it to the list. */
enum class NamePurpose { ADD_FOLDER, ADD_TO_LIST }

/** The dialogs of choosing a folder. Only one is ever open. */
sealed interface FolderDialog {
    /** True while the main button works, so Enter presses it. */
    val mainEnabled: Boolean

    /** "Name this folder", with its name box; [place] is the folder's place, shown under the box. */
    data class NameIt(val name: NameBoxState, val place: String, val purpose: NamePurpose) : FolderDialog {
        override val mainEnabled: Boolean get() = name.canConfirm
    }

    /** "Already in Photopher": the folder is tracked as [name], at [place]. One button, **OK**. */
    data class AlreadyIn(val name: String, val place: String) : FolderDialog {
        override val mainEnabled: Boolean get() = true
    }
}
