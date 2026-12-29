package photopher.ui.dialogs

/** Which naming dialog it is: the one that adds the folder, Welcome's, which adds it to the list, or the one that changes the name of a folder already added. */
enum class NamePurpose { ADD_FOLDER, ADD_TO_LIST, CHANGE_NAME }

/** The dialogs of choosing a folder, of its name, and of no longer using it. Only one is ever open. */
sealed interface FolderDialog {
    /** True while the main button works, so Enter presses it. */
    val mainEnabled: Boolean

    /** The dialogs that can follow picking a folder. */
    sealed interface AfterPicking : FolderDialog

    /** "Name this folder" or "Change name", with its name box; [place] is the folder's place, shown under the box. */
    data class NameIt(val name: NameBoxState, val place: String, val purpose: NamePurpose) : AfterPicking {
        override val mainEnabled: Boolean get() = name.canConfirm
    }

    /** "Already in Photopher": the folder is tracked as [name], at [place]. One button, **OK**. */
    data class AlreadyIn(val name: String, val place: String) : AfterPicking {
        override val mainEnabled: Boolean get() = true
    }

    /**
     * "Stop using" the folder called [name]?, saying what goes for good: [photosInAlbums] of its photos are in [albums], and,
     * when [forgetsChoices], what she said of images in it. The photos of the chosen folders [staying] inside it stay. Both lists
     * are in the order to show. When its photos are still shown inside the folder [insideOf], nothing is lost and it says that instead.
     */
    data class StopUsing(
        val name: String, val insideOf: String?, val photosInAlbums: Int, val albums: List<String>, val forgetsChoices: Boolean, val staying: List<String>,
    ) : FolderDialog {
        override val mainEnabled: Boolean get() = true
    }
}
