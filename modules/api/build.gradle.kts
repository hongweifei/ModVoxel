import dev.modvoxel.buildlogic.GenerateContentOwnershipResourceTask
import dev.modvoxel.buildlogic.GenerateContentProfileResourceTask
import dev.modvoxel.buildlogic.GenerateVersionResourceTask

plugins {
    `java-library`
    id("modvoxel.java-conventions")
}

val generateVersionResource = tasks.register<GenerateVersionResourceTask>("generateVersionResource") {
    version.set(project.version.toString())
    outputDir.set(layout.buildDirectory.dir("generated/version-resources"))
}

val generateContentProfile = tasks.register<GenerateContentProfileResourceTask>("generateContentProfileResource") {
    contentDir.set(rootProject.layout.projectDirectory.dir("content"))
    target.set(rootProject.providers.gradleProperty("modvoxel.contentTarget"))
    productVersion.set(rootProject.providers.gradleProperty("modvoxel.version"))
    outputDir.set(layout.buildDirectory.dir("generated/content-profile-resources"))
}

val generateContentOwnership = tasks.register<GenerateContentOwnershipResourceTask>("generateContentOwnershipResource") {
    contentDir.set(rootProject.layout.projectDirectory.dir("content"))
    target.set(rootProject.providers.gradleProperty("modvoxel.contentTarget"))
    outputDir.set(layout.buildDirectory.dir("generated/content-ownership-resources"))
}

sourceSets.named("main") {
    resources.srcDir(generateVersionResource.flatMap { it.outputDir })
    resources.srcDir(generateContentProfile.flatMap { it.outputDir })
    resources.srcDir(generateContentOwnership.flatMap { it.outputDir })
}

tasks.named("processResources") {
    dependsOn(generateVersionResource, generateContentProfile, generateContentOwnership)
}

dependencies {
    testImplementation(platform(libs.junit.bom))
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)
}
