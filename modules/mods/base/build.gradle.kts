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
    testFixturesImplementation(project(":mods:worldgen"))
    testFixturesImplementation(project(":mods:color"))
    testFixturesImplementation(project(":mods:copper"))
    testFixturesImplementation(project(":mods:wood"))
    testFixturesImplementation(project(":mods:stone"))
    testFixturesImplementation(project(":mods:tools"))

    testImplementation(project(":mods:deepfreeze"))
    testImplementation(project(":mods:worldgen"))
    testImplementation(project(":mods:color"))
    testImplementation(project(":mods:copper"))
    testImplementation(project(":mods:wood"))
    testImplementation(project(":mods:stone"))
    testImplementation(project(":mods:tools"))

    testImplementation(platform(libs.junit.bom))
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)
}

// 基础模块自身的测试使用由其 testFixtures 变体发布的共享测试脚手架。
sourceSets.named("test").configure {
    compileClasspath += sourceSets.named("testFixtures").get().output
    runtimeClasspath += sourceSets.named("testFixtures").get().output
}
