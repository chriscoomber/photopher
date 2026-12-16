package photopher.build

import org.gradle.api.DefaultTask
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.MapProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Classpath
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.TaskAction
import org.gradle.api.tasks.UntrackedTask
import org.gradle.jvm.toolchain.JavaLauncher
import org.gradle.process.ExecOperations
import javax.inject.Inject

/**
 * Runs a program limited to two cores, from outside it: the launcher tool starts the program's JVM through
 * `start /affinity`, so the limit holds from the first instruction. Output goes to Gradle's console and the
 * program's exit code decides whether the task fails.
 */
@UntrackedTask(because = "It measures the machine and must run every time")
abstract class TwoCoreRunTask @Inject constructor(private val execOperations: ExecOperations) : DefaultTask() {
    /** The launcher tool's runtime classpath. */
    @get:Classpath
    abstract val launcherClasspath: ConfigurableFileCollection

    /** The program's runtime classpath. */
    @get:Classpath
    abstract val programClasspath: ConfigurableFileCollection

    /** The program's main class. */
    @get:Input
    abstract val mainClass: Property<String>

    /** JVM options of the program (heap, native access). */
    @get:Input
    abstract val jvmArgs: ListProperty<String>

    /** System properties of the program. */
    @get:Input
    abstract val systemProperties: MapProperty<String, String>

    /** The program's own arguments. */
    @get:Input
    abstract val programArgs: ListProperty<String>

    /** The Java the program runs on. */
    @get:Internal
    abstract val javaLauncher: Property<JavaLauncher>

    /** Where the launcher writes the program's argument file. */
    @get:Internal
    abstract val argFileDir: DirectoryProperty

    @TaskAction
    fun run() {
        val java = javaLauncher.get().executablePath.asFile.absolutePath
        val program = jvmArgs.get() + systemProperties.get().map { (key, value) -> "-D$key=$value" } +
            listOf("-cp", programClasspath.asPath, mainClass.get()) + programArgs.get()
        execOperations.javaexec {
            executable = java
            classpath = launcherClasspath
            mainClass.set("photopher.tools.twocores.TwoCoreLauncherKt")
            jvmArgs("--enable-native-access=ALL-UNNAMED")
            args(listOf("--java", java, "--argfile-dir", argFileDir.get().asFile.absolutePath, "--") + program)
        }
    }
}
