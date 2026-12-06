import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

// and-001 (NET-03): local.properties is git-ignored. It may hold a debug-only token
// (fightec.debugToken) created with backend/scripts/create_test_user.py.
val localProperties = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}

fun String.asBuildConfigString() = "\"" + replace("\\", "\\\\").replace("\"", "\\\"") + "\""

android {
    namespace = "com.example.fightec"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.example.fightec"
        minSdk = 24
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // Neither value is a secret (and-001 §6).
        buildConfigField("String", "BASE_URL", "https://fightec-api.onrender.com/".asBuildConfigString())
        buildConfigField(
            "String",
            "WEB_CLIENT_ID",
            (project.findProperty("fightec.webClientId") as String? ?: "").asBuildConfigString()
        )
    }

    // ops-005 (KEY-02): every machine and the CI sign debug builds with the same project key,
    // so one SHA-1 registered in Google Cloud works everywhere. Debug-only: no secret, never
    // for a store release (KEY-04).
    signingConfigs {
        getByName("debug") {
            storeFile = file("fightec-debug.keystore")
            storePassword = "android"
            keyAlias = "fightec"
            keyPassword = "android"
        }
    }

    buildTypes {
        debug {
            buildConfigField(
                "String",
                "DEBUG_TOKEN",
                (localProperties.getProperty("fightec.debugToken") ?: "").asBuildConfigString()
            )
        }
        release {
            buildConfigField("String", "DEBUG_TOKEN", "".asBuildConfigString())
            optimization {
                enable = false
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
        // java.time on minSdk 24 (and-001 §4, used by and-003 to show dates).
        isCoreLibraryDesugaringEnabled = true
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)

    // Network (and-001)
    implementation(libs.retrofit)
    implementation(libs.retrofit.converter.gson)
    implementation(libs.okhttp)
    implementation(libs.okhttp.logging.interceptor)
    implementation(libs.androidx.datastore.preferences)

    // Offline cache (and-004)
    implementation(libs.androidx.room3.runtime)
    implementation(libs.androidx.sqlite.framework)
    ksp(libs.androidx.room3.compiler)

    // Google Sign-In (ops-001)
    implementation(libs.androidx.credentials)
    implementation(libs.androidx.credentials.play.services.auth)
    implementation(libs.googleid)

    coreLibraryDesugaring(libs.desugar.jdk.libs)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
