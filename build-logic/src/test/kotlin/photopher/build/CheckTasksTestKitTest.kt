package photopher.build

import org.gradle.testkit.runner.GradleRunner
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import kotlin.test.assertContains
import kotlin.test.assertTrue

/**
 * Runs each check task in a tiny Gradle project (fixtures under `resources/projects`), applying
 * only the plugin under test, to prove the task fails the build for the right reason and passes
 * on the matching good project.
 */
class CheckTasksTestKitTest {
    @TempDir
    lateinit var dir: File

    private fun runner(check: String, variant: String, task: String): GradleRunner {
        val source = File(javaClass.getResource("/projects/$check/$variant")!!.toURI())
        val project = dir.resolve("$check-$variant").also { source.copyRecursively(it) }
        return GradleRunner.create()
            .withProjectDir(project)
            .withPluginClasspath()
            .withArguments(task, "--console=plain")
    }

    private fun assertFailsNaming(check: String, task: String, vararg expected: String) {
        val output = runner(check, "bad", task).buildAndFail().output
        expected.forEach { assertContains(output, it) }
        val good = runner(check, "good", task).build()
        assertTrue(good.output.contains("BUILD SUCCESSFUL"))
    }

    @Test
    fun `checkDependencyLicences fails the build on a disallowed licence`(): Unit =
        assertFailsNaming("dependency-licences", "checkDependencyLicences", "evil:gpl-lib")

    @Test
    fun `checkBundledParts fails the build on an unlisted bundled file`(): Unit =
        assertFailsNaming("bundled-parts", "checkBundledParts", "natives/mystery.dll")

    @Test
    fun `checkNativeFileSet fails the build on an extra file`(): Unit =
        assertFailsNaming("native-file-set", "checkNativeFileSet", "extra: extra.dll")

    @Test
    fun `checkEditionContents fails the build on a model file in the standard edition`(): Unit =
        assertFailsNaming("edition-contents", "checkEditionContents", "clip.onnx")

    @Test
    fun `checkProjectLicence fails the build on a non-MIT licence`(): Unit =
        assertFailsNaming("project-licence", "checkProjectLicence", "not the MIT licence")

    @Test
    fun `checkSkikoVersion fails the build on a second Skiko version`(): Unit =
        assertFailsNaming("skiko-version", "checkSkikoVersion", "compose-desktop:1.0", "0.9.2")
}
