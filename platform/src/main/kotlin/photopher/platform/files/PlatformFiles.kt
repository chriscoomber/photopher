package photopher.platform.files

import kotlinx.coroutines.CoroutineDispatcher
import photopher.core.ports.AllowedPlaces
import photopher.core.ports.FileSystemPort
import photopher.core.ports.OnlineOnlyProbe
import photopher.platform.OsFamily
import photopher.platform.files.windows.WindowsLister
import photopher.platform.files.windows.WindowsRawAttributes

/** Builds the platform's [FileSystemPort], online-only probe and raw attribute reader. */
object PlatformFiles {
    /**
     * The guarded file port. Windows: the foreign-function lister; other systems: the portable stub. Calls
     * run on [io]. Listing or reading outside [allowed] gives Refused. [allowed] has no default: a default
     * that let everything through would switch the guard off silently.
     */
    fun forOs(os: OsFamily, io: CoroutineDispatcher, allowed: AllowedPlaces, probe: OnlineOnlyProbe = onlineOnlyProbe(os)): FileSystemPort =
        LocalFiles(if (os == OsFamily.WINDOWS) WindowsLister() else PortableLister(), io, allowed, probe)

    /** Windows: the attribute-bit rule; other systems: one that always says no. */
    fun onlineOnlyProbe(os: OsFamily): OnlineOnlyProbe =
        if (os == OsFamily.WINDOWS) WindowsOnlineOnlyProbe else PortableOnlineOnlyProbe

    /** Windows: the foreign-function reader; other systems: one that answers NotSupported. Blocking. */
    fun rawAttributeReader(os: OsFamily): RawAttributeReader =
        if (os == OsFamily.WINDOWS) WindowsRawAttributes(WindowsLister()) else RawAttributeReader { RawAttributesResult.NotSupported }
}
