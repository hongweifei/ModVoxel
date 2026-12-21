package dev.modvoxel.buildlogic

import org.gradle.api.DefaultTask
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.TaskAction
import java.io.File

/** 根据根项目的产品版本生成运行时版本资源。 */
abstract class GenerateVersionResourceTask : DefaultTask() {
    @get:Input
    abstract val version: Property<String>

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @TaskAction
    fun generate() {
        val outputRoot = outputDir.get().asFile
        if (outputRoot.exists() && !outputRoot.deleteRecursively()) {
            throw IllegalStateException("Failed to clean generated version resource directory: $outputRoot")
        }
        val target = File(outputRoot, "modvoxel/version.properties")
        if (!target.parentFile.mkdirs()) {
            throw IllegalStateException("Failed to create generated version resource directory: ${target.parentFile}")
        }
        target.writeText("version=${version.get()}\n", Charsets.UTF_8)
    }
}
