import dev.modvoxel.buildlogic.SyncGlesShadersTask
import org.gradle.jvm.toolchain.JavaLanguageVersion

plugins {
    id("com.android.application") version "9.5.3"
    id("modvoxel.test-conventions")
}

val syncGlesShaders = tasks.register<SyncGlesShadersTask>("syncGlesShaders") {
    description = "Copies the shared GLES 3.0 shaders from client-core into Android assets."
    sourceDir.set(rootProject.layout.projectDirectory.dir("modules/client-core/src/main/resources/shaders/gles"))
    outputDir.set(layout.buildDirectory.dir("generated/modvoxel-assets"))
}

androidComponents {
    onVariants { variant ->
        variant.sources.assets?.addGeneratedSourceDirectory(
            syncGlesShaders,
            SyncGlesShadersTask::outputDir,
        )
    }
}

val androidVersionName = rootProject.providers.gradleProperty("modvoxel.version").get()
val androidVersionCode = rootProject.providers.gradleProperty("modvoxel.versionCode").get().toInt()

android {
    namespace = "dev.modvoxel.android"
    compileSdk = 37

    defaultConfig {
        applicationId = "dev.modvoxel.android"
        minSdk = 26
        targetSdk = 37
        versionCode = androidVersionCode
        versionName = androidVersionName
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_25
        targetCompatibility = JavaVersion.VERSION_25
    }

    lint {
        toolchain {
            languageVersion.set(JavaLanguageVersion.of(25))
        }
    }

    packaging {
        resources {
            excludes += "modvoxel.mod.json"
        }
    }
}

java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(25))
    }
}

dependencies {
    implementation(project(":api"))
    implementation(project(":engine"))
    implementation(project(":render-api"))
    implementation(project(":client-core"))
    implementation(project(":app"))
    runtimeOnly(project(":mods:kit"))
    implementation(project(":mods:base"))
    implementation(project(":mods:deepfreeze"))
    implementation(project(":mods:color"))
    implementation(project(":mods:copper"))
    implementation(project(":mods:wood"))
    implementation(project(":mods:stone"))
    implementation(project(":mods:tools"))
    implementation(project(":mods:worldgen"))

    testImplementation(platform(libs.junit.bom))
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)
}
