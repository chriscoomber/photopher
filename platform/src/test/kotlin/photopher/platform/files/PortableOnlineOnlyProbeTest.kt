package photopher.platform.files

import photopher.core.files.EntryKind
import photopher.core.ports.RawAttributeBits
import photopher.platform.OsFamily
import java.nio.file.Paths
import kotlin.test.Test
import kotlin.test.assertFalse

class PortableOnlineOnlyProbeTest {
    @Test
    fun `nothing is online only`() {
        val path = Paths.get("").toAbsolutePath().resolve("entry")
        for (os in listOf(OsFamily.MAC, OsFamily.LINUX)) {
            val probe = PlatformFiles.onlineOnlyProbe(os)
            for (kind in EntryKind.entries) {
                assertFalse(probe.isOnlineOnly(path, kind, null), "$os $kind with no bits")
                // Even bits that mean online only on Windows mean nothing here.
                assertFalse(probe.isOnlineOnly(path, kind, RawAttributeBits(-1)), "$os $kind with every bit")
            }
        }
    }
}
