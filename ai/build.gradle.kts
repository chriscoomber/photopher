// C-ClipModel and C-Embedder: the CLIP image encoder on ONNX Runtime. Only the AI edition uses this module.
plugins { id("photopher.kotlin-jvm") }

dependencies {
    implementation(project(":core"))
    implementation(libs.onnxruntime)
    implementation(libs.coroutines.core)
}

// The integration tests load ONNX Runtime from the prepared natives folder and open the verified cached model.
val prepareModel = rootProject.tasks.named<photopher.build.VerifyModelTask>("prepareModel")
tasks.named<Test>("integrationTest") {
    dependsOn(":prepareNativesAi", prepareModel)
    systemProperty("onnxruntime.native.path", rootProject.layout.buildDirectory.dir("natives/ai").get().asFile.absolutePath)
    systemProperty("photopher.modelFile", prepareModel.flatMap { it.modelFile }.get().asFile.absolutePath)
}
