import dev.modvoxel.buildlogic.ValidateResourcesTask
import org.gradle.api.tasks.testing.Test
import org.gradle.api.tasks.testing.logging.TestExceptionFormat

val validateResources = tasks.register<ValidateResourcesTask>("validateResources") {
    group = "verification"
    description = "Validates JSON, TSV, PNG, SVG and SPIR-V files under module resource directories."
    resourceFiles.from(fileTree("src/main/resources"))
    resourceFiles.from(fileTree("src/test/resources"))
    resourceFiles.from(fileTree("src/testFixtures/resources"))
}
tasks.matching { it.name == "check" }.configureEach {
    dependsOn(validateResources)
}

tasks.withType<Test>().configureEach {
    useJUnitPlatform()
    testLogging {
        events("failed", "skipped")
        exceptionFormat = TestExceptionFormat.FULL
    }
    systemProperty("file.encoding", "UTF-8")
    systemProperty(
        "modvoxel.workDir",
        rootProject.layout.projectDirectory.dir(".work").asFile.absolutePath,
    )
}
