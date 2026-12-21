plugins {
    `java-library`
    id("modvoxel.java-conventions")
}

dependencies {
    api(project(":api"))
    implementation(project(":mods:kit"))
}
