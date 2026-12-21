import dev.modvoxel.buildlogic.BundledModsExtension
import dev.modvoxel.buildlogic.ContentPackCatalogLoader
import dev.modvoxel.buildlogic.ContentPackKind
import org.gradle.api.GradleException
import org.gradle.api.tasks.Sync
import org.gradle.api.tasks.bundling.Jar
import org.gradle.api.tasks.testing.Test
import java.io.File

val contentTarget = rootProject.providers.gradleProperty("modvoxel.contentTarget").orNull
    ?: throw GradleException(
        "Missing required Gradle property 'modvoxel.contentTarget' (set it in gradle.properties)",
    )
val contentCatalog = ContentPackCatalogLoader.load(
    rootProject.layout.projectDirectory.dir("content").asFile,
    contentTarget,
)
val loadableModules = contentCatalog.loadablePacks.map { it.module }.distinct()
val missingModules = loadableModules.filter { rootProject.findProject(it) == null }
val missingModuleMessage = if (missingModules.isEmpty()) {
    null
} else {
    "Content target '$contentTarget' references Gradle module(s) not included by settings.gradle.kts: " +
        missingModules.joinToString()
}
val bundledModProjects = loadableModules.filter { rootProject.findProject(it) != null }

bundledModProjects.forEach { evaluationDependsOn(it) }

val bundledModJarTasks = bundledModProjects.associateWith { path ->
    project(path).tasks.named<Jar>("jar")
}
val basePack = contentCatalog.packs.first { it.kind == ContentPackKind.CORE }
val baseJarTask = bundledModJarTasks[basePack.module]

val bundledMods = extensions.create("bundledMods", BundledModsExtension::class.java)
bundledMods.runModsDir.convention(
    rootProject.layout.projectDirectory.dir(".work/${project.name}-run/mods"),
)
bundledModJarTasks.values.forEach { task ->
    bundledMods.bundledModJarFiles.from(task.flatMap { it.archiveFile })
}
if (baseJarTask != null) {
    bundledMods.baseJarFile.set(baseJarTask.flatMap { it.archiveFile })
}

val prepareRunMods = tasks.register<Sync>("prepareRunMods") {
    group = "application"
    description = "Copies all active target loadable content pack jars into the module's run mods directory."
    if (missingModuleMessage != null) {
        doFirst { throw GradleException(missingModuleMessage) }
    }
    bundledModJarTasks.values.forEach { task ->
        dependsOn(task)
        from(task.flatMap { it.archiveFile })
    }
    into(bundledMods.runModsDir)
}

tasks.withType<Test>().configureEach {
    if (missingModuleMessage != null) {
        doFirst { throw GradleException(missingModuleMessage) }
    }
    dependsOn(bundledModJarTasks.values)
    doFirst {
        systemProperty(
            "modvoxel.modJars",
            bundledMods.bundledModJarFiles.files.joinToString(File.pathSeparator) { it.absolutePath },
        )
        if (bundledMods.baseJarFile.isPresent) {
            systemProperty("modvoxel.baseJar", bundledMods.baseJarFile.get().asFile.absolutePath)
        }
    }
}
