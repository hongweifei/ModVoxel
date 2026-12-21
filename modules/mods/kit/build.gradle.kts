plugins {
    `java-library`
    id("modvoxel.java-conventions")
}

dependencies {
    api(project(":api"))

    testImplementation(platform(libs.junit.bom))
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)
}
