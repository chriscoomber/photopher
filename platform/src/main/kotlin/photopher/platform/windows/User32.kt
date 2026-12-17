package photopher.platform.windows

import photopher.platform.instance.ForegroundHandover
import java.lang.foreign.Arena
import java.lang.foreign.FunctionDescriptor
import java.lang.foreign.Linker
import java.lang.foreign.SymbolLookup
import java.lang.foreign.ValueLayout

/**
 * `AllowSetForegroundWindow(ASFW_ANY)` from Windows' `user32`, as a hand-written foreign-function downcall. Opens no
 * file. A failure to load or call it is reported on the error output and otherwise ignored: the running Photopher
 * then may only flash its taskbar button, which is no reason to fail a launch that is about to exit anyway.
 */
internal class WindowsForegroundHandover : ForegroundHandover {
    override fun allowAnyProcessToComeForward() {
        try {
            val linker = Linker.nativeLinker()
            val user32 = SymbolLookup.libraryLookup("user32", Arena.global())
            val allow = linker.downcallHandle(
                user32.find("AllowSetForegroundWindow").orElseThrow { UnsatisfiedLinkError("AllowSetForegroundWindow") },
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.JAVA_INT),
            )
            val ok = allow.invoke(ASFW_ANY) as Int
            if (ok == 0) System.err.println("AllowSetForegroundWindow refused; the running Photopher may only flash")
        } catch (e: Throwable) {
            // Includes a missing library or symbol (an Error): the launch exits next whatever happens here.
            System.err.println("AllowSetForegroundWindow could not be called: $e")
        }
    }

    private companion object {
        /** `ASFW_ANY`: any process may set the foreground window next. */
        const val ASFW_ANY = -1
    }
}
