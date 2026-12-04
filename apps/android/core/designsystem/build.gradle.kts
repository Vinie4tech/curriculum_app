plugins {
    id("curriculo.android.library")
    id("curriculo.android.compose")
}
dependencies {
    api(project(":core:model"))
    implementation(libs.compose.material.icons.extended)
}
