package photopher.app

import photopher.app.skeleton.StartProblem
import photopher.core.ports.AppDataRoot
import org.junit.jupiter.api.io.TempDir
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class BootstrapTest {
    @TempDir
    lateinit var temp: Path

    private fun located(appData: Path = temp.resolve("data"), resources: String? = temp.toString(), create: (Path) -> Unit = { Files.createDirectories(it) }) =
        AppBootstrap.locate(
            { AppDataRoot.Found(appData) },
            { name -> if (name == "compose.application.resources.dir") resources else null },
            create,
        )

    @Test
    fun `sets the sqlite, ONNX Runtime and JNA library properties to the natives folder`() {
        val set = linkedMapOf<String, String>()

        NativeLibraryPaths.configure(temp.resolve("natives")) { key, value -> set[key] = value }

        val folder = temp.resolve("natives").toString()
        assertEquals(
            listOf(
                "org.sqlite.lib.path" to folder, "org.sqlite.lib.name" to "sqlitejdbc.dll",
                "onnxruntime.native.path" to folder, "jna.boot.library.path" to folder, "jna.nounpack" to "true",
            ),
            set.toList(),
        )
    }

    @Test
    fun `reports bundled files not found when the resources property is unset`() {
        assertEquals(BootstrapResult.Failed(StartProblem.BundledFilesNotFound), located(resources = null))
    }

    @Test
    fun `reports the app data folder not found`() {
        val result = AppBootstrap.locate({ AppDataRoot.NotFound("nowhere") }, { null })

        assertEquals(BootstrapResult.Failed(StartProblem.AppDataNotFound("nowhere")), result)
    }

    @Test
    fun `reports an app data folder that can't be created`() {
        val denied = located(create = { throw IOException("denied") })
        assertEquals(BootstrapResult.Failed(StartProblem.AppDataNotWritable("denied")), denied)

        val blocker = Files.createFile(temp.resolve("blocker"))
        val inTheWay = located(appData = blocker)
        assertIs<BootstrapResult.Failed>(inTheWay)
        assertIs<StartProblem.AppDataNotWritable>(inTheWay.problem)
    }

    @Test
    fun `places the catalog and previews in app data and natives and models under the resources folder`() {
        val dirs = (located() as BootstrapResult.Located).dirs

        assertEquals(temp.resolve("data").resolve("catalog.db"), dirs.catalogFile)
        assertEquals(temp.resolve("data").resolve("previews.db"), dirs.previewFile)
        assertEquals(temp.resolve("natives"), dirs.nativeDir)
        assertEquals(temp.resolve("models"), dirs.modelDir)
        assertTrue(Files.isDirectory(dirs.appData))
    }
}
