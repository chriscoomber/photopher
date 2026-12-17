package photopher.platform.instance

import java.awt.Frame

/**
 * Passes this process's right to bring a window to the front on to whichever process asks next. A second launch
 * calls it just before it asks the running Photopher forward, so Windows lets that window come to the front
 * instead of only flashing its taskbar button. Blocking and quick; never throws.
 */
fun interface ForegroundHandover {
    /** Hands the right over; does nothing where the system has no such rule. */
    fun allowAnyProcessToComeForward()
}

/** Where there is no Windows: there is no such rule, so there is nothing to hand over. */
internal object NoForegroundHandover : ForegroundHandover {
    override fun allowAnyProcessToComeForward() = Unit
}

/** The window state to bring a window back to: shown again if minimised, and still maximised if it was. */
object WindowRestore {
    /** [extendedState] (an AWT `Frame` state) without the minimised flag; the rest kept as it was. */
    fun shownAgain(extendedState: Int): Int = extendedState and Frame.ICONIFIED.inv()
}
