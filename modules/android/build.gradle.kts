import dev.modvoxel.buildlogic.SyncGlesShadersTask
import groovy.json.JsonSlurper
import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.api.tasks.testing.Test
import org.gradle.jvm.toolchain.JavaLanguageVersion
import java.io.File

plugins {
    id("com.android.application") version "9.5.3"
    id("modvoxel.test-conventions")
}

/**
 * 将各内置模组的根描述符按依赖顺序汇总为单一 Android 资源
 * {@code assets/modvoxel/bundled-mods.json}。
 */
abstract class GenerateBundledModsResourceTask : DefaultTask() {

    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val descriptorFiles: ConfigurableFileCollection

    @get:Input
    abstract val expectedVersion: Property<String>

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    private data class BundledDescriptor(
        val id: String,
        val dependencies: List<String>,
        val json: String,
    )

    @TaskAction
    fun generate() {
        val files = descriptorFiles.files.sortedBy { it.path }
        if (files.isEmpty()) {
            throw GradleException("No bundled modvoxel.mod.json files found under modules/mods")
        }
        val parsed = files.map { file ->
            val text = file.readText(Charsets.UTF_8).trim()
            val value = try {
                JsonSlurper().parseText(text)
            } catch (failure: RuntimeException) {
                throw GradleException("Invalid bundled mod descriptor ${file.path}: ${failure.message}", failure)
            }
            val objectValue = value as? Map<*, *>
                ?: throw GradleException("Bundled mod descriptor ${file.path} must be a JSON object")
            val unknown = objectValue.keys.filter { it !in ROOT_FIELDS }
            if (unknown.isNotEmpty()) {
                throw GradleException("Bundled mod descriptor ${file.path} has unknown fields: $unknown")
            }
            val id = objectValue["id"] as? String
                ?: throw GradleException("Bundled mod descriptor ${file.path} is missing string field 'id'")
            val version = objectValue["version"] as? String
                ?: throw GradleException("Bundled mod descriptor ${file.path} is missing string field 'version'")
            if (version != expectedVersion.get()) {
                throw GradleException(
                    "Bundled mod '$id' version '$version' does not match modvoxel.version '${expectedVersion.get()}'",
                )
            }
            val dependencies = (objectValue["dependencies"] as? List<*>)?.map { entry ->
                val dependency = entry as? Map<*, *>
                    ?: throw GradleException("Bundled mod '$id' dependency entries must be JSON objects")
                val dependencyUnknown = dependency.keys.filter { it !in DEPENDENCY_FIELDS }
                if (dependencyUnknown.isNotEmpty()) {
                    throw GradleException(
                        "Bundled mod '$id' dependency has unknown fields: $dependencyUnknown",
                    )
                }
                dependency["id"] as? String
                    ?: throw GradleException("Bundled mod '$id' dependency is missing string field 'id'")
            } ?: emptyList()
            BundledDescriptor(id, dependencies, text)
        }
        val byId = parsed.associateBy { it.id }
        if (byId.size != parsed.size) {
            val duplicates = parsed.groupBy { it.id }.filterValues { it.size > 1 }.keys.sorted()
            throw GradleException("Duplicate bundled mod id(s): $duplicates")
        }
        for (descriptor in parsed) {
            for (dependency in descriptor.dependencies) {
                if (dependency !in byId) {
                    throw GradleException(
                        "Bundled mod '${descriptor.id}' depends on missing bundled mod '$dependency'",
                    )
                }
            }
        }
        val remaining = parsed.toMutableList()
        val emitted = mutableSetOf<String>()
        val ordered = mutableListOf<BundledDescriptor>()
        while (remaining.isNotEmpty()) {
            val ready = remaining.firstOrNull { candidate ->
                candidate.dependencies.all { it in emitted }
            } ?: throw GradleException(
                "Bundled mod dependency cycle among: ${remaining.map { it.id }}",
            )
            remaining.remove(ready)
            ordered.add(ready)
            emitted.add(ready.id)
        }
        val outputRoot = outputDir.get().asFile
        if (outputRoot.exists() && !outputRoot.deleteRecursively()) {
            throw GradleException("Failed to clean generated Android asset directory: $outputRoot")
        }
        val target = File(outputRoot, "modvoxel/bundled-mods.json")
        if (!target.parentFile.mkdirs()) {
            throw GradleException("Failed to create generated Android asset directory: ${target.parentFile}")
        }
        target.writeText(
            ordered.joinToString(prefix = "[\n", postfix = "\n]\n", separator = ",\n") {
                it.json.prependIndent("  ")
            },
            Charsets.UTF_8,
        )
    }

    companion object {
        private val ROOT_FIELDS = setOf(
            "schemaVersion", "id", "name", "version", "description",
            "entrypoints", "dependencies", "optionalDependencies",
        )
        private val DEPENDENCY_FIELDS = setOf("id", "version")
    }
}

val androidVersionName = rootProject.providers.gradleProperty("modvoxel.version").get()
val androidVersionCode = rootProject.providers.gradleProperty("modvoxel.versionCode").get().toInt()

val bundledModDescriptorFiles = fileTree(rootProject.layout.projectDirectory.dir("modules/mods")) {
    include("*/src/main/resources/modvoxel.mod.json")
}

val syncGlesShaders = tasks.register<SyncGlesShadersTask>("syncGlesShaders") {
    description = "Copies the shared GLES 3.0 shaders from client-core into Android assets."
    sourceDir.set(rootProject.layout.projectDirectory.dir("modules/client-core/src/main/resources/modvoxel/shaders/gles"))
    outputDir.set(layout.buildDirectory.dir("generated/modvoxel-assets"))
}

val generateBundledModsResource = tasks.register<GenerateBundledModsResourceTask>("generateBundledModsResource") {
    description = "Generates assets/modvoxel/bundled-mods.json from bundled mod descriptors."
    descriptorFiles.from(bundledModDescriptorFiles)
    expectedVersion.set(androidVersionName)
    outputDir.set(layout.buildDirectory.dir("generated/bundled-mod-assets"))
}

androidComponents {
    onVariants { variant ->
        variant.sources.assets?.addGeneratedSourceDirectory(
            syncGlesShaders,
            SyncGlesShadersTask::outputDir,
        )
        variant.sources.assets?.addGeneratedSourceDirectory(
            generateBundledModsResource,
            GenerateBundledModsResourceTask::outputDir,
        )
    }
}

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

    sourceSets {
        getByName("test") {
            resources.srcDir(layout.buildDirectory.dir("generated/bundled-mod-assets").get().asFile)
        }
    }
}

java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(25))
    }
}

tasks.withType<Test>().configureEach {
    dependsOn(generateBundledModsResource)
}

tasks.matching { it.name.endsWith("UnitTestJavaRes") }.configureEach {
    dependsOn(generateBundledModsResource)
}

dependencies {
    implementation(project(":api"))
    implementation(project(":engine"))
    implementation(project(":render-api"))
    implementation(project(":client-core"))
    implementation(project(":app"))
    implementation(libs.gson)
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
