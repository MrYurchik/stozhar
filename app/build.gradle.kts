import java.io.File
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

// Owner (alpha) signing material lives outside the repository in a properties
// file. Debug and check builds never require it; assembleAlpha does.
val signingPropertiesFile = file(
    providers.environmentVariable("STOZHAR_SIGNING_PROPERTIES").orNull
        ?: "${System.getProperty("user.home")}/.stozhar-signing/keystore.properties",
)
val signingProperties = Properties().apply {
    if (signingPropertiesFile.isFile) {
        signingPropertiesFile.inputStream().use { load(it) }
    }
}

fun signingValue(key: String): String? = signingProperties.getProperty(key)?.takeIf { it.isNotBlank() }

val alphaStoreFile: File? = signingValue("storeFile")?.let { configuredPath ->
    val candidate = File(configuredPath)
    if (candidate.isAbsolute) candidate else File(signingPropertiesFile.parentFile, configuredPath)
}
val hasAlphaSigning = alphaStoreFile?.isFile == true &&
    signingValue("storePassword") != null &&
    signingValue("keyAlias") != null &&
    signingValue("keyPassword") != null

val stozharVersionName = providers.gradleProperty("stozhar.versionName").orNull?.takeIf { it.isNotBlank() } ?: "0.1.0"
val stozharVersionCodeOverride = providers.gradleProperty("stozhar.versionCode").orNull
val stozharVersionCode = if (stozharVersionCodeOverride == null) {
    1
} else {
    stozharVersionCodeOverride.toIntOrNull()?.also { code ->
        require(code > 0) { "stozhar.versionCode must be a positive integer, got '$stozharVersionCodeOverride'" }
    } ?: error("stozhar.versionCode must be a positive integer, got '$stozharVersionCodeOverride'")
}

android {
    namespace = "ua.stozhar.app"
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }

    defaultConfig {
        applicationId = "ua.stozhar.app"
        minSdk = 28
        targetSdk = 36
        versionCode = stozharVersionCode
        versionName = stozharVersionName

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        create("alpha") {
            if (hasAlphaSigning) {
                storeFile = alphaStoreFile
                storePassword = signingValue("storePassword")
                keyAlias = signingValue("keyAlias")
                keyPassword = signingValue("keyPassword")
                storeType = signingValue("storeType") ?: "PKCS12"
            }
        }
    }

    buildTypes {
        debug {
            // Debug builds install alongside the alpha/release app on the same device.
            applicationIdSuffix = ".dev"
        }
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
        create("alpha") {
            // Owner builds use their own application id so they install next to
            // debug builds and keep data across upgrades signed with the same key.
            applicationIdSuffix = ".alpha"
            isDebuggable = false
            isJniDebuggable = false
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig = signingConfigs.getByName("alpha")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            // Library modules only define debug and release build types.
            matchingFallbacks += listOf("release")
            // arm64-v8a is the owner-device ABI; x86_64 is kept for emulator verification.
            ndk {
                abiFilters += listOf("arm64-v8a", "x86_64")
            }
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

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(project(":core:model"))
    implementation(project(":core:ui"))
    implementation(project(":core:database"))
    implementation(project(":feature:guides"))
    implementation(project(":feature:library"))
    implementation(project(":feature:map"))
    implementation(project(":feature:packs"))
    implementation(project(":feature:tools"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    debugImplementation(libs.androidx.compose.ui.tooling)

    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.androidx.hilt.navigation.compose)

    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
