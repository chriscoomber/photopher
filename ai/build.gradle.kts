// Build file only for now: the CLIP model wrapper comes with the AI part.
plugins { id("photopher.kotlin-jvm") }

dependencies {
    implementation(project(":core"))
    implementation(libs.onnxruntime)
    implementation(libs.coroutines.core)
}
