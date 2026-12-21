package dev.modvoxel.buildlogic

import org.gradle.api.GradleException
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path

class ContentPackCatalogTest {

    @TempDir
    lateinit var tempDir: Path

    @Test
    fun loadsCompleteTargetAndGeneratesDeterministicProfile() {
        val content = writeContent()
        val catalog = ContentPackCatalogLoader.load(content.toFile(), "26.4.1")

        assertEquals(23, catalog.packs.size)
        assertEquals(22, catalog.loadablePacks.size)
        assertEquals(1, catalog.libraryPacks.size)
        assertEquals("modvoxel.kit", catalog.libraryPacks.single().id)
        assertEquals("modvoxel.base", catalog.loadablePacks.first().id)
        assertTrue(catalog.packs.all { it.version == "0.1.0" })
        assertEquals(ContentTargetStatus.MIGRATION, catalog.target.status)
        assertEquals(ContentPackStatus.PARTIAL, catalog.pack("modvoxel.base")!!.status)
        assertEquals(ContentPackStatus.COMPLETE, catalog.pack("modvoxel.kit")!!.status)
        assertEquals(ContentPackStatus.PARTIAL, catalog.pack("modvoxel.color")!!.status)

        val profile = ContentPackCatalogLoader.generateProfileJson(catalog)
        assertTrue(profile.contains("\"target\": \"26.4.1\""))
        assertTrue(profile.contains("\"productVersion\": \"0.1.0\""))
        assertTrue(profile.contains("\"status\": \"migration\""))
        assertTrue(profile.contains("\"id\": \"modvoxel.base\""))
        assertTrue(profile.contains("\"id\": \"modvoxel.kit\""))
        assertTrue(profile.contains("\"kind\": \"LIBRARY\""))
        assertTrue(profile.contains("\"status\": \"partial\""))
    }

    @Test
    fun rejectsDuplicateFieldsUnknownFieldsAndPinMismatchWithFileAndPath() {
        val duplicate = writeContent()
        val baseFile = duplicate.resolve("packs/base.json")
        Files.writeString(baseFile, Files.readString(baseFile).replaceFirst("\"schema\": 1,", "\"schema\": 1, \"schema\": 1,"))
        val duplicateFailure = assertThrows<GradleException> {
            ContentPackCatalogLoader.load(duplicate.toFile(), "26.4.1")
        }
        assertTrue(duplicateFailure.message.orEmpty().contains(baseFile.toString()))
        assertTrue(duplicateFailure.message.orEmpty().contains("/schema"))
        assertTrue(duplicateFailure.message.orEmpty().contains("duplicate field"))

        val unknown = writeContent()
        val colorFile = unknown.resolve("packs/color.json")
        Files.writeString(colorFile, Files.readString(colorFile).replaceFirst("\"summary\":", "\"extra\": 1, \"summary\":"))
        val unknownFailure = assertThrows<GradleException> {
            ContentPackCatalogLoader.load(unknown.toFile(), "26.4.1")
        }
        assertTrue(unknownFailure.message.orEmpty().contains(colorFile.toString()))
        assertTrue(unknownFailure.message.orEmpty().contains("unknown field(s): extra"))

        val pin = writeContent()
        val targetFile = pin.resolve("targets/26.4.1.json")
        Files.writeString(targetFile, Files.readString(targetFile).replaceFirst("\"version\": \"0.1.0\"", "\"version\": \"0.2.0\""))
        val pinFailure = assertThrows<GradleException> {
            ContentPackCatalogLoader.load(pin.toFile(), "26.4.1")
        }
        assertTrue(pinFailure.message.orEmpty().contains(targetFile.toString()))
        assertTrue(pinFailure.message.orEmpty().contains("/packages/0/version"))
    }

    @Test
    fun rejectsMissingPackDependencyCycleAndInvalidLibraryReferences() {
        val missing = writeContent()
        Files.delete(missing.resolve("packs/tuff.json"))
        val missingFailure = assertThrows<GradleException> {
            ContentPackCatalogLoader.load(missing.toFile(), "26.4.1")
        }
        assertTrue(missingFailure.message.orEmpty().contains("missing manifest(s): tuff.json"))

        val cycle = writeContent()
        writePack(cycle, "color", "THEME", listOf("modvoxel.base", "modvoxel.copper"), listOf("modvoxel.kit"))
        writePack(cycle, "copper", "THEME", listOf("modvoxel.base", "modvoxel.color"), listOf("modvoxel.kit"))
        val cycleFailure = assertThrows<GradleException> {
            ContentPackCatalogLoader.load(cycle.toFile(), "26.4.1")
        }
        assertTrue(cycleFailure.message.orEmpty().contains("dependency cycle"))
        assertTrue(cycleFailure.message.orEmpty().contains("color"))

        val libraryInRequires = writeContent()
        writePack(libraryInRequires, "wood", "THEME", listOf("modvoxel.base", "modvoxel.kit"), listOf())
        val libraryFailure = assertThrows<GradleException> {
            ContentPackCatalogLoader.load(libraryInRequires.toFile(), "26.4.1")
        }
        assertTrue(libraryFailure.message.orEmpty().contains("must be listed in libraries"))
    }

    @Test
    fun validatesModulesDescriptorsAndRejectsOrphansAndVersionMismatch() {
        val content = writeContent()
        val modules = writeModules(content)
        val catalog = ContentPackCatalogLoader.load(content.toFile(), "26.4.1")
        val projectVersions = catalog.packs.associate { it.module to "0.1.0" }

        ContentPackCatalogLoader.validateContentPacks(
            catalog,
            content.toFile(),
            modules.toFile(),
            projectVersions,
            "0.1.0",
        )
        ContentPackCatalogLoader.validateVersionMetadata(
            catalog,
            content.toFile(),
            modules.toFile(),
            projectVersions,
            "0.1.0",
            "1",
        )

        val mismatchContent = writeContent()
        val mismatchModules = writeModules(mismatchContent)
        val descriptor = mismatchModules.resolve("color/src/main/resources/modvoxel.mod.json")
        Files.writeString(descriptor, Files.readString(descriptor).replaceFirst("\"0.1.0\"", "\"0.2.0\""))
        val mismatchCatalog = ContentPackCatalogLoader.load(mismatchContent.toFile(), "26.4.1")
        val mismatchFailure = assertThrows<GradleException> {
            ContentPackCatalogLoader.validateContentPacks(
                mismatchCatalog,
                mismatchContent.toFile(),
                mismatchModules.toFile(),
                projectVersions,
                "0.1.0",
            )
        }
        assertTrue(mismatchFailure.message.orEmpty().contains(descriptor.toString()))
        assertTrue(mismatchFailure.message.orEmpty().contains("/version"))
        assertTrue(mismatchFailure.message.orEmpty().contains("does not match pack version"))

        val orphanContent = writeContent()
        val orphanModules = writeModules(orphanContent)
        val orphanCatalog = ContentPackCatalogLoader.load(orphanContent.toFile(), "26.4.1")
        val orphan = orphanModules.resolve("tools/src/main/resources")
        Files.createDirectories(orphan)
        Files.writeString(orphan.resolve("modvoxel.mod.json"), descriptorJson("modvoxel.tools", "0.1.0", listOf("modvoxel.base")))
        Files.writeString(orphanModules.resolve("tools/build.gradle.kts"), "")
        val orphanFailure = assertThrows<GradleException> {
            ContentPackCatalogLoader.validateContentPacks(
                orphanCatalog,
                orphanContent.toFile(),
                orphanModules.toFile(),
                projectVersions,
                "0.1.0",
            )
        }
        assertTrue(orphanFailure.message.orEmpty().contains("orphan module"))
        assertTrue(orphanFailure.message.orEmpty().contains(":mods:tools"))

        val kitContent = writeContent()
        val kitModules = writeModules(kitContent)
        val kitCatalog = ContentPackCatalogLoader.load(kitContent.toFile(), "26.4.1")
        val kitDescriptor = kitModules.resolve("kit/src/main/resources/modvoxel.mod.json")
        Files.createDirectories(kitDescriptor.parent)
        Files.writeString(kitDescriptor, descriptorJson("modvoxel.kit", "0.1.0", emptyList()))
        val kitFailure = assertThrows<GradleException> {
            ContentPackCatalogLoader.validateContentPacks(
                kitCatalog,
                kitContent.toFile(),
                kitModules.toFile(),
                projectVersions,
                "0.1.0",
            )
        }
        assertTrue(kitFailure.message.orEmpty().contains("LIBRARY pack"))
        assertFalse(kitFailure.message.orEmpty().isBlank())
    }

    @Test
    fun generatesBundledModsJsonForLoadablePacksOnlyAndValidatesDescriptors() {
        val content = writeContent()
        val modules = writeModules(content)
        val catalog = ContentPackCatalogLoader.load(content.toFile(), "26.4.1")
        val descriptors = catalog.loadablePacks.map { pack ->
            modules.resolve("${pack.id.removePrefix("modvoxel.")}/src/main/resources/modvoxel.mod.json").toFile()
        }
        val json = ContentPackCatalogLoader.generateBundledModsJson(content.toFile(), "26.4.1", descriptors)
        assertTrue(json.contains("\"id\": \"modvoxel.base\""))
        assertTrue(json.contains("\"id\": \"modvoxel.color\""))
        assertFalse(json.contains("\"id\": \"modvoxel.kit\""))
        assertEquals(22, Regex("\"schemaVersion\"").findAll(json).count())

        val broken = writeModules(content)
        val colorDescriptor = broken.resolve("color/src/main/resources/modvoxel.mod.json")
        Files.writeString(colorDescriptor, Files.readString(colorDescriptor).replaceFirst("\"0.1.0\"", "\"9.9.9\""))
        val brokenDescriptors = catalog.loadablePacks.map { pack ->
            broken.resolve("${pack.id.removePrefix("modvoxel.")}/src/main/resources/modvoxel.mod.json").toFile()
        }
        val failure = assertThrows<GradleException> {
            ContentPackCatalogLoader.generateBundledModsJson(content.toFile(), "26.4.1", brokenDescriptors)
        }
        assertTrue(failure.message.orEmpty().contains(colorDescriptor.toString()))
        assertTrue(failure.message.orEmpty().contains("/version"))
    }

    @Test
    fun enforcesTargetStatusSelectionRulesInsteadOfPassingUnconditionally() {
        val placeholderSelected = writeContent()
        writePack(placeholderSelected, "color", "THEME", listOf("modvoxel.base"), listOf("modvoxel.kit"), status = "placeholder")
        val placeholderFailure = assertThrows<GradleException>("placeholder selection") {
            ContentPackCatalogLoader.load(placeholderSelected.toFile(), "26.4.1")
        }
        assertTrue(placeholderFailure.message.orEmpty().contains("must not select placeholder THEME pack 'modvoxel.color'"))

        val completeWithPartial = writeContent("complete")
        val completeFailure = assertThrows<GradleException>("complete with partial") {
            ContentPackCatalogLoader.load(completeWithPartial.toFile(), "26.4.1")
        }
        assertTrue(completeFailure.message.orEmpty().contains("cannot select THEME pack 'modvoxel.color' with status 'partial'"))

        val complete = writeContent("complete")
        ContentPackCatalogLoader.EXPECTED_PACK_NAMES.filter { it != "base" && it != "kit" }.forEach { name ->
            writePack(complete, name, "THEME", listOf("modvoxel.base"), listOf("modvoxel.kit"), status = "complete")
        }
        val completeCatalog = ContentPackCatalogLoader.load(complete.toFile(), "26.4.1")
        assertEquals(ContentTargetStatus.COMPLETE, completeCatalog.target.status)
        assertEquals(22, completeCatalog.loadablePacks.size)

        val missingMigration = writeContent()
        val targetFile = missingMigration.resolve("targets/26.4.1.json")
        Files.writeString(
            targetFile,
            Files.readString(targetFile).replaceFirst("{\"id\": \"modvoxel.color\", \"version\": \"0.1.0\"},\n", ""),
        )
        val missingFailure = assertThrows<GradleException>("missing migration pin") {
            ContentPackCatalogLoader.load(missingMigration.toFile(), "26.4.1")
        }
        assertTrue(missingFailure.message.orEmpty().contains("must select non-placeholder THEME pack 'modvoxel.color'"))
    }

    @Test
    fun validatesOwnershipTableStructureCountsUniquenessAndOwnerRules() {
        val content = writeContent()
        val catalog = ContentPackCatalogLoader.load(content.toFile(), "26.4.1")
        val summary = ContentPackCatalogLoader.validateThemeOwnership(catalog, content.toFile())
        assertEquals(1311, summary.blockCount)
        assertEquals(1686, summary.itemCount)
        assertEquals(1, summary.themeBlocks)
        assertEquals(1, summary.themeItems)
        assertEquals(1310, summary.placeholderBlocks)
        assertEquals(1685, summary.placeholderItems)
        assertEquals(1, summary.blockOwners["modvoxel.color"])
        assertEquals(1, summary.itemOwners["modvoxel.color"])

        val missing = writeContent()
        Files.delete(missing.resolve("ownership/26.4.1.tsv"))
        val missingFailure = assertThrows<GradleException> {
            ContentPackCatalogLoader.validateThemeOwnership(
                ContentPackCatalogLoader.load(missing.toFile(), "26.4.1"),
                missing.toFile(),
            )
        }
        assertTrue(missingFailure.message.orEmpty().contains("ownership table does not exist"))

        val short = writeContent()
        val shortFile = short.resolve("ownership/26.4.1.tsv")
        val shortLines = Files.readAllLines(shortFile).toMutableList()
        shortLines.removeAt(shortLines.lastIndex)
        Files.writeString(shortFile, shortLines.joinToString("\n") + "\n")
        val shortFailure = assertThrows<GradleException> {
            ContentPackCatalogLoader.validateThemeOwnership(
                ContentPackCatalogLoader.load(short.toFile(), "26.4.1"),
                short.toFile(),
            )
        }
        assertTrue(shortFailure.message.orEmpty().contains("expected 1686 official item paths, found 1685"))

        val duplicate = writeContent()
        val duplicateFile = duplicate.resolve("ownership/26.4.1.tsv")
        val duplicateLines = Files.readAllLines(duplicateFile).toMutableList()
        duplicateLines[2] = duplicateLines[1]
        Files.writeString(duplicateFile, duplicateLines.joinToString("\n") + "\n")
        val duplicateFailure = assertThrows<GradleException> {
            ContentPackCatalogLoader.validateThemeOwnership(
                ContentPackCatalogLoader.load(duplicate.toFile(), "26.4.1"),
                duplicate.toFile(),
            )
        }
        assertTrue(duplicateFailure.message.orEmpty().contains("duplicate ownership entry"))

        val badPlaceholder = writeContent()
        val badPlaceholderFile = badPlaceholder.resolve("ownership/26.4.1.tsv")
        val badPlaceholderLines = Files.readAllLines(badPlaceholderFile).toMutableList()
        badPlaceholderLines[2] = "block\tpath_1\tmodvoxel.color\tplaceholder"
        Files.writeString(badPlaceholderFile, badPlaceholderLines.joinToString("\n") + "\n")
        val placeholderFailure = assertThrows<GradleException> {
            ContentPackCatalogLoader.validateThemeOwnership(
                ContentPackCatalogLoader.load(badPlaceholder.toFile(), "26.4.1"),
                badPlaceholder.toFile(),
            )
        }
        assertTrue(placeholderFailure.message.orEmpty().contains("placeholder owner must be CORE pack 'modvoxel.base'"))

        val badTheme = writeContent()
        val badThemeFile = badTheme.resolve("ownership/26.4.1.tsv")
        val badThemeLines = Files.readAllLines(badThemeFile).toMutableList()
        badThemeLines[1] = "block\toak_log\tmodvoxel.ghost\ttheme"
        Files.writeString(badThemeFile, badThemeLines.joinToString("\n") + "\n")
        val themeFailure = assertThrows<GradleException> {
            ContentPackCatalogLoader.validateThemeOwnership(
                ContentPackCatalogLoader.load(badTheme.toFile(), "26.4.1"),
                badTheme.toFile(),
            )
        }
        assertTrue(themeFailure.message.orEmpty().contains("unknown owner package 'modvoxel.ghost'"))
    }

    @Test
    fun acceptsIndependentPackSemVerWhileKeepingProductVersionSeparate() {
        val content = writeContent()
        writePack(content, "color", "THEME", listOf("modvoxel.base"), listOf("modvoxel.kit"), version = "0.2.0")
        val targetFile = content.resolve("targets/26.4.1.json")
        Files.writeString(
            targetFile,
            Files.readString(targetFile).replaceFirst(
                "{\"id\": \"modvoxel.color\", \"version\": \"0.1.0\"}",
                "{\"id\": \"modvoxel.color\", \"version\": \"0.2.0\"}",
            ),
        )
        val catalog = ContentPackCatalogLoader.load(content.toFile(), "26.4.1")
        val modules = writeModules(content)
        val projectVersions = catalog.packs.associate { pack -> pack.module to "0.1.0" }
        ContentPackCatalogLoader.validateContentPacks(
            catalog,
            content.toFile(),
            modules.toFile(),
            projectVersions,
            "0.1.0",
        )
        ContentPackCatalogLoader.validateVersionMetadata(
            catalog,
            content.toFile(),
            modules.toFile(),
            projectVersions,
            "0.1.0",
            "1",
        )

        val wrongProjectVersions = projectVersions + (":mods:color" to "0.2.0")
        val mismatch = assertThrows<GradleException> {
            ContentPackCatalogLoader.validateVersionMetadata(
                catalog,
                content.toFile(),
                modules.toFile(),
                wrongProjectVersions,
                "0.1.0",
                "1",
            )
        }
        assertTrue(mismatch.message.orEmpty().contains("does not match product version '0.1.0'"))
    }

    private fun writeContent(targetStatus: String = "migration"): Path {
        val content = tempDir.resolve("content")
        Files.createDirectories(content.resolve("packs"))
        Files.createDirectories(content.resolve("targets"))
        ContentPackCatalogLoader.EXPECTED_PACK_NAMES.forEach { name ->
            when (name) {
                "base" -> writePack(content, name, "CORE", emptyList(), listOf("modvoxel.kit"))
                "kit" -> writePack(content, name, "LIBRARY", emptyList(), emptyList())
                else -> writePack(content, name, "THEME", listOf("modvoxel.base"), listOf("modvoxel.kit"))
            }
        }
        val pins = ContentPackCatalogLoader.EXPECTED_PACK_NAMES.joinToString(",\n") { name ->
            "    {\"id\": \"modvoxel.$name\", \"version\": \"0.1.0\"}"
        }
        Files.writeString(
            content.resolve("targets/26.4.1.json"),
            """
            {
              "schema": 1,
              "target": "26.4.1",
              "displayName": "Test target",
              "productVersion": "0.1.0",
              "status": "$targetStatus",
              "packages": [
            $pins
              ]
            }
            """.trimIndent(),
        )
        writeOwnership(content)
        return content
    }

    private fun writeOwnership(content: Path) {
        val rows = mutableListOf("# registry\tpath\towner\tstatus")
        rows.add("block\toak_log\tmodvoxel.color\ttheme")
        for (index in 1 until 1311) {
            rows.add("block\tblock_$index\tmodvoxel.base\tplaceholder")
        }
        rows.add("item\tapple\tmodvoxel.color\ttheme")
        for (index in 1 until 1686) {
            rows.add("item\titem_$index\tmodvoxel.base\tplaceholder")
        }
        val ownershipDir = content.resolve("ownership")
        Files.createDirectories(ownershipDir)
        Files.writeString(ownershipDir.resolve("26.4.1.tsv"), rows.joinToString("\n") + "\n")
    }

    private fun writePack(
        content: Path,
        name: String,
        kind: String,
        requires: List<String>,
        libraries: List<String>,
        status: String? = null,
        version: String = "0.1.0",
    ) {
        val effectiveStatus = status ?: when (kind) {
            "CORE" -> "partial"
            "LIBRARY" -> "complete"
            else -> "partial"
        }
        val scopes = when (kind) {
            "CORE" -> listOf("core")
            "LIBRARY" -> listOf("library")
            else -> listOf(name)
        }
        val origins = if (kind == "THEME") listOf("1.0") else emptyList()
        val jsonRequires = requires.joinToString(", ") { "\"$it\"" }
        val jsonLibraries = libraries.joinToString(", ") { "\"$it\"" }
        val jsonScopes = scopes.joinToString(", ") { "\"$it\"" }
        val jsonOrigins = origins.joinToString(", ") { "\"$it\"" }
        Files.writeString(
            content.resolve("packs/$name.json"),
            """
            {
              "schema": 1,
              "id": "modvoxel.$name",
              "module": ":mods:$name",
              "kind": "$kind",
              "status": "$effectiveStatus",
              "version": "$version",
              "summary": "Fixture $name",
              "requires": [$jsonRequires],
              "libraries": [$jsonLibraries],
              "contentScopes": [$jsonScopes],
              "originUpdates": [$jsonOrigins],
              "gameVersions": ["26.4.1"]
            }
            """.trimIndent(),
        )
    }

    private fun writeModules(content: Path): Path {
        val catalog = ContentPackCatalogLoader.load(content.toFile(), "26.4.1")
        val modules = tempDir.resolve("modules/mods")
        catalog.packs.forEach { pack ->
            val name = pack.id.removePrefix("modvoxel.")
            val moduleDir = modules.resolve(name)
            Files.createDirectories(moduleDir)
            Files.writeString(moduleDir.resolve("build.gradle.kts"), "")
            if (pack.kind != ContentPackKind.LIBRARY) {
                val descriptor = moduleDir.resolve("src/main/resources/modvoxel.mod.json")
                Files.createDirectories(descriptor.parent)
                Files.writeString(descriptor, descriptorJson(pack.id, pack.version, pack.requires))
            }
        }
        return modules
    }

    private fun descriptorJson(id: String, version: String, dependencies: List<String>): String {
        val deps = dependencies.joinToString(", ") {
            "{\"id\":\"$it\",\"version\":\"*\"}"
        }
        return """
            {
              "schemaVersion": 1,
              "id": "$id",
              "name": "Fixture",
              "version": "$version",
              "description": "Fixture descriptor",
              "entrypoints": ["fixture.Entry"],
              "dependencies": [$deps],
              "optionalDependencies": []
            }
        """.trimIndent()
    }
}
