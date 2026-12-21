import dev.modvoxel.buildlogic.BundledModsExtension
import org.gradle.api.tasks.Sync
import org.gradle.api.tasks.bundling.Jar
import org.gradle.api.tasks.testing.Test
import java.io.File

val bundledModProjects = listOf(
    ":mods:base",
    ":mods:color",
    ":mods:copper",
    ":mods:deepfreeze",
    ":mods:stone",
    ":mods:tools",
    ":mods:wood",
    ":mods:worldgen",
)

bundledModProjects.forEach { evaluationDependsOn(it) }

val bundledModJarTasks = bundledModProjects.associateWith { path ->
    project(path).tasks.named<Jar>("jar")
}
val baseJarTask = bundledModJarTasks.getValue(":mods:base")

val bundledMods = extensions.create("bundledMods", BundledModsExtension::class.java)
bundledMods.runModsDir.convention(
    rootProject.layout.projectDirectory.dir(".work/${project.name}-run/mods"),
)
bundledModJarTasks.values.forEach { task ->
    bundledMods.bundledModJarFiles.from(task.flatMap { it.archiveFile })
}
bundledMods.baseJarFile.set(baseJarTask.flatMap { it.archiveFile })

val prepareRunMods = tasks.register<Sync>("prepareRunMods") {
    group = "application"
    description = "Copies all built bundled content mod jars into the module's run mods directory."
    bundledModJarTasks.values.forEach { task ->
        dependsOn(task)
        from(task.flatMap { it.archiveFile })
    }
    into(bundledMods.runModsDir)
}

tasks.withType<Test>().configureEach {
    dependsOn(bundledModJarTasks.values)
    doFirst {
        systemProperty(
            "modvoxel.modJars",
            bundledMods.bundledModJarFiles.files.joinToString(File.pathSeparator) { it.absolutePath },
        )
        systemProperty("modvoxel.baseJar", bundledMods.baseJarFile.get().asFile.absolutePath)
    }
}
