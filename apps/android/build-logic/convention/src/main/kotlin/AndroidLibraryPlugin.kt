import com.android.build.api.dsl.LibraryExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.dependencies

class AndroidLibraryPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply("com.android.library")
        // AGP 9: Kotlin embutido no plugin Android (sem org.jetbrains.kotlin.android).
        extensions.configure<LibraryExtension> {
            configurarAndroid(this)
            namespace = "com.vinie.curriculo." + path.removePrefix(":").replace(':', '.').replace('-', '_')
            defaultConfig.consumerProguardFiles("consumer-rules.pro")
        }
        // Gradle 9 falha quando há fontes de teste geradas (Hilt/Roborazzi) e nenhum teste no módulo.
        tasks.withType(org.gradle.api.tasks.testing.Test::class.java).configureEach { failOnNoDiscoveredTests.set(false) }
        dependencies {
            add("testImplementation", catalogo.findLibrary("junit").get())
            add("testImplementation", catalogo.findLibrary("kotlinx-coroutines-test").get())
        }
    }
}
