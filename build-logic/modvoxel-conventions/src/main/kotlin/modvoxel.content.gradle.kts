import dev.modvoxel.buildlogic.VerifyContentPacksTask
import dev.modvoxel.buildlogic.VerifyThemeOwnershipTask
import dev.modvoxel.buildlogic.VerifyVersionMetadataTask
import org.gradle.api.GradleException

val configuredContentTarget = providers.gradleProperty("modvoxel.contentTarget").orNull
    ?: throw GradleException("Missing required Gradle property 'modvoxel.contentTarget' (set it in gradle.properties)")
val configuredProductVersion = providers.gradleProperty("modvoxel.version").orNull
    ?: throw GradleException("Missing required Gradle property 'modvoxel.version' (set it in gradle.properties)")
val configuredVersionCode = providers.gradleProperty("modvoxel.versionCode").orNull
    ?: throw GradleException("Missing required Gradle property 'modvoxel.versionCode' (set it in gradle.properties)")
val configuredContentDir = rootProject.layout.projectDirectory.dir("content")
val configuredModulesDir = rootProject.layout.projectDirectory.dir("modules/mods")
val configuredModuleDescriptorFiles = rootProject.fileTree("modules/mods") {
    include("*/src/main/resources/modvoxel.mod.json")
}
val configuredModuleBuildFiles = rootProject.fileTree("modules/mods") {
    include("*/build.gradle.kts")
}
val configuredModuleProjectVersions = providers.provider {
    rootProject.subprojects.associate { it.path to it.version.toString() }
}

val verifyThemeOwnership = tasks.register<VerifyThemeOwnershipTask>("verifyThemeOwnership") {
    group = "verification"
    description = "校验活动目标的逐路径归属表（1311 方块、1686 物品、owner/status 与选择规则）。"
    contentDir.set(configuredContentDir)
    contentTarget.set(configuredContentTarget)
}

tasks.register<VerifyContentPacksTask>("verifyContentPacks") {
    group = "verification"
    description = "校验内容包清单、目标 profile、模块、描述符、依赖与版本 pin 一致性。"
    contentDir.set(configuredContentDir)
    modulesDir.set(configuredModulesDir)
    moduleDescriptorFiles.from(configuredModuleDescriptorFiles)
    moduleBuildFiles.from(configuredModuleBuildFiles)
    contentTarget.set(configuredContentTarget)
    productVersion.set(configuredProductVersion)
    moduleProjectVersions.set(configuredModuleProjectVersions)
    dependsOn(verifyThemeOwnership)
}

tasks.register<VerifyVersionMetadataTask>("verifyVersionMetadata") {
    group = "verification"
    description = "校验产品版本、独立包版本、目标 pin、描述符与 Android versionCode。"
    contentDir.set(configuredContentDir)
    modulesDir.set(configuredModulesDir)
    moduleDescriptorFiles.from(configuredModuleDescriptorFiles)
    moduleBuildFiles.from(configuredModuleBuildFiles)
    contentTarget.set(configuredContentTarget)
    productVersion.set(configuredProductVersion)
    versionCode.set(configuredVersionCode)
    moduleProjectVersions.set(configuredModuleProjectVersions)
}
