package dev.modvoxel.loader;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import dev.modvoxel.api.mod.ModDependency;
import dev.modvoxel.api.mod.ModDescriptor;
import dev.modvoxel.api.mod.ModMetadata;
import dev.modvoxel.api.version.SemanticVersion;
import dev.modvoxel.api.version.VersionConstraint;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * {@code modvoxel.mod.json} 的严格解析器。未知字段、错误的 JSON 类型、缺少必填字段和无效版本将被拒绝，并出现命名字段和描述符来源的错误。
 *
 * <p>架构版本 1 字段：{@code schemaVersion}（整数，必需）、{@code id}、{@code name}、{@code version}、{@code description}（字符串；描述可选）、{@code entrypoints}（必需的字符串数组）、{@code dependencies} 和 {@code optionalDependencies}（{@code {"id": string, "version": constraint-string}} 的可选数组；{@code version} 默认为 {@code *}）。</p>
 */
public final class ModDescriptorParser {

    private static final Set<String> ROOT_FIELDS = Set.of(
            "schemaVersion", "id", "name", "version", "description",
            "entrypoints", "dependencies", "optionalDependencies");
    private static final Set<String> DEPENDENCY_FIELDS = Set.of("id", "version");

    private ModDescriptorParser() {
    }

    /**
     * 解析描述符 JSON。
     *
     * @param json UTF-8JSON 文字
     * @param origin 诊断中使用的人类可读源路径
     * @throws ModDescriptorException 如果 JSON 格式错误或与架构不匹配
     */
    public static ModDescriptor parse(String json, String origin) {
        if (json == null) {
            throw new ModDescriptorException(origin + ": descriptor JSON must not be null");
        }
        try {
            JsonElement root = JsonParser.parseString(json);
            if (!root.isJsonObject()) {
                throw new ModDescriptorException(origin + ": descriptor root must be a JSON object");
            }
            JsonObject object = root.getAsJsonObject();
            DescriptorJson.rejectUnknownFields(object, ROOT_FIELDS, origin, "descriptor");

            int schemaVersion = DescriptorJson.requireInt(object, "schemaVersion", origin);
            String id = DescriptorJson.requireString(object, "id", origin);
            String name = DescriptorJson.requireString(object, "name", origin);
            SemanticVersion version = parseVersion(
                    DescriptorJson.requireString(object, "version", origin), origin, "version");
            String description = DescriptorJson.optionalString(object, "description", "", origin);
            List<String> entrypoints = parseEntrypoints(object, origin);
            List<ModDependency> dependencies = parseDependencies(object, "dependencies", origin);
            List<ModDependency> optionalDependencies = parseDependencies(object, "optionalDependencies", origin);

            ModMetadata metadata = new ModMetadata(id, name, version, description);
            return new ModDescriptor(schemaVersion, metadata, entrypoints, dependencies, optionalDependencies);
        } catch (ModDescriptorException invalid) {
            throw invalid;
        } catch (JsonParseException malformed) {
            throw new ModDescriptorException(origin + ": malformed JSON: " + malformed.getMessage(), malformed);
        } catch (IllegalArgumentException invalid) {
            throw new ModDescriptorException(origin + ": " + invalid.getMessage(), invalid);
        }
    }

    private static List<String> parseEntrypoints(JsonObject object, String origin) {
        JsonArray array = DescriptorJson.requireArray(object, "entrypoints", origin);
        List<String> entrypoints = new ArrayList<>(array.size());
        for (int index = 0; index < array.size(); index++) {
            JsonElement element = array.get(index);
            if (!DescriptorJson.isString(element)) {
                throw new ModDescriptorException(origin + ": entrypoints[" + index + "] must be a string");
            }
            entrypoints.add(element.getAsString());
        }
        return entrypoints;
    }

    private static List<ModDependency> parseDependencies(JsonObject object, String field, String origin) {
        if (!object.has(field)) {
            return List.of();
        }
        JsonArray array = DescriptorJson.requireArray(object, field, origin);
        List<ModDependency> dependencies = new ArrayList<>(array.size());
        for (int index = 0; index < array.size(); index++) {
            String location = field + "[" + index + "]";
            JsonElement element = array.get(index);
            if (element == null || !element.isJsonObject()) {
                throw new ModDescriptorException(origin + ": " + location + " must be an object");
            }
            JsonObject dependency = element.getAsJsonObject();
            DescriptorJson.rejectUnknownFields(dependency, DEPENDENCY_FIELDS, origin, location);
            String id = DescriptorJson.requireString(dependency, "id", origin + " " + location);
            String versionText = DescriptorJson.optionalString(
                    dependency, "version", "*", origin + " " + location);
            VersionConstraint constraint = parseConstraint(versionText, origin, location);
            dependencies.add(new ModDependency(id, constraint));
        }
        return dependencies;
    }

    private static VersionConstraint parseConstraint(String text, String origin, String location) {
        try {
            return VersionConstraint.parse(text);
        } catch (IllegalArgumentException invalid) {
            throw new ModDescriptorException(
                    origin + ": " + location + " has invalid version constraint: " + invalid.getMessage(), invalid);
        }
    }

    private static SemanticVersion parseVersion(String text, String origin, String field) {
        try {
            return SemanticVersion.parse(text);
        } catch (IllegalArgumentException invalid) {
            throw new ModDescriptorException(origin + ": invalid " + field + ": " + invalid.getMessage(), invalid);
        }
    }
}
