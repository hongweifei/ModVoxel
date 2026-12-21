package dev.modvoxel.buildlogic

import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.MapProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import java.io.File

/** 从活动内容目标生成运行期 {@code modvoxel/content/profile.json}。 */
abstract class GenerateContentProfileResourceTask : DefaultTask() {

    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val contentDir: DirectoryProperty

    @get:Input
    abstract val target: Property<String>

    @get:Input
    abstract val productVersion: Property<String>

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @TaskAction
    fun generate() {
        val catalog = ContentPackCatalogLoader.load(contentDir.get().asFile, target.get())
        if (catalog.target.productVersion != productVersion.get()) {
            throw GradleException(
                "Content target '${target.get()}' productVersion '${catalog.target.productVersion}' " +
                    "does not match modvoxel.version '${productVersion.get()}'",
            )
        }
        val outputRoot = outputDir.get().asFile
        if (outputRoot.exists() && !outputRoot.deleteRecursively()) {
            throw GradleException("Failed to clean generated content profile directory: $outputRoot")
        }
        val targetFile = File(outputRoot, "modvoxel/content/profile.json")
        if (!targetFile.parentFile.mkdirs()) {
            throw GradleException("Failed to create generated content profile directory: ${targetFile.parentFile}")
        }
        targetFile.writeText(ContentPackCatalogLoader.generateProfileJson(catalog), Charsets.UTF_8)
    }
}

/** 将活动目标的逐路径归属表复制为运行期资源 {@code modvoxel/content/ownership.tsv}。 */
abstract class GenerateContentOwnershipResourceTask : DefaultTask() {

    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val contentDir: DirectoryProperty

    @get:Input
    abstract val target: Property<String>

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @TaskAction
    fun generate() {
        val contentRoot = contentDir.get().asFile
        val activeTarget = target.get()
        val summary = ContentPackCatalogLoader.validateThemeOwnership(contentRoot, activeTarget)
        val outputRoot = outputDir.get().asFile
        if (outputRoot.exists() && !outputRoot.deleteRecursively()) {
            throw GradleException("Failed to clean generated content ownership directory: $outputRoot")
        }
        val outputFile = File(outputRoot, "modvoxel/content/ownership.tsv")
        if (!outputFile.parentFile.mkdirs()) {
            throw GradleException("Failed to create generated content ownership directory: ${outputFile.parentFile}")
        }
        summary.file.copyTo(outputFile, overwrite = true)
    }
}

/** 独立校验活动目标逐路径归属表（1311 方块 / 1686 物品与 owner/status 规则）。 */
abstract class VerifyThemeOwnershipTask : DefaultTask() {

    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val contentDir: DirectoryProperty

    @get:Input
    abstract val contentTarget: Property<String>

    @TaskAction
    fun verify() {
        ContentPackCatalogLoader.validateThemeOwnership(contentDir.get().asFile, contentTarget.get())
    }
}

/** 严格校验内容包清单、目标 profile、模块与描述符一致性。 */
abstract class VerifyContentPacksTask : DefaultTask() {

    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val contentDir: DirectoryProperty

    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val moduleDescriptorFiles: ConfigurableFileCollection

    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val moduleBuildFiles: ConfigurableFileCollection

    @get:Internal
    abstract val modulesDir: DirectoryProperty

    @get:Input
    abstract val contentTarget: Property<String>

    @get:Input
    abstract val productVersion: Property<String>

    @get:Input
    abstract val moduleProjectVersions: MapProperty<String, String>

    @TaskAction
    fun verify() {
        val catalog = ContentPackCatalogLoader.load(contentDir.get().asFile, contentTarget.get())
        ContentPackCatalogLoader.validateContentPacks(
            catalog,
            contentDir.get().asFile,
            modulesDir.get().asFile,
            moduleProjectVersions.get(),
            productVersion.get(),
        )
    }
}

/** 校验产品版本、独立包版本、目标 pin、描述符与 Android versionCode。 */
abstract class VerifyVersionMetadataTask : DefaultTask() {

    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val contentDir: DirectoryProperty

    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val moduleDescriptorFiles: ConfigurableFileCollection

    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val moduleBuildFiles: ConfigurableFileCollection

    @get:Internal
    abstract val modulesDir: DirectoryProperty

    @get:Input
    abstract val contentTarget: Property<String>

    @get:Input
    abstract val productVersion: Property<String>

    @get:Input
    abstract val versionCode: Property<String>

    @get:Input
    abstract val moduleProjectVersions: MapProperty<String, String>

    @TaskAction
    fun verify() {
        val catalog = ContentPackCatalogLoader.load(contentDir.get().asFile, contentTarget.get())
        ContentPackCatalogLoader.validateVersionMetadata(
            catalog,
            contentDir.get().asFile,
            modulesDir.get().asFile,
            moduleProjectVersions.get(),
            productVersion.get(),
            versionCode.get(),
        )
    }
}
