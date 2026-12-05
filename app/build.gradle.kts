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
    compileSdk = 35

    defaultConfig {
        applicationId = "com.michelloliveira.controlelg"
        minSdk = 26
        targetSdk = 35
        versionCode = 10006
        versionName = "1.0.6"
        buildConfigField("String", "YT_API_KEY", "\"$ytApiKey\"")
    }

    signingConfigs {
        create("release") {
            // assina o release com a chave de debug: permite atualizar por cima
            // do app já pareado nos celulares, sem perder TV/YouTube vinculados.
            // A chave tem backup em ~/keystores/ (fora de .android, que é
            // apagado sem cerimônia) — sem esse backup, perder o arquivo
            // significa nunca mais poder atualizar os apps instalados.
            storeFile = file(
                listOf(
                    System.getProperty("user.home") + "/keystores/controle-lg-debug.keystore",
                    System.getProperty("user.home") + "/.android/debug.keystore",
                ).first { File(it).exists() },
            )
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("release")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("io.coil-kt:coil-compose:2.7.0")
}
