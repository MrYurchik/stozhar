plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "ua.stozhar.benchmark.llm"
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }

    defaultConfig {
        applicationId = "ua.stozhar.benchmark.llm"
        minSdk = 28
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0-cp1"

        ndk {
            // arm64-v8a is the owner-device ABI; x86_64 is kept for emulator verification.
            abiFilters += listOf("arm64-v8a", "x86_64")
        }
    }

    buildTypes {
        debug {
            isMinifyEnabled = false
        }
        release {
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(project(":core:llm"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.kotlinx.coroutines.android)
}
