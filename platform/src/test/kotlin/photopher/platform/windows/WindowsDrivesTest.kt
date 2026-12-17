package photopher.platform.windows

import photopher.core.place.DriveIdentity
import photopher.core.ports.DriveDetails
import kotlin.test.Test
import kotlin.test.assertEquals

/** How a volume's serial number and label become the drive details. Pure: the system is not asked. */
class WindowsDrivesTest {
    @Test
    fun `the identity is the serial as eight upper-case hex digits`() {
        assertEquals(DriveIdentity("0000ABCD"), WindowsDrives.detailsOf(VolumeInformation(0xABCD, "Photos")).identity)
    }

    @Test
    fun `a serial with the top bit set is shown as its unsigned value`() {
        assertEquals(DriveIdentity("662024A5"), WindowsDrives.detailsOf(VolumeInformation(0x662024A5, "")).identity)
        assertEquals(DriveIdentity("FFFFFFFF"), WindowsDrives.detailsOf(VolumeInformation(-1, "")).identity)
    }

    @Test
    fun `the label is kept as the system gave it`() {
        assertEquals(DriveDetails(DriveIdentity("00000001"), "Family disk"), WindowsDrives.detailsOf(VolumeInformation(1, "Family disk")))
    }

    @Test
    fun `an empty label is no label`() {
        assertEquals(null, WindowsDrives.detailsOf(VolumeInformation(1, "")).label)
    }
}
