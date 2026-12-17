import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.io.FileInputStream
import java.util.Properties

// Load signing credentials from keystore.properties (kept out of version control).
// Absent file => release stays unsigned, but debug builds keep working.
val keystorePropertiesFile = rootProject.file("keystore.properties")
val keystoreProperties = Properties().apply {
    if (keystorePropertiesFile.exists()) {
        FileInputStream(keystorePropertiesFile).use { load(it) }
    }
}

plugins {
    // AGP 9 has built-in Kotlin support: no separate kotlin-android plugin needed.
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    id("com.google.devtools.ksp")
}

android {
    namespace = "com.nagutos.nyaaandroid"
    compileSdk {
        version = release(36)
    }

    defaultConfig {
        applicationId = "com.nagutos.nyaaandroid"
        minSdk = 24
        targetSdk = 36
        versionCode = 3
        versionName = "1.1.1"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        create("release") {
            // Only populated when keystore.properties exists, so cloning the repo
            // without secrets still configures (debug builds are unaffected).
            if (keystorePropertiesFile.exists()) {
                storeFile = rootProject.file(keystoreProperties["storeFile"] as String)
                storePassword = keystoreProperties["storePassword"] as String
                keyAlias = keystoreProperties["keyAlias"] as String
                keyPassword = keystoreProperties["keyPassword"] as String
            }
        }
    }

    buildTypes {
        release {
            // The libraries ship their own R8 keep rules (Retrofit, Room, Coil...).
            isMinifyEnabled = true
            isShrinkResources = true
            // Left unset without a keystore, so the release APK is built unsigned.
            if (keystorePropertiesFile.exists()) {
                signingConfig = signingConfigs.getByName("release")
            }
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
    }
}

// AGP 9 replaces the old kotlinOptions block with the Kotlin compilerOptions DSL.
kotlin {
    compilerOptions {
        jvmTarget = JvmTarget.JVM_17
    }
}

// Export the Room schema so migrations can be validated against it at build time.
ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

val roomVersion = "2.7.2"

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.runtime)
    testImplementation(libs.junit)
    // android.jar only stubs org.json: unit tests need the real one.
    testImplementation("org.json:json:20250517")
    // View model tests: an Android runtime on the JVM, and control over coroutine timing.
    testImplementation("org.robolectric:robolectric:4.18.1")
    testImplementation("androidx.test:core:1.7.0")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.9.0")
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    implementation("androidx.datastore:datastore-preferences:1.2.1")
    // Periodic check of saved searches for new releases.
    implementation("androidx.work:work-runtime-ktx:2.12.0")
    // --- Navigation ---
    implementation("androidx.navigation:navigation-compose:2.9.8")
    // --- Network (Retrofit) ---
    implementation("com.squareup.retrofit2:retrofit:3.0.0")
    // --- Parsing HTML (Jsoup) ---
    implementation("org.jsoup:jsoup:1.22.2")
    // --- Images (Coil) ---
    implementation("io.coil-kt:coil-compose:2.7.0")
    // Zoomable full-screen image viewer (pinch/pan/double-tap + sub-sampling for large images).
    // 0.15.1 is the last Coil-2 release; 0.16.0+ requires Coil 3 (incompatible with Markwon's coil plugin).
    implementation("me.saket.telephoto:zoomable-image-coil:0.15.1")
    implementation("androidx.compose.material:material-icons-extended")
    // --- Markdown ---
    implementation("io.noties.markwon:core:4.6.2")
    implementation("io.noties.markwon:ext-strikethrough:4.6.2")
    implementation("io.noties.markwon:ext-tables:4.6.2")
    implementation("io.noties.markwon:html:4.6.2")
    implementation("io.noties.markwon:image-coil:4.6.2")
    implementation("io.noties.markwon:linkify:4.6.2")
    // --- ROOM ---
    implementation("androidx.room:room-runtime:$roomVersion")
    implementation("androidx.room:room-ktx:$roomVersion")
    ksp("androidx.room:room-compiler:$roomVersion")
}