package photopher.platform

import photopher.core.ports.AppDataLocation
import photopher.core.ports.AppDataRoot
import java.nio.file.Path
import java.nio.file.Paths

/** The operating system families Photopher knows about. */
enum class OsFamily {
    WINDOWS, MAC, LINUX;

    companion object {
        /** "Windows..." gives WINDOWS, "Mac..." gives MAC, anything else LINUX. */
        fun of(osName: String): OsFamily = when {
            osName.startsWith("Windows", ignoreCase = true) -> WINDOWS
            osName.startsWith("Mac", ignoreCase = true) -> MAC
            else -> LINUX
        }
    }
}

/** `%LOCALAPPDATA%\Photopher`. NotFound when the variable is unset or blank. [env] reads an environment variable. */
class WindowsAppDataLocation(private val env: (String) -> String?) : AppDataLocation {
    override fun root(): AppDataRoot {
        val base = env("LOCALAPPDATA")?.takeIf { it.isNotBlank() }
            ?: return AppDataRoot.NotFound("LOCALAPPDATA is not set")
        return AppDataRoot.Found(Paths.get(base).resolve("Photopher"))
    }
}

/**
 * macOS: `~/Library/Application Support/Photopher`; Linux: `$XDG_DATA_HOME/photopher`, else
 * `~/.local/share/photopher`. A stub for now: no non-Windows build exists, so it never runs.
 */
class PortableAppDataLocation(
    private val os: OsFamily,
    private val env: (String) -> String?,
    private val userHome: String,
) : AppDataLocation {
    override fun root(): AppDataRoot {
        val path: Path = when (os) {
            OsFamily.MAC -> Paths.get(userHome, "Library", "Application Support", "Photopher")
            else -> {
                val xdg = env("XDG_DATA_HOME")?.takeIf { it.isNotBlank() }
                if (xdg != null) Paths.get(xdg, "photopher") else Paths.get(userHome, ".local", "share", "photopher")
            }
        }
        return AppDataRoot.Found(path)
    }
}
