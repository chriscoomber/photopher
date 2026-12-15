import photopher.build.CheckProjectLicenceTask

// Root project: the project's own licence must stay the MIT licence.
plugins {
    id("lifecycle-base")
}

val checkProjectLicence = tasks.register<CheckProjectLicenceTask>("checkProjectLicence") {
    licenceFile.set(layout.projectDirectory.file("LICENSE"))
}
tasks.named("check") { dependsOn(checkProjectLicence) }
