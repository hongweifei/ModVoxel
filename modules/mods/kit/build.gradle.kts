plugins {
    `java-library`
    id("modvoxel.java-conventions")
}

dependencies {
    api(project(":api"))
    implementation(project(":engine"))

    testImplementation(platform(libs.junit.bom))
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)
}
