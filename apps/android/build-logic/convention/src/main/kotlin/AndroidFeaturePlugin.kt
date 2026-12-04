import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.dependencies

/** Módulo de tela: Compose + Hilt + ViewModel + Navigation, dependendo do núcleo. */
class AndroidFeaturePlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply("curriculo.android.library")
        pluginManager.apply("curriculo.android.compose")
        pluginManager.apply("curriculo.hilt")
        pluginManager.apply("org.jetbrains.kotlin.plugin.serialization")
        dependencies {
            add("implementation", project(":core:model"))
            add("implementation", project(":core:data"))
            add("implementation", project(":core:designsystem"))
            add("implementation", catalogo.findLibrary("lifecycle-runtime-compose").get())
            add("implementation", catalogo.findLibrary("lifecycle-viewmodel-compose").get())
            add("implementation", catalogo.findLibrary("navigation-compose").get())
            add("implementation", catalogo.findLibrary("hilt-navigation-compose").get())
            add("implementation", catalogo.findLibrary("hilt-lifecycle-viewmodel-compose").get())
            add("implementation", catalogo.findLibrary("kotlinx-serialization-json").get())
            add("implementation", catalogo.findLibrary("compose-material-icons-extended").get())
        }
    }
}
