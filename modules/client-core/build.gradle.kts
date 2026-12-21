plugins {
    `java-library`
    id("modvoxel.java-conventions")
}

dependencies {
    api(project(":api"))
    api(project(":engine"))
    api(project(":render-api"))

    testImplementation(platform(libs.junit.bom))
    testImplementation(libs.junit.jupiter)
    testImplementation(project(":app"))
    testImplementation(project(":mods:base"))
    testRuntimeOnly(libs.junit.platform.launcher)
}
