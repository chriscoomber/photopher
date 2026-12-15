plugins {
    id("photopher.kotlin-jvm")
    id("photopher.compose")
}

dependencies {
    implementation(project(":core"))
    implementation(project(":services"))
    implementation(libs.compose.runtime)
    implementation(libs.compose.foundation)
    implementation(libs.compose.components.resources)
}

compose.resources {
    publicResClass = true
    packageOfResClass = "photopher.ui.strings"
}
