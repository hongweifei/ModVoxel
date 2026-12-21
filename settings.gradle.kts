pluginManagement {
    includeBuild("build-logic")
    repositories {
        gradlePluginPortal()
        google()
        mavenCentral()
    }
}

plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "modvoxel"

// 每个模块在物理上都位于 modules/ 下，而 Gradle 项目路径保持不变。
val moduleDirs = mapOf(
    "api" to "modules/api",
    "loader" to "modules/loader",
    "engine" to "modules/engine",
    "render-api" to "modules/render-api",
    "mods:kit" to "modules/mods/kit",
    "mods:base" to "modules/mods/base",
    "mods:color" to "modules/mods/color",
    "mods:copper" to "modules/mods/copper",
    "mods:wood" to "modules/mods/wood",
    "mods:stone" to "modules/mods/stone",
    "mods:deepslate" to "modules/mods/deepslate",
    "mods:tuff" to "modules/mods/tuff",
    "mods:dripstone" to "modules/mods/dripstone",
    "mods:nether_stone" to "modules/mods/nether_stone",
    "mods:sandstone" to "modules/mods/sandstone",
    "mods:ocean_blocks" to "modules/mods/ocean_blocks",
    "mods:end_blocks" to "modules/mods/end_blocks",
    "mods:amethyst" to "modules/mods/amethyst",
    "mods:sculk" to "modules/mods/sculk",
    "mods:earth" to "modules/mods/earth",
    "mods:minerals" to "modules/mods/minerals",
    "mods:equipment" to "modules/mods/equipment",
    "mods:farming" to "modules/mods/farming",
    "mods:flora" to "modules/mods/flora",
    "mods:workstations" to "modules/mods/workstations",
    "mods:biomes" to "modules/mods/biomes",
    "mods:deepfreeze" to "modules/mods/deepfreeze",
    "app" to "modules/app",
    "tools" to "modules/tools",
    "desktop" to "modules/desktop",
)

fun includeMapped(path: String, dir: String) {
    include(path)
    // 同时映射每个祖先项目（例如为 :mods:base 映射 :mods），
    // 避免 Gradle 按默认的根级目录查找。
    val segments = path.split(':')
    var prefix = ""
    segments.forEachIndexed { index, segment ->
        prefix = if (prefix.isEmpty()) segment else "$prefix:$segment"
        val dirSegments = dir.split('/')
        val keep = dirSegments.size - (segments.size - 1 - index)
        project(":$prefix").projectDir = file(dirSegments.take(keep).joinToString("/"))
    }
}

moduleDirs.forEach { (path, dir) -> includeMapped(path, dir) }

// 有条件包含的模块：存在于本仓库中，但由各自的构建脚本保护，
// 因此部分检出和并发模块开发仍然可配置。Android 还需要
// Android SDK 和 AGP 构建工具。
val conditionallyIncludedModuleDirs = mapOf(
    "client-core" to "modules/client-core",
    "network" to "modules/network",
    "android" to "modules/android",
)

conditionallyIncludedModuleDirs.forEach { (path, dir) ->
    if (file("$dir/build.gradle.kts").isFile) {
        includeMapped(path, dir)
    }
}
