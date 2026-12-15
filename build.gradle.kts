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
