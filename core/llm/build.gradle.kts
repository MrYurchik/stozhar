import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest

plugins {
    alias(libs.plugins.android.library)
}

// llama.cpp is fetched from its upstream repository at this exact commit.
// Bump all three values together when upgrading the engine.
val llamaCppCommit = "24dd489d89685466e8ada78ad3a1b5819c33beda"
val llamaCppTag = "b13666"
val llamaCppArchiveSha256 = "b811d533a6fff4c976d4e1a67a7f168a78221a6556ea94a2d7c1546b74ac08aa"
val llamaCppArchiveUrl = "https://github.com/ggml-org/llama.cpp/archive/$llamaCppCommit.tar.gz"
val llamaCppDir = layout.buildDirectory.dir("third_party/llama.cpp")
val llamaCppArchiveFile = gradle.gradleUserHomeDir.resolve(
    "caches/stozhar/llama.cpp/llama.cpp-$llamaCppTag-$llamaCppCommit.tar.gz",
)

val prepareLlamaCpp = tasks.register("prepareLlamaCpp") {
    group = "build"
    description = "Downloads, verifies and extracts llama.cpp $llamaCppTag ($llamaCppCommit)"

    val outputDir = llamaCppDir.get().asFile
    val archiveFile = llamaCppArchiveFile
    val archiveUrl = llamaCppArchiveUrl
    val expectedSha256 = llamaCppArchiveSha256
    val commit = llamaCppCommit
    val stampFile = File(outputDir, ".stamp")

    inputs.property("llamaCppCommit", commit)
    inputs.property("llamaCppArchiveSha256", expectedSha256)
    outputs.dir(outputDir)
    outputs.upToDateWhen { stampFile.isFile && stampFile.readText() == "$commit $expectedSha256" }

    doLast {
        if (!archiveFile.isFile || archiveFile.sha256() != expectedSha256) {
            archiveFile.parentFile.mkdirs()
            // Download into a private temp file and publish it with an atomic
            // rename: concurrent Gradle daemons share this cache and must
            // never observe a partially written archive.
            val tempPath = Files.createTempFile(
                archiveFile.parentFile.toPath(),
                "${archiveFile.name}.",
                ".part",
            )
            val tempFile = tempPath.toFile()
            try {
                val client = HttpClient
                    .newBuilder()
                    .followRedirects(HttpClient.Redirect.NORMAL)
                    .build()
                val request = HttpRequest.newBuilder(URI(archiveUrl)).GET().build()
                val response = client.send(request, HttpResponse.BodyHandlers.ofFile(tempFile.toPath()))
                check(response.statusCode() == 200) {
                    "Failed to download llama.cpp archive: HTTP ${response.statusCode()}"
                }
                val downloadedSha256 = tempFile.sha256()
                check(downloadedSha256 == expectedSha256) {
                    "llama.cpp archive checksum mismatch: expected $expectedSha256, got $downloadedSha256"
                }
                Files.move(
                    tempFile.toPath(),
                    archiveFile.toPath(),
                    StandardCopyOption.ATOMIC_MOVE,
                    StandardCopyOption.REPLACE_EXISTING,
                )
            } finally {
                tempFile.delete()
            }
        }
        val actualSha256 = archiveFile.sha256()
        check(actualSha256 == expectedSha256) {
            "llama.cpp archive checksum mismatch: expected $expectedSha256, got $actualSha256"
        }

        val extractDir = File(outputDir.parentFile, "llama-cpp-extract").apply {
            deleteRecursively()
            mkdirs()
        }
        copy {
            from(tarTree(resources.gzip(archiveFile)))
            into(extractDir)
        }
        val rootDir = extractDir.listFiles()?.firstOrNull { it.isDirectory }
            ?: error("llama.cpp archive does not contain a root directory")
        outputDir.deleteRecursively()
        rootDir.copyRecursively(outputDir, overwrite = true)
        extractDir.deleteRecursively()
        stampFile.writeText("$commit $expectedSha256")
    }
}

// Every task that configures or builds the native code needs the pinned
// llama.cpp sources in place first.
tasks.configureEach {
    if (name.startsWith("configureCMake") ||
        name.startsWith("buildCMake") ||
        name.startsWith("externalNativeBuild") ||
        name.startsWith("generateJsonModel")
    ) {
        dependsOn(prepareLlamaCpp)
    }
}

fun File.sha256(): String {
    val digest = MessageDigest.getInstance("SHA-256")
    inputStream().use { input ->
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            digest.update(buffer, 0, read)
        }
    }
    return digest.digest().joinToString("") { "%02x".format(it) }
}

android {
    namespace = "ua.stozhar.core.llm"
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }
    ndkVersion = "30.0.16248370"

    defaultConfig {
        minSdk = 28

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        ndk {
            // arm64-v8a is the shipping target, x86_64 is for emulators only.
            abiFilters += listOf("arm64-v8a", "x86_64")
        }

        externalNativeBuild {
            cmake {
                arguments += listOf(
                    "-DLLAMA_CPP_SOURCE_DIR=${llamaCppDir.get().asFile.absolutePath}",
                )
                cppFlags += listOf("-std=c++17", "-O2")
            }
        }
    }

    externalNativeBuild {
        cmake {
            path = file("src/main/cpp/CMakeLists.txt")
            version = "3.31.6"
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

    packaging {
        jniLibs {
            useLegacyPackaging = false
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
    implementation(project(":core:model"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.kotlinx.coroutines.android)

    testImplementation(libs.junit)

    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.test.runner)
}
