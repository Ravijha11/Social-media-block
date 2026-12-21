plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// Signing key: हर build एक ही key से sign होना ज़रूरी है, वरना Device Owner वाला app update नहीं होगा।
// CI में key GitHub Secrets से आती है (KAVACH_KEYSTORE_B64 → keystore/kavach.jks)।
fun env(name: String): String? = System.getenv(name)?.takeIf { it.isNotBlank() }
val ksFile = rootProject.file(env("KAVACH_KEYSTORE") ?: "keystore/kavach.jks")
val ksPass = env("KAVACH_STORE_PASS") ?: "kavach-local"
val ksAlias = env("KAVACH_KEY_ALIAS") ?: "kavach"
val ksKeyPass = env("KAVACH_KEY_PASS") ?: ksPass

android {
    namespace = "com.mukul.kavach"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.mukul.kavach"
        minSdk = 29
        targetSdk = 35
        versionCode = (System.getenv("GITHUB_RUN_NUMBER") ?: "1").toInt()
        versionName = "1.0.${System.getenv("GITHUB_RUN_NUMBER") ?: "0"}"
    }

    signingConfigs {
        create("kavach") {
            storeFile = ksFile
            storePassword = ksPass
            keyAlias = ksAlias
            keyPassword = ksKeyPass
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = if (ksFile.exists()) signingConfigs.getByName("kavach") else signingConfigs.getByName("debug")
        }
        debug {
            if (ksFile.exists()) signingConfig = signingConfigs.getByName("kavach")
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
    }
    lint {
        abortOnError = false
        checkReleaseBuilds = false
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")
}
