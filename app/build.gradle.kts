import java.io.File
import java.util.Properties
import org.gradle.api.DefaultTask
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.TaskAction

abstract class SyncBundledModelsTask : DefaultTask() {
    @get:InputDirectory
    abstract val llmDir: DirectoryProperty

    @get:InputDirectory
    abstract val sttDir: DirectoryProperty

    @get:OutputDirectory
    abstract val outputAssetsDir: DirectoryProperty

    @TaskAction
    fun sync() {
        val outModels = outputAssetsDir.get().asFile.resolve("models")
        val outLlm = outModels.resolve("llm").apply { mkdirs() }
        val outStt = outModels.resolve("stt").apply { mkdirs() }
        val manifestLines = mutableListOf<String>()
        val llmSrc = llmDir.get().asFile.resolve("gemma-3-1b-it.litertlm")
        copyIfDifferent(llmSrc, outLlm.resolve("gemma-3-1b-it.litertlm"))
        manifestLines.add("llm/gemma-3-1b-it.litertlm=${llmSrc.length()}")
        listOf("small-encoder.int8.onnx", "small-decoder.int8.onnx", "tokens.txt").forEach { name ->
            val src = sttDir.get().asFile.resolve(name)
            copyIfDifferent(src, outStt.resolve(name))
            manifestLines.add("stt/$name=${src.length()}")
        }
        outModels.resolve("bundle_manifest.txt").writeText(manifestLines.joinToString("\n"))
    }

    private fun copyIfDifferent(src: File, dst: File) {
        if (!src.isFile) error("Missing staged model file: ${src.absolutePath}")
        if (!dst.isFile || dst.length() != src.length()) {
            src.copyTo(dst, overwrite = true)
        }
    }
}

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
}

val bundleModels: Boolean = providers.gradleProperty("bundleModels")
    .map { it.equals("true", ignoreCase = true) }
    .orElse(false)
    .get()

val compressModels: Boolean = providers.gradleProperty("compressModels")
    .map { it.equals("true", ignoreCase = true) }
    .orElse(false)
    .get()

val keystorePropsFile = rootProject.file("keystore.properties")
val keystoreProps = Properties().apply {
    if (keystorePropsFile.isFile) {
        keystorePropsFile.inputStream().use { load(it) }
    }
}

android {
    namespace = "com.chanakya4code.sitepilot"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.chanakya4code.sitepilot"
        minSdk = 29
        targetSdk = 37
        versionCode = 1
        versionName = "1.0.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        if (bundleModels) {
            ndk {
                abiFilters += listOf("arm64-v8a")
            }
        }
    }

    signingConfigs {
        if (keystorePropsFile.isFile) {
            create("release") {
                val sf = keystoreProps.getProperty("storeFile")
                if (!sf.isNullOrBlank()) {
                    storeFile = rootProject.file(sf)
                    storePassword = keystoreProps.getProperty("storePassword")
                    keyAlias = keystoreProps.getProperty("keyAlias")
                    keyPassword = keystoreProps.getProperty("keyPassword")
                }
            }
        }
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.findByName("release")
            // Keep R8 shrinking/obfuscation off for standalone release APKs:
            // AGP 9.x optimization.packageScope (androidx/kotlin/kotlinx) ran without
            // android.r8.gradual.support and aggressively stripped/obfuscated framework
            // classes, causing instant startup failures on release installs.
            isMinifyEnabled = false
            isShrinkResources = false
            optimization {
                enable = false
            }
        }
    }

    androidResources {
        if (bundleModels && !compressModels) {
            noCompress += listOf("litertlm", "onnx", "txt")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

if (bundleModels) {
    val syncTask = tasks.register<SyncBundledModelsTask>("syncBundledModels") {
        llmDir.set(rootProject.layout.projectDirectory.dir("models_staging/llm"))
        sttDir.set(rootProject.layout.projectDirectory.dir("models_staging/stt"))
    }
    androidComponents.onVariants { variant ->
        variant.sources.assets?.addGeneratedSourceDirectory(
            syncTask,
            SyncBundledModelsTask::outputAssetsDir
        )
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
    arg("room.generateKotlin", "true")
}

dependencies {
    implementation(fileTree(mapOf("dir" to "libs", "include" to listOf("*.aar", "*.jar"))))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.navigation.compose)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    implementation(libs.androidx.camera.core)
    implementation(libs.androidx.camera.camera2)
    implementation(libs.androidx.camera.lifecycle)
    implementation(libs.androidx.camera.view)
    implementation(libs.androidx.exifinterface)

    implementation(libs.play.services.nearby)
    implementation(libs.play.services.location)

    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.coil.compose)

    implementation(libs.litertlm.android)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
