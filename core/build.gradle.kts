plugins {
    id("photopher.kotlin-jvm")
    // Only for the settings class: the file format itself belongs to the data module.
    kotlin("plugin.serialization")
}

dependencies {
    api(libs.coroutines.core)
    api(libs.serialization.core)
}
