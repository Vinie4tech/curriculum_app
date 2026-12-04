plugins {
    id("curriculo.android.library")
    id("curriculo.android.compose")
}
dependencies {
    implementation(project(":core:data"))
    implementation(libs.androidx.webkit)
    implementation(libs.kotlinx.coroutines.android)
}
