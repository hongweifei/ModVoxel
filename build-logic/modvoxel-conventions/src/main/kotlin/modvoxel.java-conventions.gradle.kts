import dev.modvoxel.buildlogic.ValidateResourcesTask
import org.gradle.api.plugins.JavaPluginExtension
import org.gradle.api.tasks.compile.JavaCompile
import org.gradle.api.tasks.testing.Test
import org.gradle.api.tasks.testing.logging.TestExceptionFormat
import org.gradle.jvm.toolchain.JavaLanguageVersion

plugins.withId("java") {
    extensions.configure<JavaPluginExtension> {
        toolchain.languageVersion.set(JavaLanguageVersion.of(25))
    }

    tasks.withType<JavaCompile>().configureEach {
        options.encoding = "UTF-8"
        options.release.set(25)
        options.compilerArgs.addAll(listOf("-Xlint:all,-serial", "-parameters"))
    }

    val validateResources = tasks.register<ValidateResourcesTask>("validateResources") {
        group = "verification"
        description = "Validates JSON, TSV, PNG, SVG and SPIR-V files under module resource directories."
        resourceFiles.from(fileTree("src/main/resources"))
        resourceFiles.from(fileTree("src/test/resources"))
        resourceFiles.from(fileTree("src/testFixtures/resources"))
    }
    tasks.named("check") {
        dependsOn(validateResources)
    }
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
