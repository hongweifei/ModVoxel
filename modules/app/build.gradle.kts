import dev.modvoxel.buildlogic.BundledModsExtension
import org.gradle.api.tasks.JavaExec

plugins {
    application
    `java-library`
    id("modvoxel.java-conventions")
    id("modvoxel.bundled-mods")
}

dependencies {
    api(project(":api"))
    api(project(":loader"))
    api(project(":engine"))
    runtimeOnly(project(":mods:kit"))

    testImplementation(platform(libs.junit.bom))
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)
}

application {
    mainClass.set("dev.modvoxel.app.Main")
}

val bundledMods = extensions.getByType<BundledModsExtension>()
bundledMods.runModsDir.set(rootProject.layout.projectDirectory.dir(".work/run/mods"))

tasks.named<JavaExec>("run") {
    dependsOn(tasks.named("prepareRunMods"))
    workingDir = rootProject.projectDir
    args(
        "--mods",
        bundledMods.runModsDir.get().asFile.relativeTo(rootProject.projectDir).invariantSeparatorsPath,
        "--ticks",
        "20",
    )
}
