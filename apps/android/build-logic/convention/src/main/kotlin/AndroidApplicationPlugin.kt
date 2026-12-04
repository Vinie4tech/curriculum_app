import com.android.build.api.dsl.ApplicationExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure

class AndroidApplicationPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply("com.android.application")
        // AGP 9: Kotlin embutido no plugin Android (sem org.jetbrains.kotlin.android).
        extensions.configure<ApplicationExtension> {
            configurarAndroid(this)
            defaultConfig.targetSdk = Plataforma.TARGET_SDK
        }
    }
}
