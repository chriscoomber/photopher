package photopher.app.skeleton

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertNull

class ClasspathResourcesTest {
    private val resources = ClasspathResources(Dispatchers.IO)

    @Test
    fun `reads a resource's bytes`() = runTest {
        assertContentEquals(byteArrayOf(1, 2, 3), resources.read("/photopher/app/skeleton/test-resource.bin"))
    }

    @Test
    fun `returns nothing for a missing resource`() = runTest {
        assertNull(resources.read("/photopher/app/skeleton/no-such-file.bin"))
    }
}
