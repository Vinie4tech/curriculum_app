plugins {
    id("curriculo.android.library")
    id("curriculo.hilt")
    alias(libs.plugins.kotlin.serialization)
}
// A base única (shared/) entra inteira como assets: perfis, presets, editor, i18n e o motor HTML/JS do currículo.
androidComponents {
    onVariants { variante -> variante.sources.assets?.addStaticSourceDirectory(rootDir.resolve("../../shared").canonicalPath) }
}
dependencies {
    api(project(":core:model"))
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.datastore.preferences)
}
