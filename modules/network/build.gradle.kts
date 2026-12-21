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
    implementation(project(":engine"))
    implementation(project(":app"))
    implementation(project(":loader"))
    runtimeOnly(project(":mods:kit"))

    testImplementation(platform(libs.junit.bom))
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)
}

application {
    mainClass.set("dev.modvoxel.network.server.DedicatedServerMain")
}

val bundledMods = extensions.getByType<BundledModsExtension>()
bundledMods.runModsDir.set(rootProject.layout.projectDirectory.dir(".work/network-run/mods"))

tasks.register<JavaExec>("runServer") {
    group = "application"
    description = "Runs the ModVoxel dedicated server"
    dependsOn(tasks.named("prepareRunMods"))
    classpath = sourceSets["main"].runtimeClasspath
    mainClass.set("dev.modvoxel.network.server.DedicatedServerMain")
    workingDir = rootProject.projectDir
    args(
        "--mods",
        bundledMods.runModsDir.get().asFile.relativeTo(rootProject.projectDir).invariantSeparatorsPath,
    )
}

tasks.register<JavaExec>("runClientStatus") {
    group = "application"
    description = "Pings a running ModVoxel dedicated server"
    classpath = sourceSets["main"].runtimeClasspath
    mainClass.set("dev.modvoxel.network.client.NetworkClientMain")
    workingDir = rootProject.projectDir
}
