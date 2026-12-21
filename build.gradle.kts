plugins {
    base
    id("modvoxel.content")
}

val modvoxelVersion = providers.gradleProperty("modvoxel.version").orNull
    ?: throw GradleException(
        "Missing required Gradle property 'modvoxel.version' (set it in gradle.properties)",
    )
val semanticVersionPattern = Regex(
    "(0|[1-9][0-9]*)\\.(0|[1-9][0-9]*)\\.(0|[1-9][0-9]*)(?:-([0-9A-Za-z-]+(?:\\.[0-9A-Za-z-]+)*))?",
)
val semanticVersionMatch = semanticVersionPattern.matchEntire(modvoxelVersion)
    ?: throw GradleException(
        "Invalid modvoxel.version '$modvoxelVersion': expected major.minor.patch[-prerelease]",
    )
for (component in 1..3) {
    if (semanticVersionMatch.groupValues[component].toIntOrNull() == null) {
        throw GradleException("Invalid modvoxel.version '$modvoxelVersion': core component is too large")
    }
}
val prerelease = semanticVersionMatch.groupValues[4]
if (prerelease.isNotEmpty()) {
    for (identifier in prerelease.split('.')) {
        if (identifier.length > 1 && identifier.first() == '0' && identifier.all { it in '0'..'9' }) {
            throw GradleException(
                "Invalid modvoxel.version '$modvoxelVersion': numeric prerelease identifiers must not have leading zeros",
            )
        }
    }
}

val modvoxelVersionCode = providers.gradleProperty("modvoxel.versionCode").orNull
    ?: throw GradleException(
        "Missing required Gradle property 'modvoxel.versionCode' (set it in gradle.properties)",
    )
val modvoxelVersionCodeValue = modvoxelVersionCode.toIntOrNull()
if (modvoxelVersionCodeValue == null || modvoxelVersionCodeValue <= 0) {
    throw GradleException(
        "Invalid modvoxel.versionCode '$modvoxelVersionCode': expected a positive integer",
    )
}

allprojects {
    group = "dev.modvoxel"
    version = modvoxelVersion
}

tasks.register<Exec>("installGitHooks") {
    group = "verification"
    description = "Configures git to use the repository's .githooks directory."
    workingDir = rootDir
    commandLine("git", "config", "core.hooksPath", ".githooks")
}
