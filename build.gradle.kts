plugins {
    base
    id("photopher.natives")
    id("photopher.project-licence")
}

group = "photopher"

// The leaf projects; `:tools` itself has no build of its own.
val leafProjects = subprojects.filter { it.childProjects.isEmpty() }

tasks.named("check") {
    leafProjects.forEach { dependsOn("${it.path}:check") }
    dependsOn(gradle.includedBuild("build-logic").task(":test"))
}
tasks.named("build") {
    leafProjects.forEach { dependsOn("${it.path}:build") }
}

// One command builds both installers (`.msi`), one per edition.
tasks.register("packageInstallers") {
    group = "distribution"
    description = "Builds the Windows installer of each edition."
    dependsOn(":app-standard:packageMsi", ":app-ai:packageMsi")
}

// Both editions' timing reports, standard first. Each needs -PperfTarget=<folder>.
tasks.register("perfReport") {
    group = "performance"
    description = "Runs the timing report of both editions, limited to two cores."
    dependsOn(":app-standard:perfReport", ":app-ai:perfReport")
}

// The two timing runs never overlap (the shared lock) and always go standard first.
project(":app-ai").tasks.matching { it.name == "perfReport" }.configureEach { mustRunAfter(":app-standard:perfReport") }
