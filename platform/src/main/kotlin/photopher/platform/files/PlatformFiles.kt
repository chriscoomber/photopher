package photopher.platform.files

import kotlinx.coroutines.CoroutineDispatcher
import photopher.core.ports.FileSystemPort
import photopher.platform.OsFamily
import photopher.platform.files.windows.WindowsLister
import photopher.platform.files.windows.WindowsRawAttributes

/** Builds the platform's [FileSystemPort] and raw attribute reader. */
object PlatformFiles {
    /** Windows: the foreign-function lister; other systems: the portable stub. Calls run on [io]. */
    fun forOs(os: OsFamily, io: CoroutineDispatcher): FileSystemPort =
        LocalFiles(if (os == OsFamily.WINDOWS) WindowsLister() else PortableLister(), io)

    /** Windows: the foreign-function reader; other systems: one that answers NotSupported. Blocking. */
    fun rawAttributeReader(os: OsFamily): RawAttributeReader =
        if (os == OsFamily.WINDOWS) WindowsRawAttributes(WindowsLister()) else RawAttributeReader { RawAttributesResult.NotSupported }
}
