plugins {
    id("photopher.kotlin-jvm")
    id("app.cash.sqldelight")
}

dependencies {
    api(project(":core"))
    implementation(libs.sqldelight.sqlite.driver)
    implementation(libs.sqlite.jdbc)
    implementation(libs.coroutines.core)
    implementation(libs.serialization.json)
}

sqldelight {
    databases {
        create("CatalogDatabase") {
            packageName.set("photopher.data.catalog.db")
            srcDirs("src/main/sqldelight/catalog")
            dialect(libs.sqldelight.sqlite338.dialect)
        }
        create("PreviewDatabase") {
            packageName.set("photopher.data.previews.db")
            srcDirs("src/main/sqldelight/previews")
            dialect(libs.sqldelight.sqlite338.dialect)
        }
    }
}
