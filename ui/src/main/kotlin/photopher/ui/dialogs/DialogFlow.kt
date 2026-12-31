package photopher.ui.dialogs

/**
 * What the user does in a few steps through a dialog, from the press that begins it to its end. No lock of her own asking may start
 * meanwhile: a dialog would be left open, or open, under it, or the work would run while a folder comes or goes. The flow for its part begins
 * nothing during a lock.
 */
fun interface DialogFlow {
    /**
     * Whether it is under way now: its dialog is open or about to open (a folder is being picked or checked, or what the dialog says is
     * being worked out), or what she confirmed in it is still being done. It is so from the press itself, with no gap until the end. Main thread only.
     */
    fun isUnderWay(): Boolean
}
