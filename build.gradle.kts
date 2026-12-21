plugins {
    base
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

val bundledModDescriptorFiles = fileTree("modules/mods") {
    include("*/src/main/resources/modvoxel.mod.json")
}

tasks.register("verifyVersionMetadata") {
    group = "verification"
    description = "Verifies that every bundled modvoxel.mod.json version matches modvoxel.version."
    inputs.property("modvoxel.version", modvoxelVersion)
    inputs.files(bundledModDescriptorFiles)
    doLast {
        val descriptorFiles = bundledModDescriptorFiles.files.sortedBy { it.path }
        if (descriptorFiles.isEmpty()) {
            throw GradleException("No bundled modvoxel.mod.json files found under modules/mods")
        }
        val versionLine = Regex("""^\s*"version"\s*:\s*"([^"]*)"\s*,?\s*$""")
        for (file in descriptorFiles) {
            var found: Pair<Int, String>? = null
            file.useLines { lines ->
                lines.forEachIndexed { index, line ->
                    if (found == null) {
                        val match = versionLine.matchEntire(line)
                        if (match != null) {
                            found = (index + 1) to match.groupValues[1]
                        }
                    }
                }
            }
            val (lineNumber, version) = found
                ?: throw GradleException("${file.relativeTo(rootDir)}:1: missing top-level \"version\" field")
            if (version != modvoxelVersion) {
                throw GradleException(
                    "${file.relativeTo(rootDir)}:$lineNumber: version \"$version\" does not match modvoxel.version \"$modvoxelVersion\"",
                )
            }
        }
    }
}

tasks.register<Exec>("installGitHooks") {
    group = "verification"
    description = "Configures git to use the repository's .githooks directory."
    workingDir = rootDir
    commandLine("git", "config", "core.hooksPath", ".githooks")
}
