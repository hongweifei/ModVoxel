import dev.modvoxel.buildlogic.BundledModsExtension
import org.gradle.api.tasks.JavaExec

plugins {
    application
    `java-library`
    id("modvoxel.java-conventions")
    id("modvoxel.bundled-mods")
}

dependencies {
    implementation(project(":api"))
    implementation(project(":app"))
    implementation(project(":engine"))
    implementation(project(":loader"))
    runtimeOnly(project(":mods:kit"))

    testImplementation(platform(libs.junit.bom))
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)
}

application {
    mainClass.set("dev.modvoxel.tools.Main")
}

val bundledMods = extensions.getByType<BundledModsExtension>()
bundledMods.runModsDir.set(rootProject.layout.projectDirectory.dir(".work/tools-run/mods"))
val demoWorkDir = rootProject.layout.projectDirectory.dir(".work/tools-demo")

tasks.named<JavaExec>("run") {
    dependsOn(tasks.named("prepareRunMods"))
    workingDir = rootProject.projectDir
    args(
        "demo",
        "--mods",
        bundledMods.runModsDir.get().asFile.relativeTo(rootProject.projectDir).invariantSeparatorsPath,
        "--work-dir",
        demoWorkDir.asFile.relativeTo(rootProject.projectDir).invariantSeparatorsPath,
    )
}
