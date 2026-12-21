plugins {
    `java-library`
    id("modvoxel.java-conventions")
}

dependencies {
    api(project(":api"))
    implementation(libs.gson)

    testImplementation(platform(libs.junit.bom))
    testImplementation(libs.junit.jupiter)
    testImplementation(project(":engine"))
    testRuntimeOnly(libs.junit.platform.launcher)
}
