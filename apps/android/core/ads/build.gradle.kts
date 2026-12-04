plugins {
    id("curriculo.android.library")
    id("curriculo.android.compose")
    id("curriculo.hilt")
}
dependencies {
    api(libs.gma.next.gen)
    api(libs.ump)
    implementation(project(":core:data"))
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.lifecycle.runtime.compose)
}
