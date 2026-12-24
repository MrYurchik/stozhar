import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.tasks.Exec
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import java.io.IOException

plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "ua.stozhar.feature.tools"
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }

    defaultConfig {
        minSdk = 28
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
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    debugImplementation(libs.androidx.compose.ui.tooling)

    testImplementation(libs.junit)
}

/**
 * Verifies content/radio/ and emits the validated radio directory JSON into the
 * variant assets (`assets/radio/frequencies.json`) packaged into the APK.
 */
abstract class GenerateRadioAssetsTask : DefaultTask() {
    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val contentDir: DirectoryProperty

    @get:InputFile
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val verifierScript: RegularFileProperty

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @TaskAction
    fun generate() {
        val command = listOf(
            "python3",
            verifierScript.get().asFile.absolutePath,
            "--content-root",
            contentDir.get().asFile.absolutePath,
            "--emit",
            outputDir.get().asFile.absolutePath,
        )
        val process = try {
            ProcessBuilder(command).redirectErrorStream(true).start()
        } catch (error: IOException) {
            throw GradleException("python3 is required to verify the radio directory: ${error.message}", error)
        }
        val log = process.inputStream.bufferedReader().use { it.readText() }
        val exitCode = process.waitFor()
        if (log.isNotBlank()) {
            logger.lifecycle(log.trimEnd())
        }
        if (exitCode != 0) {
            throw GradleException("Radio directory verification failed (exit code $exitCode)")
        }
    }
}

androidComponents {
    onVariants { variant ->
        val generateTask = tasks.register<GenerateRadioAssetsTask>(
            "generateRadioAssets${variant.name.replaceFirstChar { it.uppercase() }}",
        ) {
            contentDir.set(rootProject.layout.projectDirectory.dir("content/radio"))
            verifierScript.set(rootProject.layout.projectDirectory.file("content/radio/tools/verify_radio.py"))
            outputDir.set(layout.buildDirectory.dir("generated/radioAssets/${variant.name}"))
        }
        variant.sources.assets?.addGeneratedSourceDirectory(
            generateTask,
            GenerateRadioAssetsTask::outputDir,
        )
    }
}

tasks.register<Exec>("verifyRadio") {
    group = "verification"
    description = "Verifies the regional radio frequency directory content."
    val script = rootProject.file("content/radio/tools/verify_radio.py")
    commandLine("python3", script.absolutePath)
}

tasks.matching { it.name == "check" }.configureEach {
    dependsOn("verifyRadio")
}
