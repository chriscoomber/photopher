package photopher.build

import org.gradle.api.GradleException
import org.junit.jupiter.api.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class InstallFolderNameTest {
    @Test
    fun `accepts a single install folder name with spaces`() {
        assertEquals("Photopher with AI", InstallFolderName.require("Photopher with AI"))
    }

    @Test
    fun `rejects an install folder name with a path separator`() {
        listOf("Programs\\Photopher", "Programs/Photopher").forEach { name ->
            val failure = assertFailsWith<GradleException> { InstallFolderName.require(name) }
            assertContains(failure.message.orEmpty(), "'$name'")
        }
    }

    @Test
    fun `rejects a blank install folder name`() {
        assertFailsWith<GradleException> { InstallFolderName.require("  ") }
    }
}
