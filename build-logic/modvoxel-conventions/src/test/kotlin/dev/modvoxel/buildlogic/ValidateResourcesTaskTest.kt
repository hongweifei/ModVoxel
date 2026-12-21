package dev.modvoxel.buildlogic

import org.gradle.api.GradleException
import org.gradle.testfixtures.ProjectBuilder
import org.junit.jupiter.api.Assertions.assertDoesNotThrow
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path

class ValidateResourcesTaskTest {

    @TempDir
    lateinit var tempDir: Path

    @Test
    fun acceptsValidJsonTsvPngSvgAndSpirvFiles() {
        val files = listOf(
            write("valid.json", """{"schemaVersion":1,"name":"value","nested":{"x":[true,null,3.5]}}""".toByteArray()),
            write("valid-shared-key.json", """{"a":{"x":1},"b":{"x":2}}""".toByteArray()),
            write("valid.tsv", "# comment\n\nkey\tvalue\n".toByteArray()),
            write("valid.png", byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0x00)),
            write("valid.svg", """<svg xmlns="http://www.w3.org/2000/svg"><rect width="1" height="1"/></svg>""".toByteArray()),
            write("valid.spv", spirvHeader()),
        )

        assertDoesNotThrow { taskFor(files).validateResources() }
    }

    @Test
    fun rejectsDuplicateJsonKeysWithFieldPathAndLocation() {
        val topLevel = write("duplicate-top.json", """{"a":1,"a":2}""".toByteArray())
        val nested = write("duplicate-nested.json", """{"outer":{"key":1,"key":2}}""".toByteArray())

        val failure = assertThrows<GradleException> {
            taskFor(listOf(topLevel, nested)).validateResources()
        }
        val message = failure.message.orEmpty()

        assertTrue(message.contains(topLevel.toString()))
        assertTrue(message.contains("/a"))
        assertTrue(message.contains(nested.toString()))
        assertTrue(message.contains("/outer/key"))
        assertTrue(message.contains("duplicate object key 'key'"))
        assertTrue(message.contains("invalid JSON"))
        assertTrue(message.contains("line "))
        assertTrue(message.contains("JSON pointer"))
    }

    @Test
    fun rejectsJsonWithTrailingContentEmptyDocumentAndInvalidUtf8() {
        val trailingJson = write("trailing.json", """{"a":1} {"b":2}""".toByteArray())
        val emptyJson = write("empty.json", ByteArray(0))
        val badUtf8Json = write("bad-utf8.json", byteArrayOf('{'.code.toByte(), '"'.code.toByte(), 'a'.code.toByte(), '"'.code.toByte(), ':'.code.toByte(), 0xC3.toByte(), 0x28, '}'.code.toByte()))
        val malformedSvg = write("malformed.svg", "<svg><rect></svg>".toByteArray())

        val failure = assertThrows<GradleException> {
            taskFor(listOf(trailingJson, emptyJson, badUtf8Json, malformedSvg)).validateResources()
        }
        val message = failure.message.orEmpty()

        assertTrue(message.contains(trailingJson.toString()))
        assertTrue(message.contains("invalid JSON"))
        assertTrue(message.contains("line "))
        assertTrue(message.contains(emptyJson.toString()))
        assertTrue(message.contains("empty JSON document"))
        assertTrue(message.contains(badUtf8Json.toString()))
        assertTrue(message.contains("invalid UTF-8"))
        assertTrue(message.contains(malformedSvg.toString()))
        assertTrue(message.contains("invalid SVG"))
    }

    @Test
    fun reportsTsvColumnBlankKeyDuplicateKeyWhitespaceUtf8AndBomErrors() {
        val columnMismatch = write("column-mismatch.tsv", "a\tb\nc\td\te\n".toByteArray())
        val blankKey = write("blank-key.tsv", "\tvalue\n".toByteArray())
        val duplicateKey = write("duplicate-key.tsv", "key\tone\nkey\ttwo\n".toByteArray())
        val noTab = write("no-tab.tsv", "single-column\n".toByteArray())
        val blankField = write("blank-field.tsv", "key\t \n".toByteArray())
        val leadingSpace = write("leading-space.tsv", " key\tvalue\n".toByteArray())
        val trailingSpace = write("trailing-space.tsv", "key\tvalue \n".toByteArray())
        val badUtf8 = write("bad-utf8.tsv", byteArrayOf('k'.code.toByte(), '\t'.code.toByte(), 0xC3.toByte(), 0x28))
        val embeddedBom = write("embedded-bom.tsv", "key\t\uFEFFvalue\n".toByteArray())

        val files = listOf(
            columnMismatch, blankKey, duplicateKey, noTab, blankField,
            leadingSpace, trailingSpace, badUtf8, embeddedBom,
        )
        val failure = assertThrows<GradleException> {
            taskFor(files).validateResources()
        }
        val message = failure.message.orEmpty()

        for (file in files) {
            assertTrue(message.contains(file.toString()), "Missing path for $file in: $message")
        }
        assertTrue(message.contains("expected 2 tab-separated columns, got 3"))
        assertTrue(message.contains("key must not be blank"))
        assertTrue(message.contains("duplicate key 'key' (first defined at line 1)"))
        assertTrue(message.contains("expected a tab-separated key and value"))
        assertTrue(message.contains("column 2 must not be blank"))
        assertTrue(message.contains("column 1 must not have leading or trailing whitespace"))
        assertTrue(message.contains("column 2 must not have leading or trailing whitespace"))
        assertTrue(message.contains("invalid UTF-8"))
        assertTrue(message.contains("unexpected byte-order mark"))
        assertTrue(message.contains(":2: unexpected byte-order mark") || message.contains(":1: unexpected byte-order mark"))
    }

    @Test
    fun allowsEmptyCommentOnlyAndExplicitOptionalColumnTsvFiles() {
        val files = listOf(
            write("empty.tsv", ByteArray(0)),
            write("comments-only.tsv", "# only comment\n\n   \n".toByteArray()),
            write("optional-columns.tsv", "key\tvalue\t\nkey2\tvalue2\t\n".toByteArray()),
            write("bom.tsv", byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()) + "key\tvalue\n".toByteArray()),
        )

        assertDoesNotThrow { taskFor(files).validateResources() }
    }

    private fun taskFor(files: List<Path>): ValidateResourcesTask {
        val project = ProjectBuilder.builder().withProjectDir(tempDir.toFile()).build()
        val task = project.tasks.register("validateResources", ValidateResourcesTask::class.java) {
            resourceFiles.from(files.map { it.toFile() })
        }
        return task.get()
    }

    private fun write(name: String, content: ByteArray): Path {
        val path = tempDir.resolve(name)
        Files.write(path, content)
        return path
    }

    private fun spirvHeader(): ByteArray {
        val bytes = ByteArray(20)
        bytes[0] = 0x03
        bytes[1] = 0x02
        bytes[2] = 0x23
        bytes[3] = 0x07
        return bytes
    }
}
