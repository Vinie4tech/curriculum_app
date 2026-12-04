import com.android.build.api.dsl.ApplicationExtension
import com.android.build.api.dsl.CommonExtension
import com.android.build.api.dsl.LibraryExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.dependencies

class AndroidComposePlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply("org.jetbrains.kotlin.plugin.compose")
        val android = (extensions.findByType(ApplicationExtension::class.java) ?: extensions.getByType(LibraryExtension::class.java)) as CommonExtension
        android.buildFeatures.compose = true
        dependencies {
            val bom = catalogo.findLibrary("compose-bom").get()
            add("implementation", platform(bom))
            add("testImplementation", platform(bom))
            add("implementation", catalogo.findLibrary("compose-ui").get())
            add("implementation", catalogo.findLibrary("compose-material3").get())
            add("implementation", catalogo.findLibrary("compose-ui-tooling-preview").get())
            add("debugImplementation", catalogo.findLibrary("compose-ui-tooling").get())
            add("debugImplementation", catalogo.findLibrary("compose-ui-test-manifest").get())
            add("testImplementation", catalogo.findLibrary("compose-ui-test-junit4").get())
        }
    }
}
