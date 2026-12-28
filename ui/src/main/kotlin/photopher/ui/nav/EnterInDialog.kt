package photopher.ui.nav

/**
 * Follows the Enter key from going down to being let go, so one press does one thing around a dialog. Held down, the key
 * repeats: once it has closed or changed the dialog it must not go on to press what has the focus then. Main thread only.
 */
class EnterInDialog {
    private var isDown = false
    private var downIn: Any? = null
    private var taken = false

    /**
     * Whether nothing more may come of this press. Call it for every Enter event, [goingDown] or let go, with the
     * [dialog] open now (null for none). True once the dialog took the press ([taken]), or when another dialog, or none, is
     * open than when the key went down.
     */
    fun isUsedUp(dialog: Any?, goingDown: Boolean): Boolean {
        if (goingDown && !isDown) {
            isDown = true
            downIn = dialog
            taken = false
        }
        val usedUp = isDown && (taken || dialog != downIn)
        if (!goingDown) isDown = false
        return usedUp
    }

    /** The dialog acted on this press as the key went down, or it is a press of its greyed-out main button. */
    fun taken() {
        taken = true
    }
}
