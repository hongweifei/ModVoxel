import dev.modvoxel.buildlogic.ContentPackCatalogLoader
import dev.modvoxel.buildlogic.ContentPackKind
import dev.modvoxel.buildlogic.SyncGlesShadersTask
import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputDirectory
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
 * 根据当前活动内容目标生成 Android 资源
 * {@code assets/modvoxel/bundled-mods.json}，包含全部可加载内容包（CORE 与 THEME）。
 */
abstract class GenerateBundledModsResourceTask : DefaultTask() {

    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val descriptorFiles: ConfigurableFileCollection

    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val contentDir: DirectoryProperty

    @get:Input
    abstract val target: Property<String>

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @TaskAction
    fun generate() {
        ContentPackCatalogLoader.validateThemeOwnership(contentDir.get().asFile, target.get())
        val json = ContentPackCatalogLoader.generateBundledModsJson(
            contentDir.get().asFile,
            target.get(),
            descriptorFiles.files.sortedBy { it.path },
        )
        val outputRoot = outputDir.get().asFile
        if (outputRoot.exists() && !outputRoot.deleteRecursively()) {
            throw GradleException("Failed to clean generated Android asset directory: $outputRoot")
        }
        val outputFile = File(outputRoot, "modvoxel/bundled-mods.json")
        if (!outputFile.parentFile.mkdirs()) {
            throw GradleException("Failed to create generated Android asset directory: ${outputFile.parentFile}")
        }
        outputFile.writeText(json, Charsets.UTF_8)
    }
}

val androidVersionName = rootProject.providers.gradleProperty("modvoxel.version").get()
val androidVersionCode = rootProject.providers.gradleProperty("modvoxel.versionCode").get().toInt()
val contentTarget = rootProject.providers.gradleProperty("modvoxel.contentTarget").get()
val contentRoot = rootProject.layout.projectDirectory.dir("content")
val contentCatalog = ContentPackCatalogLoader.load(contentRoot.asFile, contentTarget)
val loadablePacks = contentCatalog.loadablePacks
val libraryPacks = contentCatalog.libraryPacks
val availableLoadablePacks = loadablePacks.filter { rootProject.findProject(it.module) != null }
val availableLibraryPacks = libraryPacks.filter { rootProject.findProject(it.module) != null }
val bundledModDescriptorFiles = rootProject.files(
    loadablePacks.map { pack ->
        rootProject.file(
            "modules/${pack.module.removePrefix(":").replace(':', '/')}/src/main/resources/modvoxel.mod.json",
        )
    },
)

val syncGlesShaders = tasks.register<SyncGlesShadersTask>("syncGlesShaders") {
    description = "Copies the shared GLES 3.0 shaders from client-core into Android assets."
    sourceDir.set(rootProject.layout.projectDirectory.dir("modules/client-core/src/main/resources/modvoxel/shaders/gles"))
    outputDir.set(layout.buildDirectory.dir("generated/modvoxel-assets"))
}

val generateBundledModsResource = tasks.register<GenerateBundledModsResourceTask>("generateBundledModsResource") {
    description = "Generates assets/modvoxel/bundled-mods.json from active content target loadable packs."
    descriptorFiles.from(bundledModDescriptorFiles)
    contentDir.set(contentRoot)
    target.set(rootProject.providers.gradleProperty("modvoxel.contentTarget"))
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
    availableLoadablePacks.forEach { implementation(project(it.module)) }
    availableLibraryPacks.forEach { runtimeOnly(project(it.module)) }

    testImplementation(platform(libs.junit.bom))
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)
}
