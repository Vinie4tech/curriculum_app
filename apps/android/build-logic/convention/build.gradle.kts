plugins { `kotlin-dsl` }

dependencies {
    compileOnly(libs.android.gradle.plugin)
    compileOnly(libs.kotlin.gradle.plugin)
    compileOnly(libs.compose.gradle.plugin)
    compileOnly(libs.ksp.gradle.plugin)
}

gradlePlugin {
    plugins {
        register("androidApplication") { id = "curriculo.android.application"; implementationClass = "AndroidApplicationPlugin" }
        register("androidLibrary") { id = "curriculo.android.library"; implementationClass = "AndroidLibraryPlugin" }
        register("androidCompose") { id = "curriculo.android.compose"; implementationClass = "AndroidComposePlugin" }
        register("androidFeature") { id = "curriculo.android.feature"; implementationClass = "AndroidFeaturePlugin" }
        register("hilt") { id = "curriculo.hilt"; implementationClass = "HiltPlugin" }
    }
}
