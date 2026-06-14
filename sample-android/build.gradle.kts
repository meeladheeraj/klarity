// Same Compose-accessor deprecation as :ui — the managed accessors resolve the right
// versions, so we keep them and suppress the harmless warning.
@file:Suppress("DEPRECATION")

import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.application")
    kotlin("android")
    id("org.jetbrains.compose")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.klarity.debugkit.sample"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.klarity.debugkit.sample"
        minSdk = 24
        targetSdk = 35
        versionCode = 1
        versionName = "0.1.0"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildTypes {
        release { isMinifyEnabled = false }
    }
}

kotlin {
    compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
}

dependencies {
    // The toolkit. In a real app you'd swap these for the published coordinates and use
    // debugImplementation(core, interceptor-ktor) / releaseImplementation(core-noop, ...).
    // Here we wire the real modules directly — this sample IS the debugger demo.
    implementation(project(":core"))
    implementation(project(":interceptor-ktor"))
    implementation(project(":ui"))
    implementation(project(":server"))

    // A real Ktor engine so the sample makes genuine network calls.
    implementation("io.ktor:ktor-client-core:3.0.3")
    implementation("io.ktor:ktor-client-okhttp:3.0.3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")

    // Compose UI for the sample screen.
    implementation(compose.runtime)
    implementation(compose.foundation)
    implementation(compose.material3)
    implementation(compose.ui)
    implementation("androidx.activity:activity-compose:1.9.3")
}
