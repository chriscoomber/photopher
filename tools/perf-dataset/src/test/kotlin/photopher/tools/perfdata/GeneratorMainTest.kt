package photopher.tools.perfdata

import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class GeneratorMainTest {
    @TempDir
    lateinit var temp: Path

    private val support by lazy { LibraryTestSupport(temp) }
    private val output = mutableListOf<String>()

    private fun run(vararg args: String): Int = runGenerator(arrayOf(*args), support.repo, support.noAttributes, { null }, { output += it }, support.photoSize)

    @Test
    fun `mutating a folder with no library exits with code 2 and writes nothing`() {
        assertEquals(2, run("--target", support.target.toString(), "--count", "40", "--mutate", "10"))
        assertTrue(!Files.exists(support.target))
        assertTrue(output.any { "no generated library" in it.lowercase() }, output.toString())
    }

    @Test
    fun `mutating a library made with another seed exits with code 2 and changes nothing`() {
        assertEquals(0, run("--target", support.target.toString(), "--count", "40", "--seed", "1"))
        val before = support.snapshot(support.ready().library)
        assertEquals(2, run("--target", support.target.toString(), "--count", "40", "--seed", "2", "--mutate", "10"))
        assertEquals(before, support.snapshot(support.ready().library))
    }

    @Test
    fun `a refused target exits with code 2`() {
        assertEquals(2, run("--target", support.repo.resolve("inside").toString()))
        assertTrue(output.single().contains("inside the Photopher repository"), output.toString())
        assertEquals(2, run("--target"))
    }

    @Test
    fun `a finished run says where the library is and that nothing deletes it`() {
        assertEquals(0, run("--target", support.target.toString(), "--count", "12"))
        assertTrue(output.any { it.startsWith("Library ready at") && "12 files" in it })
        assertTrue(output.any { "Delete the folder" in it && "nothing deletes it automatically" in it })
    }
}
