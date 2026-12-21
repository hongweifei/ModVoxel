package dev.modvoxel.buildlogic

import com.google.gson.JsonParseException
import com.google.gson.Strictness
import com.google.gson.stream.JsonReader
import com.google.gson.stream.JsonToken
import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.xml.sax.Attributes
import org.xml.sax.InputSource
import org.xml.sax.SAXException
import org.xml.sax.helpers.DefaultHandler
import java.io.File
import java.io.IOException
import java.io.StringReader
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.CodingErrorAction
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.util.Locale
import javax.xml.parsers.ParserConfigurationException
import javax.xml.parsers.SAXParserFactory

/**
 * 校验模块资源目录中可直接检查的文本与二进制格式。
 *
 * <p>JSON 通过严格 [JsonReader] 递归解析，拒绝重复对象键、尾随内容、空文档与非法 UTF-8，
 * 错误报告文件路径、行列号与 JSON 指针字段路径。TSV 执行严格 UTF-8 解码，支持文件开头的
 * 可选 BOM；空白行和以 {@code #} 开头的行跳过，数据行列数必须与首行数据一致，键非空且唯一，
 * 字段不得仅含空白或包含首尾空白；显式空字段作为未设置的可选列保留，空文件或仅含注释/空行的
 * 文件视为合法空表。PNG 检查文件签名；SVG 使用禁用外部实体的 SAX 解析器确认根元素为
 * {@code svg}；SPIR-V 检查长度、字对齐和十六进制魔数 {@code 0x07230203}。扩展名匹配不区分
 * 大小写，其他扩展名保持原样不参与检查。错误按文件汇总，存在任何失败时任务以明确路径列表
 * 快速失败。</p>
 */
abstract class ValidateResourcesTask : DefaultTask() {

    /** 待校验的资源文件集合；包含模块主资源、测试资源与测试夹具资源。 */
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val resourceFiles: ConfigurableFileCollection

    @TaskAction
    fun validateResources() {
        val failures = mutableListOf<String>()
        resourceFiles.files.sortedBy { it.path }.forEach { file ->
            validateFile(file, failures)
        }
        if (failures.isNotEmpty()) {
            throw GradleException(
                "Resource validation failed with ${failures.size} problem(s):\n" +
                    failures.joinToString("\n") { "  - $it" },
            )
        }
    }

    private fun validateFile(file: File, failures: MutableList<String>) {
        val path = file.path
        when (file.extension.lowercase(Locale.ROOT)) {
            "tsv" -> validateTsv(file, path, failures)
            "json" -> validateJson(file, path, failures)
            "png" -> validatePng(file, path, failures)
            "svg" -> validateSvg(file, path, failures)
            "spv" -> validateSpirv(file, path, failures)
            else -> Unit
        }
    }

    private fun validateTsv(file: File, path: String, failures: MutableList<String>) {
        val text = readUtf8(file, path, failures) ?: return
        val normalized = text.removePrefix("\uFEFF")
        val embeddedBom = normalized.indexOf('\uFEFF')
        if (embeddedBom >= 0) {
            failures += "$path:${lineNumberAt(normalized, embeddedBom)}: unexpected byte-order mark inside TSV content"
            return
        }
        val keys = HashMap<String, Int>()
        var expectedColumns: Int? = null
        splitLines(normalized).forEachIndexed { index, line ->
            val lineNumber = index + 1
            if (line.isBlank() || line.startsWith("#")) {
                return@forEachIndexed
            }
            val fields = splitTsvFields(line)
            if (fields.size < 2) {
                failures += "$path:$lineNumber: expected a tab-separated key and value"
            }
            val expected = expectedColumns
            if (expected == null) {
                expectedColumns = fields.size
            } else if (fields.size != expected) {
                failures += "$path:$lineNumber: expected $expected tab-separated columns, got ${fields.size}"
            }
            fields.forEachIndexed { columnIndex, field ->
                if (field.isEmpty()) {
                    return@forEachIndexed
                }
                if (field.isBlank()) {
                    failures += "$path:$lineNumber: column ${columnIndex + 1} must not be blank"
                } else if (field != field.trim()) {
                    failures += "$path:$lineNumber: column ${columnIndex + 1} must not have leading or trailing whitespace"
                }
            }
            val key = fields[0]
            if (key.isEmpty()) {
                failures += "$path:$lineNumber: key must not be blank"
            } else {
                val previous = keys.putIfAbsent(key, lineNumber)
                if (previous != null) {
                    failures += "$path:$lineNumber: duplicate key '$key' (first defined at line $previous)"
                }
            }
        }
    }

    private fun validateJson(file: File, path: String, failures: MutableList<String>) {
        val text = readUtf8(file, path, failures) ?: return
        val normalized = text.removePrefix("\uFEFF")
        if (normalized.isBlank()) {
            failures += "$path: invalid JSON (empty JSON document)"
            return
        }
        try {
            JsonReader(StringReader(normalized)).use { reader ->
                reader.setStrictness(Strictness.STRICT)
                try {
                    validateJsonValue(reader, "")
                    if (reader.peek() != JsonToken.END_DOCUMENT) {
                        throw JsonParseException("unexpected trailing content after top-level value")
                    }
                } catch (failure: JsonParseException) {
                    failures += jsonFailure(path, reader, failure)
                } catch (failure: IOException) {
                    failures += jsonFailure(path, reader, failure)
                }
            }
        } catch (failure: IOException) {
            failures += "$path: invalid JSON (${failure.message ?: failure.javaClass.simpleName})"
        }
    }

    private fun validateJsonValue(reader: JsonReader, pointer: String) {
        when (reader.peek()) {
            JsonToken.BEGIN_OBJECT -> {
                reader.beginObject()
                val keys = HashSet<String>()
                while (reader.hasNext()) {
                    val name = reader.nextName()
                    val childPointer = jsonPointer(pointer, name)
                    if (!keys.add(name)) {
                        throw JsonParseException("duplicate object key '$name' at JSON pointer '$childPointer'")
                    }
                    validateJsonValue(reader, childPointer)
                }
                reader.endObject()
            }
            JsonToken.BEGIN_ARRAY -> {
                reader.beginArray()
                var index = 0
                while (reader.hasNext()) {
                    validateJsonValue(reader, jsonPointer(pointer, index.toString()))
                    index++
                }
                reader.endArray()
            }
            JsonToken.STRING -> reader.nextString()
            JsonToken.NUMBER -> reader.nextString()
            JsonToken.BOOLEAN -> reader.nextBoolean()
            JsonToken.NULL -> reader.nextNull()
            JsonToken.END_DOCUMENT -> throw JsonParseException("empty JSON document")
            else -> throw JsonParseException("unexpected JSON token ${reader.peek()}")
        }
    }

    private fun jsonPointer(parent: String, token: String): String {
        val escaped = token.replace("~", "~0").replace("/", "~1")
        return if (parent.isEmpty()) "/$escaped" else "$parent/$escaped"
    }

    private fun jsonFailure(path: String, reader: JsonReader, failure: Exception): String {
        val detail = failure.message ?: failure.javaClass.simpleName
        return "$path: invalid JSON: $detail [$reader]"
    }

    private fun validatePng(file: File, path: String, failures: MutableList<String>) {
        val bytes = try {
            Files.readAllBytes(file.toPath())
        } catch (failure: IOException) {
            failures += "$path: failed to read PNG (${failure.message ?: failure.javaClass.simpleName})"
            return
        }
        if (bytes.size < PNG_SIGNATURE.size || !bytes.copyOfRange(0, PNG_SIGNATURE.size).contentEquals(PNG_SIGNATURE)) {
            failures += "$path: invalid PNG signature"
        }
    }

    private fun validateSvg(file: File, path: String, failures: MutableList<String>) {
        try {
            val factory = SAXParserFactory.newInstance()
            factory.isNamespaceAware = true
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
            factory.setFeature("http://xml.org/sax/features/external-general-entities", false)
            factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false)
            val parser = factory.newSAXParser()
            val rootHandler = object : DefaultHandler() {
                private var seenRoot = false

                override fun startElement(uri: String?, localName: String?, qName: String?, attributes: Attributes?) {
                    if (seenRoot) {
                        return
                    }
                    seenRoot = true
                    val name = localName?.takeIf { it.isNotEmpty() } ?: qName ?: ""
                    if (name != "svg") {
                        throw SAXException("root element is <$name>, expected <svg>")
                    }
                }
            }
            Files.newInputStream(file.toPath()).use { stream ->
                parser.parse(InputSource(stream).apply { systemId = file.toURI().toString() }, rootHandler)
            }
        } catch (failure: SAXException) {
            failures += "$path: invalid SVG (${failure.message ?: failure.javaClass.simpleName})"
        } catch (failure: ParserConfigurationException) {
            failures += "$path: invalid SVG (${failure.message ?: failure.javaClass.simpleName})"
        } catch (failure: IOException) {
            failures += "$path: invalid SVG (${failure.message ?: failure.javaClass.simpleName})"
        }
    }

    private fun validateSpirv(file: File, path: String, failures: MutableList<String>) {
        val bytes = try {
            Files.readAllBytes(file.toPath())
        } catch (failure: IOException) {
            failures += "$path: failed to read SPIR-V (${failure.message ?: failure.javaClass.simpleName})"
            return
        }
        if (bytes.size < 20 || bytes.size % 4 != 0) {
            failures += "$path: invalid SPIR-V size ${bytes.size}; expected at least 20 bytes and 4-byte alignment"
            return
        }
        val magic = (bytes[0].toInt() and 0xFF) or
            ((bytes[1].toInt() and 0xFF) shl 8) or
            ((bytes[2].toInt() and 0xFF) shl 16) or
            ((bytes[3].toInt() and 0xFF) shl 24)
        if (magic != 0x07230203) {
            failures += "$path: invalid SPIR-V magic 0x${magic.toUInt().toString(16).padStart(8, '0')}; " +
                "expected 0x07230203"
        }
    }

    private fun splitTsvFields(line: String): List<String> {
        val fields = ArrayList<String>()
        var start = 0
        while (true) {
            val tab = line.indexOf('\t', start)
            if (tab < 0) {
                fields.add(line.substring(start))
                return fields
            }
            fields.add(line.substring(start, tab))
            start = tab + 1
        }
    }

    private fun splitLines(text: String): List<String> {
        val lines = ArrayList<String>()
        var start = 0
        var index = 0
        while (index < text.length) {
            val current = text[index]
            if (current == '\r' || current == '\n') {
                lines.add(text.substring(start, index))
                if (current == '\r' && index + 1 < text.length && text[index + 1] == '\n') {
                    index++
                }
                index++
                start = index
            } else {
                index++
            }
        }
        lines.add(text.substring(start))
        return lines
    }

    private fun lineNumberAt(text: String, offset: Int): Int {
        var line = 1
        var index = 0
        while (index < offset) {
            val current = text[index]
            if (current == '\n' || (current == '\r' && (index + 1 >= text.length || text[index + 1] != '\n'))) {
                line++
            }
            index++
        }
        return line
    }

    private fun readUtf8(file: File, path: String, failures: MutableList<String>): String? {
        val bytes = try {
            Files.readAllBytes(file.toPath())
        } catch (failure: IOException) {
            failures += "$path: failed to read file (${failure.message ?: failure.javaClass.simpleName})"
            return null
        }
        return try {
            StandardCharsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(bytes))
                .toString()
        } catch (failure: CharacterCodingException) {
            failures += "$path: invalid UTF-8 (${failure.message ?: failure.javaClass.simpleName})"
            null
        }
    }

    private companion object {
        val PNG_SIGNATURE = byteArrayOf(
            0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A,
        )
    }
}
