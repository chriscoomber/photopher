package photopher.platform.picker

import com.sun.jna.Native
import com.sun.jna.Pointer
import com.sun.jna.platform.win32.Kernel32
import com.sun.jna.platform.win32.User32
import com.sun.jna.platform.win32.WinDef
import com.sun.jna.ptr.IntByReference
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assumptions.assumeFalse
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Timeout
import org.junit.jupiter.api.io.TempDir
import org.junit.jupiter.api.condition.EnabledOnOs
import org.junit.jupiter.api.condition.OS
import java.awt.GraphicsEnvironment
import java.nio.file.Path
import java.nio.file.Paths
import java.util.concurrent.atomic.AtomicReference
import javax.swing.JFrame
import javax.swing.SwingUtilities
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The real folder picker on a real window. The test plays the user: it finds the picker's dialog among this
 * process's windows, checks it belongs to the window and that the window is disabled behind it, then presses the
 * dialog's OK or Cancel by sending it the button's command. The dialog opens in a temp folder, so OK confirms that.
 */
@EnabledOnOs(OS.WINDOWS)
@Timeout(value = 60, threadMode = Timeout.ThreadMode.SEPARATE_THREAD)
class FileKitFolderPickerRealTest {
    @TempDir
    lateinit var dir: Path

    private lateinit var frame: JFrame

    private fun picker() = FileKitFolderPicker({ frame }, startIn = dir)

    @BeforeEach
    fun openWindow() {
        assumeFalse(GraphicsEnvironment.isHeadless(), "no desktop: this machine runs without a screen, so no window can open")
        SwingUtilities.invokeAndWait {
            frame = JFrame("picker test").apply {
                setSize(400, 300)
                isVisible = true
            }
        }
    }

    @AfterEach
    fun closeWindow() {
        if (::frame.isInitialized) SwingUtilities.invokeAndWait { frame.dispose() }
    }

    private fun mainHandle() = WinDef.HWND(Native.getWindowPointer(frame))

    @Test
    fun `the picker is modal to the window and gives the folder confirmed`() {
        val seen = playUser(button = OK)
        val picked = runBlocking { picker().pickFolder() }
        val dialog = assertNotNull(seen.get(), "the picker's dialog never appeared")
        assertTrue(dialog.ownedByWindow, "the dialog is not owned by the window")
        assertTrue(dialog.windowDisabled, "the window could still be used while the dialog was open")
        assertEquals(dir.toRealPath(), assertNotNull(picked, "confirming gave no folder").toRealPath())
    }

    @Test
    fun `cancelling the picker gives no folder`() {
        playUser(button = CANCEL)
        assertNull(runBlocking { picker().pickFolder() })
    }

    @Test
    fun `the picker's native part loads from the prepared folder`() {
        playUser(button = CANCEL)
        runBlocking { picker().pickFolder() }
        val loaded = Paths.get(assertNotNull(System.getProperty("jnidispatch.path"), "JNA reported no native part"))
        assertEquals(Path.of(System.getProperty("jna.boot.library.path")).resolve("jnidispatch.dll"), loaded)
    }

    /** What the user saw of the dialog before pressing its button. */
    private class SeenDialog(val ownedByWindow: Boolean, val windowDisabled: Boolean)

    /** Starts a thread that waits for the dialog, looks at it, then presses [button]. */
    private fun playUser(button: Int): AtomicReference<SeenDialog?> {
        val seen = AtomicReference<SeenDialog?>(null)
        val main = mainHandle()
        Thread {
            var dialog: WinDef.HWND? = null
            val deadline = System.nanoTime() + WAIT_NANOS
            while (dialog == null && System.nanoTime() < deadline) {
                Thread.sleep(POLL_MILLIS)
                dialog = findDialog()
            }
            if (dialog == null) return@Thread
            // Let the dialog finish opening before pressing anything.
            Thread.sleep(SETTLE_MILLIS)
            val owner = User32.INSTANCE.GetWindow(dialog, WinDef.DWORD(GW_OWNER.toLong()))
            seen.set(
                SeenDialog(
                    ownedByWindow = owner != null && Pointer.nativeValue(owner.pointer) == Pointer.nativeValue(main.pointer),
                    windowDisabled = !User32.INSTANCE.IsWindowEnabled(main),
                ),
            )
            User32.INSTANCE.PostMessage(dialog, WM_COMMAND, WinDef.WPARAM(button.toLong()), WinDef.LPARAM(0))
        }.apply { isDaemon = true }.start()
        return seen
    }

    /** A visible standard dialog window of this process, or null. */
    private fun findDialog(): WinDef.HWND? {
        val pid = Kernel32.INSTANCE.GetCurrentProcessId()
        var found: WinDef.HWND? = null
        User32.INSTANCE.EnumWindows({ hwnd, _ ->
            val owner = IntByReference()
            User32.INSTANCE.GetWindowThreadProcessId(hwnd, owner)
            val className = CharArray(CLASS_NAME_UNITS)
            User32.INSTANCE.GetClassName(hwnd, className, CLASS_NAME_UNITS)
            val isDialog = owner.value == pid && Native.toString(className) == DIALOG_CLASS && User32.INSTANCE.IsWindowVisible(hwnd)
            if (isDialog) found = hwnd
            !isDialog
        }, null)
        return found
    }

    private companion object {
        const val OK = 1
        const val CANCEL = 2
        const val WM_COMMAND = 0x0111
        const val GW_OWNER = 4
        const val DIALOG_CLASS = "#32770"
        const val CLASS_NAME_UNITS = 64
        const val POLL_MILLIS = 100L
        const val SETTLE_MILLIS = 800L
        const val WAIT_NANOS = 20_000_000_000L
    }
}
