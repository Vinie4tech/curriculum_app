pluginManagement {
    includeBuild("build-logic")
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
plugins {
    // Resolve e baixa o JDK do daemon (gradle/gradle-daemon-jvm.properties) quando não estiver instalado.
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "curriculo"

include(":app")
include(":core:model")
include(":core:data")
include(":core:render")
include(":core:designsystem")
include(":core:ads")
include(":feature:inicio")
include(":feature:criar")
include(":feature:editor")
include(":feature:previa")
