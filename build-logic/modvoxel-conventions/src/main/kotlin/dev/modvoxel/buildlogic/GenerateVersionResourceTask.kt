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
        val target = File(outputDir.get().asFile, "dev/modvoxel/api/version/version.properties")
        target.parentFile.mkdirs()
        target.writeText("version=${version.get()}\n", Charsets.UTF_8)
    }
}
