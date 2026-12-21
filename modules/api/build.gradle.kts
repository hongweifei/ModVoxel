import dev.modvoxel.buildlogic.GenerateVersionResourceTask

plugins {
    `java-library`
    id("modvoxel.java-conventions")
}

val generateVersionResource = tasks.register<GenerateVersionResourceTask>("generateVersionResource") {
    version.set(project.version.toString())
    outputDir.set(layout.buildDirectory.dir("generated/version-resources"))
}

sourceSets.named("main") {
    resources.srcDir(generateVersionResource.flatMap { it.outputDir })
}

tasks.named("processResources") {
    dependsOn(generateVersionResource)
}

dependencies {
    testImplementation(platform(libs.junit.bom))
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)
}
