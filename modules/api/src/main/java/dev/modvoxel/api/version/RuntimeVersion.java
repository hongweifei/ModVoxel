package dev.modvoxel.api.version;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.resource.ClasspathResourceManager;
import dev.modvoxel.api.resource.ResourceException;
import dev.modvoxel.api.resource.ResourceManager;

import java.util.Objects;

/**
 * 从生成的 {@code modvoxel:version.properties} 资源加载运行时产品版本。
 *
 * <p>资源由构建任务根据根 {@code modvoxel.version} Gradle 属性生成到核心命名空间，并通过
 * {@link ClasspathResourceManager#core()} 读取。资源缺失、非法 UTF-8、格式错误或版本号无效时，
 * 以携带资源位置的 {@link ResourceException} 快速失败。</p>
 */
public final class RuntimeVersion {

    static final ResourceLocation RESOURCE = ResourceLocation.of("modvoxel", "version.properties");
    private static final String VERSION_KEY = "version";
    private static final String PARSER_SOURCE = "version-properties";
    private static final ResourceManager RESOURCES = ClasspathResourceManager.core();
    private static final SemanticVersion SEMANTIC = load(RESOURCES, RESOURCE);
    private static final String TEXT = SEMANTIC.toString();

    private RuntimeVersion() {
    }

    /** 返回产品版本字符串，例如 {@code 0.1.0}。 */
    public static String text() {
        return TEXT;
    }

    /** 返回解析后的产品语义版本。 */
    public static SemanticVersion semantic() {
        return SEMANTIC;
    }

    static SemanticVersion load(ResourceManager resources, ResourceLocation location) {
        Objects.requireNonNull(resources, "resources");
        Objects.requireNonNull(location, "location");
        String text = resources.readUtf8(location);
        String normalized = text.startsWith("\uFEFF") ? text.substring(1) : text;
        String versionText = null;
        int versionLine = 0;
        int lineNumber = 0;
        for (String line : normalized.split("\\r\\n|\\n|\\r", -1)) {
            lineNumber++;
            String trimmed = line.strip();
            if (trimmed.isEmpty() || trimmed.startsWith("#") || trimmed.startsWith("!")) {
                continue;
            }
            int separator = line.indexOf('=');
            if (separator <= 0 || separator != line.lastIndexOf('=') || separator == line.length() - 1) {
                throw formatError(location, lineNumber, "expected 'version=<semantic-version>'");
            }
            String key = line.substring(0, separator).strip();
            String value = line.substring(separator + 1).strip();
            if (key.isEmpty() || value.isEmpty()) {
                throw formatError(location, lineNumber, "key and value must not be blank");
            }
            if (!VERSION_KEY.equals(key)) {
                throw formatError(location, lineNumber, "unknown key '" + key + "'");
            }
            if (versionText != null) {
                throw formatError(location, lineNumber, "duplicate 'version' entry");
            }
            versionText = value;
            versionLine = lineNumber;
        }
        if (versionText == null) {
            throw formatError(location, 1, "missing 'version' entry");
        }
        try {
            return SemanticVersion.parse(versionText);
        } catch (IllegalArgumentException invalid) {
            throw new ResourceException(
                    location,
                    PARSER_SOURCE,
                    "line " + versionLine + ": invalid semantic version '" + versionText + "': "
                            + invalid.getMessage(),
                    invalid);
        }
    }

    private static ResourceException formatError(ResourceLocation location, int lineNumber, String detail) {
        return new ResourceException(location, PARSER_SOURCE, "line " + lineNumber + ": " + detail);
    }
}
