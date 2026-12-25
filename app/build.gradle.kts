plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// chave da YouTube Data API vem do local.properties (fora do git)
import java.io.File
import java.util.Properties

val localProps = Properties().apply {
    val f = rootProject.file("local.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}
val ytApiKey: String = localProps.getProperty("YT_API_KEY", "")

android {
    namespace = "com.michelloliveira.controlelg"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.michelloliveira.controlelg"
        minSdk = 26
        targetSdk = 35
        versionCode = 10013
        versionName = "1.0.13"
        buildConfigField("String", "YT_API_KEY", "\"$ytApiKey\"")
    }

    signingConfigs {
        create("release") {
            // chave de release própria; caminho e senhas ficam no local.properties
            // (fora do git). FAÇA BACKUP de ~/keystores/controle-lg-release.jks e
            // das senhas: sem eles nunca mais será possível atualizar os apps
            // já instalados nos celulares.
            val storePath = localProps.getProperty("RELEASE_STORE_FILE")
            if (storePath != null && File(storePath).exists()) {
                storeFile = File(storePath)
                storePassword = localProps.getProperty("RELEASE_STORE_PASSWORD")
                keyAlias = localProps.getProperty("RELEASE_KEY_ALIAS")
                keyPassword = localProps.getProperty("RELEASE_KEY_PASSWORD")
            }
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("release")
        }
    }
    // APK com nome claro (controle-lg-1.0.9.apk) em vez de app-release.apk / app-debug.apk
    applicationVariants.all {
        val v = this
        v.outputs.all {
            (this as com.android.build.gradle.internal.api.BaseVariantOutputImpl).outputFileName =
                if (v.buildType.name == "release") "controle-lg-${v.versionName}.apk"
                else "controle-lg-${v.versionName}-${v.buildType.name}.apk"
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    lint {
        // esta checagem trava o lint com o Kotlin atual (bug dela); o app não usa LiveData
        disable += "NullSafeMutableLiveData"
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2025.09.00")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3:1.5.0-alpha17")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("io.coil-kt:coil-compose:2.7.0")
    testImplementation("junit:junit:4.13.2")
}
