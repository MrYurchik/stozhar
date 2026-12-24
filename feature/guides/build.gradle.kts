import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Exec
import org.gradle.api.tasks.Input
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
    namespace = "ua.stozhar.feature.guides"
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }

    defaultConfig {
        minSdk = 28
    }

    buildTypes {
        getByName("debug")
        getByName("release")
        // Alpha builds hide unverified guides; APP-007 adds the matching app build type.
        // Fallbacks keep modules that do not declare an alpha build type resolvable.
        create("alpha") {
            matchingFallbacks += listOf("release", "debug")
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
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.material3)

    testImplementation(libs.junit)
}

/**
 * Verifies content/guides/ and generates the in-APK guide assets for one variant.
 *
 * Modes: debug emits every guide, alpha emits only source_verified guides (hiding
 * unverified ones), release fails unless every guide is source_verified and emits all.
 */
abstract class GenerateGuideAssetsTask : DefaultTask() {
    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val guidesDir: DirectoryProperty

    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val originalsDir: DirectoryProperty

    @get:InputFile
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val verifierScript: RegularFileProperty

    @get:Input
    abstract val mode: Property<String>

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @TaskAction
    fun generate() {
        val guidesRoot = guidesDir.get().asFile.parentFile
        val command = listOf(
            "python3",
            verifierScript.get().asFile.absolutePath,
            "--guides-root",
            guidesRoot.absolutePath,
            "--mode",
            mode.get(),
            "--emit",
            outputDir.get().asFile.absolutePath,
        )
        val process = try {
            ProcessBuilder(command).redirectErrorStream(true).start()
        } catch (error: IOException) {
            throw GradleException("python3 is required to verify guides: ${error.message}", error)
        }
        val log = process.inputStream.bufferedReader().use { it.readText() }
        val exitCode = process.waitFor()
        if (log.isNotBlank()) {
            logger.lifecycle(log.trimEnd())
        }
        if (exitCode != 0) {
            throw GradleException("Guide verification failed (mode=${mode.get()}, exit code $exitCode)")
        }
    }
}

androidComponents {
    onVariants { variant ->
        val mode = when (variant.buildType) {
            "release" -> "release"
            "alpha" -> "alpha"
            else -> "debug"
        }
        val generateTask = tasks.register<GenerateGuideAssetsTask>(
            "generateGuideAssets${variant.name.replaceFirstChar { it.uppercase() }}",
        ) {
            guidesDir.set(rootProject.layout.projectDirectory.dir("content/guides/guides"))
            originalsDir.set(rootProject.layout.projectDirectory.dir("content/guides/originals"))
            verifierScript.set(rootProject.layout.projectDirectory.file("content/guides/tools/verify_guides.py"))
            this.mode.set(mode)
            outputDir.set(layout.buildDirectory.dir("generated/guideAssets/${variant.name}"))
        }
        variant.sources.assets?.addGeneratedSourceDirectory(
            generateTask,
            GenerateGuideAssetsTask::outputDir,
        )
    }
}

tasks.register<Exec>("verifyGuides") {
    group = "verification"
    description = "Verifies guide frontmatter, stored originals and verbatim text."
    val script = rootProject.file("content/guides/tools/verify_guides.py")
    commandLine("python3", script.absolutePath, "--mode", "ci")
}

tasks.matching { it.name == "check" }.configureEach {
    dependsOn("verifyGuides")
}
