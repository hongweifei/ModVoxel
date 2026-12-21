package dev.modvoxel.buildlogic

import com.google.gson.JsonParseException
import com.google.gson.Strictness
import com.google.gson.stream.JsonReader
import com.google.gson.stream.JsonToken
import org.gradle.api.GradleException
import java.io.IOException
import java.io.StringReader

/** 严格 JSON 值树；拒绝重复字段并保留字段路径。 */
internal sealed interface StrictJsonValue

internal data class StrictJsonObject(val values: Map<String, StrictJsonValue>) : StrictJsonValue

internal data class StrictJsonArray(val values: List<StrictJsonValue>) : StrictJsonValue

internal data class StrictJsonString(val value: String) : StrictJsonValue

internal data class StrictJsonNumber(val text: String) : StrictJsonValue

internal data class StrictJsonBoolean(val value: Boolean) : StrictJsonValue

internal data object StrictJsonNull : StrictJsonValue

/** 严格 JSON 解析器，使用 Gson 严格词法分析并显式拒绝重复对象字段。 */
internal object StrictJson {

    fun parse(text: String, source: String): StrictJsonValue {
        val reader = JsonReader(StringReader(text))
        reader.setStrictness(Strictness.STRICT)
        try {
            val value = read(reader, source, "")
            if (reader.peek() != JsonToken.END_DOCUMENT) {
                throw GradleException("$source: ${displayPath("")}: trailing content after top-level value [$reader]")
            }
            return value
        } catch (failure: JsonParseException) {
            throw GradleException(
                "$source: invalid JSON: ${failure.message ?: failure.javaClass.simpleName} [$reader]",
                failure,
            )
        } catch (failure: IOException) {
            throw GradleException(
                "$source: invalid JSON: ${failure.message ?: failure.javaClass.simpleName} [$reader]",
                failure,
            )
        }
    }

    private fun read(reader: JsonReader, source: String, path: String): StrictJsonValue {
        return when (reader.peek()) {
            JsonToken.BEGIN_OBJECT -> {
                reader.beginObject()
                val values = LinkedHashMap<String, StrictJsonValue>()
                while (reader.hasNext()) {
                    val name = reader.nextName()
                    val childPath = pointer(path, name)
                    if (values.containsKey(name)) {
                        throw GradleException("$source: $childPath: duplicate field '$name' [$reader]")
                    }
                    values[name] = read(reader, source, childPath)
                }
                reader.endObject()
                StrictJsonObject(values)
            }
            JsonToken.BEGIN_ARRAY -> {
                reader.beginArray()
                val values = ArrayList<StrictJsonValue>()
                var index = 0
                while (reader.hasNext()) {
                    values += read(reader, source, pointer(path, index.toString()))
                    index++
                }
                reader.endArray()
                StrictJsonArray(values)
            }
            JsonToken.STRING -> StrictJsonString(reader.nextString())
            JsonToken.NUMBER -> StrictJsonNumber(reader.nextString())
            JsonToken.BOOLEAN -> StrictJsonBoolean(reader.nextBoolean())
            JsonToken.NULL -> {
                reader.nextNull()
                StrictJsonNull
            }
            else -> throw GradleException("$source: ${displayPath(path)}: unexpected JSON token ${reader.peek()} [$reader]")
        }
    }

    private fun pointer(parent: String, token: String): String {
        val escaped = token.replace("~", "~0").replace("/", "~1")
        return "$parent/$escaped"
    }

    private fun displayPath(path: String): String = path.ifEmpty { "/" }
}
