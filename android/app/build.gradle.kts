import java.io.File
import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

val keystorePath: String? = System.getenv("WARPCORD_KEYSTORE")
val keystorePassword: String? = System.getenv("WARPCORD_KEYSTORE_PASSWORD")
val keyAliasName: String = System.getenv("WARPCORD_KEY_ALIAS") ?: "warpcord"
val keyPasswordValue: String? = System.getenv("WARPCORD_KEY_PASSWORD") ?: keystorePassword
val hasReleaseKeystore: Boolean = !keystorePath.isNullOrBlank() && File(keystorePath).exists()
// Stable development key committed on purpose: CI artifacts must update in
// place. Replace it through the WARPCORD_KEYSTORE* secrets for a private key.
val devKeystore: File = rootProject.file("keystore/warpcord-dev.jks")
val useDevKeystore: Boolean = !hasReleaseKeystore && devKeystore.exists()

android {
    namespace = "com.edpcmhash.warpcord"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.edpcmhash.warpcord"
        minSdk = 26
        targetSdk = 35
        versionCode = 6
        versionName = "6.4.0"
        ndk {
            // Phones are ARM; shipping x86 libs would double the APK for nothing.
            abiFilters += listOf("arm64-v8a")
        }
    }

    signingConfigs {
        if (hasReleaseKeystore) {
            create("release") {
                storeFile = File(keystorePath!!)
                storePassword = keystorePassword
                keyAlias = keyAliasName
                keyPassword = keyPasswordValue
            }
        }
        if (useDevKeystore) {
            create("devRelease") {
                storeFile = devKeystore
                storePassword = "warpcord-dev"
                keyAlias = "warpcord"
                keyPassword = "warpcord-dev"
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            isShrinkResources = true
            signingConfig = when {
                hasReleaseKeystore -> signingConfigs.getByName("release")
                useDevKeystore -> signingConfigs.getByName("devRelease")
                else -> signingConfigs.getByName("debug")
            }
        }
        debug {
            applicationIdSuffix = ""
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

    packaging {
        resources.excludes += setOf("/META-INF/{AL2.0,LGPL2.1}", "/META-INF/DEPENDENCIES")
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
        unitTests.isIncludeAndroidResources = true
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    androidTestImplementation(composeBom)

    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")

    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")

    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("com.wireguard.android:tunnel:1.0.20230706")
    // sing-box core built with gomobile; supports WARP's reserved field.
    implementation(files("libs/libbox.aar"))

    debugImplementation("androidx.compose.ui:ui-tooling")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
    // Robolectric + Compose test render the real UI on the JVM, so screenshots
    // and layout can be checked without a device.
    testImplementation("org.robolectric:robolectric:4.14.1")
    testImplementation("androidx.test:core-ktx:1.6.1")
    testImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
    testImplementation("androidx.core:core-splashscreen:1.0.1")
    implementation("androidx.core:core-splashscreen:1.0.1")
}
