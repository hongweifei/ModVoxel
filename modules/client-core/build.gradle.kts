plugins {
    `java-library`
    id("modvoxel.java-conventions")
    id("modvoxel.bundled-mods")
}

dependencies {
    api(project(":api"))
    api(project(":engine"))
    api(project(":render-api"))

    testImplementation(platform(libs.junit.bom))
    testImplementation(libs.junit.jupiter)
    testImplementation(project(":app"))
    testRuntimeOnly(project(":mods:kit"))
    testRuntimeOnly(libs.junit.platform.launcher)
}
