plugins {
    `java-library`
    id("modvoxel.java-conventions")
}

dependencies {
    api(project(":api"))
    implementation(project(":engine"))
    implementation(project(":mods:kit"))

    testImplementation(project(":mods:base"))
    testImplementation(project(":mods:deepfreeze"))
    testImplementation(testFixtures(project(":mods:base")))
    testImplementation(platform(libs.junit.bom))
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)
}
