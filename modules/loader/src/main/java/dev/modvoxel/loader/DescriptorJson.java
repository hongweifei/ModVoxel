package dev.modvoxel.loader;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;

import java.util.Set;

/**
 * 严格的 JSON 字段访问器由模组描述符解析器共享。所有失败都将描述符原点和字段位置包装在 {@link ModDescriptorException} 中。
 */
final class DescriptorJson {

    private DescriptorJson() {
    }

    static void rejectUnknownFields(JsonObject object, Set<String> allowed, String origin, String location) {
        for (String key : object.keySet()) {
            if (!allowed.contains(key)) {
                throw new ModDescriptorException(origin + ": unknown field '" + key + "' in " + location);
            }
        }
    }

    static int requireInt(JsonObject object, String field, String origin) {
        JsonElement element = require(object, field, origin);
        if (!element.isJsonPrimitive() || !element.getAsJsonPrimitive().isNumber()) {
            throw new ModDescriptorException(origin + ": field '" + field + "' must be an integer");
        }
        try {
            return element.getAsInt();
        } catch (NumberFormatException invalid) {
            throw new ModDescriptorException(origin + ": field '" + field + "' must be a 32-bit integer", invalid);
        }
    }

    static String requireString(JsonObject object, String field, String origin) {
        JsonElement element = require(object, field, origin);
        if (!isString(element)) {
            throw new ModDescriptorException(origin + ": field '" + field + "' must be a string");
        }
        return element.getAsString();
    }

    static String optionalString(JsonObject object, String field, String defaultValue, String origin) {
        if (!object.has(field)) {
            return defaultValue;
        }
        JsonElement element = object.get(field);
        if (!isString(element)) {
            throw new ModDescriptorException(origin + ": field '" + field + "' must be a string");
        }
        return element.getAsString();
    }

    static JsonArray requireArray(JsonObject object, String field, String origin) {
        JsonElement element = require(object, field, origin);
        if (!element.isJsonArray()) {
            throw new ModDescriptorException(origin + ": field '" + field + "' must be an array");
        }
        return element.getAsJsonArray();
    }

    static JsonElement require(JsonObject object, String field, String origin) {
        JsonElement element = object.get(field);
        if (element == null || element.isJsonNull()) {
            throw new ModDescriptorException(origin + ": missing required field '" + field + "'");
        }
        return element;
    }

    static boolean isString(JsonElement element) {
        if (element == null || !element.isJsonPrimitive()) {
            return false;
        }
        JsonPrimitive primitive = element.getAsJsonPrimitive();
        return primitive.isString();
    }
}
