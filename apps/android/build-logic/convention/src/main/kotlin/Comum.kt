import com.android.build.api.dsl.CommonExtension
import org.gradle.api.JavaVersion
import org.gradle.api.Project
import org.gradle.api.artifacts.VersionCatalog
import org.gradle.api.artifacts.VersionCatalogsExtension
import org.gradle.kotlin.dsl.getByType
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.dsl.KotlinAndroidProjectExtension

/** Mesmas decisões de plataforma do Busão: SDK estável mais recente e mínimo 24 (Android 7). */
object Plataforma {
    const val COMPILE_SDK = 37
    const val COMPILE_SDK_MINOR = 2
    const val TARGET_SDK = 37
    const val MIN_SDK = 24
}

internal val Project.catalogo: VersionCatalog get() = extensions.getByType<VersionCatalogsExtension>().named("libs")

internal fun Project.configurarAndroid(ext: CommonExtension) {
    ext.compileSdk { version = release(Plataforma.COMPILE_SDK) { minorApiLevel = Plataforma.COMPILE_SDK_MINOR } }
    ext.defaultConfig.minSdk = Plataforma.MIN_SDK
    ext.compileOptions.apply {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
        // java.time abaixo da API 26.
        isCoreLibraryDesugaringEnabled = true
    }
    dependencies.add("coreLibraryDesugaring", catalogo.findLibrary("desugar-jdk-libs").get())
    ext.testOptions.unitTests.isIncludeAndroidResources = true
    extensions.getByType<KotlinAndroidProjectExtension>().compilerOptions {
        jvmTarget.set(JvmTarget.JVM_21)
        freeCompilerArgs.addAll("-opt-in=kotlin.time.ExperimentalTime")
    }
}
