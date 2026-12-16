package photopher.tools.twocores

import java.nio.file.Paths
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class LauncherArgsTest {
    @Test
    fun `reads the Java form`() {
        assertEquals(
            LaunchRequest.Java(Paths.get("java.exe"), listOf("-cp", "x", "Main"), Paths.get("tmp")),
            LauncherArgs.parse(arrayOf("--java", "java.exe", "--argfile-dir", "tmp", "--", "-cp", "x", "Main")),
        )
    }

    @Test
    fun `reads the program form`() {
        assertEquals(
            LaunchRequest.Program(Paths.get("app.exe"), listOf("a", "b")),
            LauncherArgs.parse(arrayOf("--program", "app.exe", "--", "a", "b")),
        )
    }

    @Test
    fun `refuses anything else`() {
        assertNull(LauncherArgs.parse(emptyArray()))
        assertNull(LauncherArgs.parse(arrayOf("--java", "java.exe", "--", "x")))
        assertNull(LauncherArgs.parse(arrayOf("--program", "app.exe")))
        assertNull(LauncherArgs.parse(arrayOf("--other", "x", "--", "y")))
    }
}
