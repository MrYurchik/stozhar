import java.io.File
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
}

// Owner signing material lives outside the repository in a properties file.
// Debug and check builds never require it; CP-1 signed release builds use it.
val signingPropertiesFile =
    file(
        providers.environmentVariable("STOZHAR_SIGNING_PROPERTIES").orNull
            ?: "${System.getProperty("user.home")}/.stozhar-signing/keystore.properties",
    )
val signingProperties =
    Properties().apply {
        if (signingPropertiesFile.isFile) {
            signingPropertiesFile.inputStream().use { load(it) }
        }
    }

fun signingValue(key: String): String? = signingProperties.getProperty(key)?.takeIf { it.isNotBlank() }

val ownerStoreFile: File? =
    signingValue("storeFile")?.let { configuredPath ->
        val candidate = File(configuredPath)
        if (candidate.isAbsolute) candidate else File(signingPropertiesFile.parentFile, configuredPath)
    }
val hasOwnerSigning =
    ownerStoreFile?.isFile == true &&
        signingValue("storePassword") != null &&
        signingValue("keyAlias") != null &&
        signingValue("keyPassword") != null

val stozharVersionName =
    providers.gradleProperty("stozhar.versionName").orNull?.takeIf { it.isNotBlank() } ?: "0.1.0-cp1"
val stozharVersionCodeOverride = providers.gradleProperty("stozhar.versionCode").orNull
val stozharVersionCode =
    if (stozharVersionCodeOverride == null) {
        1
    } else {
        stozharVersionCodeOverride.toIntOrNull()?.also { code ->
            require(code > 0) { "stozhar.versionCode must be a positive integer, got '$stozharVersionCodeOverride'" }
        } ?: error("stozhar.versionCode must be a positive integer, got '$stozharVersionCodeOverride'")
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
        versionCode = stozharVersionCode
        versionName = stozharVersionName

        ndk {
            // arm64-v8a is the owner-device ABI; x86_64 is kept for emulator verification.
            abiFilters += listOf("arm64-v8a", "x86_64")
        }
    }

    signingConfigs {
        create("owner") {
            if (hasOwnerSigning) {
                storeFile = ownerStoreFile
                storePassword = signingValue("storePassword")
                keyAlias = signingValue("keyAlias")
                keyPassword = signingValue("keyPassword")
                storeType = signingValue("storeType") ?: "PKCS12"
            }
        }
    }

    buildTypes {
        debug {
            isMinifyEnabled = false
        }
        release {
            isDebuggable = false
            isJniDebuggable = false
            isMinifyEnabled = false
            if (hasOwnerSigning) {
                signingConfig = signingConfigs.getByName("owner")
            }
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
