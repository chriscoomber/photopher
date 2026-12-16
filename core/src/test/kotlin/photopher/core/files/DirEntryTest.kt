package photopher.core.files

import photopher.core.photo.Fingerprint
import kotlin.test.Test
import kotlin.test.assertEquals

class DirEntryTest {
    @Test
    fun `the fingerprint is the size and modified time`() {
        val entry = DirEntry("a.jpg", EntryKind.FILE, sizeBytes = 123, modifiedAtMillis = 456, hidden = false, system = false)
        assertEquals(Fingerprint(123, 456), entry.fingerprint)
    }
}
