import dev.modvoxel.buildlogic.BundledModsExtension
import org.gradle.api.tasks.JavaExec

plugins {
    application
    `java-library`
    id("modvoxel.java-conventions")
    id("modvoxel.bundled-mods")
}

val lwjglVersion = libs.versions.lwjgl.get()
val osName = System.getProperty("os.name").lowercase()
val osArch = System.getProperty("os.arch").lowercase()

val lwjglNatives: String = when {
    osName.contains("win") -> when (osArch) {
        "aarch64", "arm64" -> "natives-windows-arm64"
        "x86" -> "natives-windows-x86"
        else -> "natives-windows"
    }
    osName.contains("mac") -> if (osArch == "aarch64" || osArch == "arm64") "natives-macos-arm64" else "natives-macos"
    osName.contains("linux") -> when (osArch) {
        "aarch64", "arm64" -> "natives-linux-arm64"
        "arm" -> "natives-linux-arm32"
        "ppc64le" -> "natives-linux-ppc64le"
        "riscv64" -> "natives-linux-riscv64"
        else -> "natives-linux"
    }
    else -> throw GradleException("Unsupported LWJGL native platform: os=$osName arch=$osArch")
}

dependencies {
    api(project(":render-api"))
    implementation(project(":client-core"))
    implementation(project(":api"))
    implementation(project(":engine"))
    implementation(project(":app"))
    implementation(project(":mods:kit"))

    implementation(platform(libs.lwjgl.bom))
    implementation(libs.lwjgl)
    implementation(libs.lwjgl.glfw)
    implementation(libs.lwjgl.opengl)
    implementation(libs.lwjgl.opengles)
    implementation(libs.lwjgl.vulkan)

    listOf("lwjgl", "lwjgl-glfw", "lwjgl-opengl", "lwjgl-opengles").forEach { module ->
        runtimeOnly("org.lwjgl:$module:$lwjglVersion:$lwjglNatives")
    }
    if (osName.contains("mac")) {
        runtimeOnly("org.lwjgl:lwjgl-vulkan:$lwjglVersion:$lwjglNatives")
    }

    testImplementation(platform(libs.junit.bom))
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)
}

application {
    mainClass.set("dev.modvoxel.desktop.DesktopMain")
}

tasks.named<ProcessResources>("processResources") {
    from("shaders/gl") { into("shaders/gl") }
}

val bundledMods = extensions.getByType<BundledModsExtension>()
bundledMods.runModsDir.set(rootProject.layout.projectDirectory.dir(".work/desktop-run/mods"))

val runClient = tasks.register<JavaExec>("runClient") {
    group = "application"
    description = "Runs the GPU-backed ModVoxel desktop client."
    dependsOn(tasks.named("prepareRunMods"))
    classpath = sourceSets["main"].runtimeClasspath
    mainClass.set("dev.modvoxel.desktop.DesktopMain")
    workingDir = rootProject.projectDir
    args(
        "--mods", bundledMods.runModsDir.get().asFile.relativeTo(rootProject.projectDir).invariantSeparatorsPath,
        "--backend", "opengl",
        "--width", "960",
        "--height", "540",
    )
}

tasks.named<JavaExec>("run") {
    dependsOn(tasks.named("prepareRunMods"))
    workingDir = rootProject.projectDir
    args(
        "--mods", bundledMods.runModsDir.get().asFile.relativeTo(rootProject.projectDir).invariantSeparatorsPath,
        "--backend", "opengl",
    )
}
