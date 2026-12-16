// Development tool: starts a program limited to two cores, from outside it, so the program never changes its own affinity.
plugins { id("photopher.kotlin-jvm") }

// The launcher reads the processor topology through Java's foreign function API.
tasks.withType<Test>().configureEach { jvmArgs("--enable-native-access=ALL-UNNAMED") }

// Starts a program limited to two cores: -PtwoCoresProgram=<exe> and optionally -PtwoCoresArgs="<arguments split on spaces>".
tasks.register<JavaExec>("startLimited") {
    description = "Starts a program limited to two cores."
    group = "performance"
    classpath = sourceSets.main.get().runtimeClasspath
    mainClass.set("photopher.tools.twocores.TwoCoreLauncherKt")
    jvmArgs("--enable-native-access=ALL-UNNAMED")
    val program = providers.gradleProperty("twoCoresProgram")
    val programArgs = providers.gradleProperty("twoCoresArgs").orElse("")
    argumentProviders += CommandLineArgumentProvider {
        require(program.isPresent) { "Pass the program to start: -PtwoCoresProgram=<exe>" }
        listOf("--program", program.get(), "--") + programArgs.get().split(' ').filter { it.isNotBlank() }
    }
}
