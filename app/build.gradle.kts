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
    namespace = "com.ravi.kavach"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.ravi.kavach"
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
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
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
    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            all { it.systemProperty("roborazzi.test.record", "true") }
        }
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
    implementation("androidx.compose.material:material-icons-extended")
    // Compose के baseline profiles install करता है → तेज़ startup, smooth scrolling
    implementation("androidx.profileinstaller:profileinstaller:1.4.1")

    // UI screenshots on the JVM (Robolectric + Roborazzi) — सिर्फ design जाँचने के लिए
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.14.1")
    testImplementation("io.github.takahirom.roborazzi:roborazzi:1.32.2")
    testImplementation("io.github.takahirom.roborazzi:roborazzi-compose:1.32.2")
    testImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
