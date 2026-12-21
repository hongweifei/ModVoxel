package dev.modvoxel.buildlogic

import org.gradle.api.DefaultTask
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import java.io.File

/** 将共享的 GLES 3.0 着色器源复制到 Android 生成的 assets 目录中。 */
abstract class SyncGlesShadersTask : DefaultTask() {
    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val sourceDir: DirectoryProperty

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @TaskAction
    fun sync() {
        val source = sourceDir.get().asFile
        val target = File(outputDir.get().asFile, "shaders/gles")
        target.deleteRecursively()
        target.mkdirs()
        val files = source.listFiles()
            ?: throw IllegalStateException("Shader source directory does not exist: $source")
        var copied = 0
        for (file in files) {
            if (file.isFile) {
                file.copyTo(File(target, file.name), overwrite = true)
                copied++
            }
        }
        if (copied == 0) {
            throw IllegalStateException("No GLES shader sources found in $source")
        }
    }
}
