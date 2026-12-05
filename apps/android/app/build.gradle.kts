import groovy.json.JsonSlurper

plugins {
    id("curriculo.android.application")
    id("curriculo.android.compose")
    id("curriculo.hilt")
    alias(libs.plugins.kotlin.serialization)
    // Firebase nativo (Analytics + Crashlytics). Sem google-services.json o app compila sem Firebase, só com aviso.
    alias(libs.plugins.google.services)
    alias(libs.plugins.firebase.crashlytics)
}

googleServices { missingGoogleServicesStrategy = com.google.gms.googleservices.GoogleServicesPlugin.MissingGoogleServicesStrategy.WARN }

/** config/app.json: fonte única de IDs (lojas e AdMob), lida também pelo iOS e pelo fastlane. */
@Suppress("UNCHECKED_CAST")
// Lido por providers.fileContents: o cache de configuração do Gradle passa a invalidar quando o arquivo muda.
val config = JsonSlurper().parseText(providers.fileContents(rootProject.layout.projectDirectory.file("../../config/app.json")).asText.get()) as Map<String, Any>
@Suppress("UNCHECKED_CAST")
val cfgAndroid = config["android"] as Map<String, Any>
@Suppress("UNCHECKED_CAST")
val admob = cfgAndroid["admob"] as Map<String, String>

// IDs oficiais de teste do Google (https://developers.google.com/admob/android/test-ads).
val TESTE_APP_ID = "ca-app-pub-3940256099942544~3347511713"
val TESTE_BANNER = "ca-app-pub-3940256099942544/9214589741"
val TESTE_INTERSTICIAL = "ca-app-pub-3940256099942544/1033173712"
val TESTE_NATIVO = "ca-app-pub-3940256099942544/2247696110"
val TESTE_APP_OPEN = "ca-app-pub-3940256099942544/9257395921"
val TESTE_PREMIADO = "ca-app-pub-3940256099942544/5354046379"

// O mapping do R8 só sobe para o Crashlytics nos builds de loja (-Pcurriculo.release=true).
val buildDeLoja = (findProperty("curriculo.release") as String?) == "true"

android {
    namespace = "com.vinie.curriculo.app"
    defaultConfig {
        applicationId = cfgAndroid["applicationId"] as String
        versionCode = (config["build"] as Number).toInt()
        versionName = config["versao"] as String
        // Só os idiomas que o app traduz entram no APK (as bibliotecas trazem dezenas).
        androidResources.localeFilters += listOf("en", "pt-rBR", "pt-rPT", "es", "fr", "de", "it", "nl", "pl", "ro", "ru", "uk", "tr", "ar", "hi", "in", "vi", "th", "ja", "ko", "zh-rCN")
        manifestPlaceholders["admobAppId"] = admob["appId"]!!
        buildConfigField("String", "AD_APP_ID", "\"${admob["appId"]}\"")
        buildConfigField("String", "AD_BANNER", "\"${admob["banner"]}\"")
        buildConfigField("String", "AD_INTERSTITIAL", "\"${admob["intersticial"]}\"")
        buildConfigField("String", "AD_NATIVE", "\"${admob["nativo"]}\"")
        buildConfigField("String", "AD_APP_OPEN", "\"${admob["appOpen"].orEmpty()}\"")
        buildConfigField("String", "AD_REWARDED_INTERSTITIAL", "\"${admob["intersticialPremiado"].orEmpty()}\"")
        buildConfigField("boolean", "SEM_ANUNCIOS", "false")
    }
    signingConfigs {
        // Mesma keystore do app publicado (upload key). Sem KEYSTORE_PASSWORD o release fica sem assinatura (build local).
        val senha = System.getenv("KEYSTORE_PASSWORD")
        val keystore = File(System.getenv("CURRICULO_KEYSTORE") ?: "${System.getProperty("user.home")}/.keystore/keystore.jks")
        if (senha != null && keystore.isFile) create("loja") {
            storeFile = keystore
            storePassword = senha
            keyAlias = System.getenv("CURRICULO_KEY_ALIAS") ?: "upload"
            keyPassword = System.getenv("KEY_PASSWORD") ?: senha
        }
    }
    buildTypes {
        debug {
            // Instala ao lado do app da loja; nunca usa unidades reais.
            applicationIdSuffix = ".debug"
            manifestPlaceholders["admobAppId"] = TESTE_APP_ID
            buildConfigField("String", "AD_APP_ID", "\"$TESTE_APP_ID\"")
            buildConfigField("String", "AD_BANNER", "\"$TESTE_BANNER\"")
            buildConfigField("String", "AD_INTERSTITIAL", "\"$TESTE_INTERSTICIAL\"")
            buildConfigField("String", "AD_NATIVE", "\"${if (admob["nativo"].isNullOrEmpty()) "" else TESTE_NATIVO}\"")
            buildConfigField("String", "AD_APP_OPEN", "\"${if (admob["appOpen"].isNullOrEmpty()) "" else TESTE_APP_OPEN}\"")
            buildConfigField("String", "AD_REWARDED_INTERSTITIAL", "\"${if (admob["intersticialPremiado"].isNullOrEmpty()) "" else TESTE_PREMIADO}\"")
            // Capturas das lojas sem anúncios: -Pcurriculo.semAnuncios=true
            buildConfigField("boolean", "SEM_ANUNCIOS", (findProperty("curriculo.semAnuncios") == "true").toString())
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            ndk { debugSymbolLevel = "FULL" }
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfigs.findByName("loja")?.let { signingConfig = it }
            configure<com.google.firebase.crashlytics.buildtools.gradle.CrashlyticsExtension> { mappingFileUploadEnabled = buildDeLoja }
        }
    }
    buildFeatures { buildConfig = true }
    bundle {
        // O idioma do app pode ser trocado dentro dele: todos os idiomas ficam no AAB.
        language { enableSplit = false }
        density { enableSplit = true }
    }
}

dependencies {
    implementation(project(":core:model"))
    implementation(project(":core:data"))
    implementation(project(":core:designsystem"))
    implementation(project(":core:ads"))
    implementation(project(":feature:inicio"))
    implementation(project(":feature:criar"))
    implementation(project(":feature:editor"))
    implementation(project(":feature:previa"))
    implementation(libs.activity.compose)
    implementation(libs.splashscreen)
    implementation(libs.material)
    implementation(libs.appcompat)
    implementation(libs.navigation.compose)
    implementation(libs.hilt.navigation.compose)
    implementation(libs.lifecycle.runtime.compose)
    implementation(libs.lifecycle.process)
    implementation(libs.compose.material.icons.extended)
    implementation(libs.kotlinx.serialization.json)
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.analytics)
    implementation(libs.firebase.crashlytics)
}
