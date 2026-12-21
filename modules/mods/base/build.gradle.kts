plugins {
    `java-library`
    `java-test-fixtures`
    id("modvoxel.java-conventions")
}

dependencies {
    api(project(":api"))
    implementation(project(":engine"))
    implementation(project(":mods:kit"))

    testFixturesImplementation(project(":engine"))
    testFixturesImplementation(project(":mods:kit"))
    testFixturesImplementation(project(":mods:deepfreeze"))
    testFixturesImplementation(project(":mods:color"))
    testFixturesImplementation(project(":mods:copper"))
    testFixturesImplementation(project(":mods:wood"))
    testFixturesImplementation(project(":mods:stone"))
    testFixturesImplementation(project(":mods:deepslate"))
    testFixturesImplementation(project(":mods:tuff"))
    testFixturesImplementation(project(":mods:dripstone"))
    testFixturesImplementation(project(":mods:nether_stone"))
    testFixturesImplementation(project(":mods:sandstone"))
    testFixturesImplementation(project(":mods:ocean_blocks"))
    testFixturesImplementation(project(":mods:end_blocks"))
    testFixturesImplementation(project(":mods:amethyst"))
    testFixturesImplementation(project(":mods:sculk"))
    testFixturesImplementation(project(":mods:earth"))
    testFixturesImplementation(project(":mods:minerals"))
    testFixturesImplementation(project(":mods:equipment"))
    testFixturesImplementation(project(":mods:farming"))
    testFixturesImplementation(project(":mods:flora"))
    testFixturesImplementation(project(":mods:workstations"))
    testFixturesImplementation(project(":mods:biomes"))

    testImplementation(project(":mods:deepfreeze"))
    testImplementation(project(":mods:color"))
    testImplementation(project(":mods:copper"))
    testImplementation(project(":mods:wood"))
    testImplementation(project(":mods:stone"))
    testImplementation(project(":mods:deepslate"))
    testImplementation(project(":mods:tuff"))
    testImplementation(project(":mods:dripstone"))
    testImplementation(project(":mods:nether_stone"))
    testImplementation(project(":mods:sandstone"))
    testImplementation(project(":mods:ocean_blocks"))
    testImplementation(project(":mods:end_blocks"))
    testImplementation(project(":mods:amethyst"))
    testImplementation(project(":mods:sculk"))
    testImplementation(project(":mods:earth"))
    testImplementation(project(":mods:minerals"))
    testImplementation(project(":mods:equipment"))
    testImplementation(project(":mods:farming"))
    testImplementation(project(":mods:flora"))
    testImplementation(project(":mods:workstations"))
    testImplementation(project(":mods:biomes"))

    testImplementation(platform(libs.junit.bom))
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)
}

sourceSets.named("test").configure {
    compileClasspath += sourceSets.named("testFixtures").get().output
    runtimeClasspath += sourceSets.named("testFixtures").get().output
}
