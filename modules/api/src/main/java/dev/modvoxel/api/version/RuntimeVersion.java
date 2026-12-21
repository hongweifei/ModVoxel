package dev.modvoxel.api.version;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Properties;

/**
 * 从生成的 {@code dev/modvoxel/api/version/version.properties} 类路径资源加载运行时产品版本。
 *
 * <p>该资源是在构建时从根 {@code modvoxel.version} Gradle 属性生成的。当资源丢失、格式错误或包含无效语义版本时，加载会快速失败。</p>
 */
public final class RuntimeVersion {

    private static final String RESOURCE = "dev/modvoxel/api/version/version.properties";
    private static final SemanticVersion SEMANTIC = load();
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

    private static SemanticVersion load() {
        try (InputStream stream = RuntimeVersion.class.getResourceAsStream("/" + RESOURCE)) {
            if (stream == null) {
                throw new IllegalStateException("Missing runtime version resource: " + RESOURCE);
            }
            Properties properties = new Properties();
            properties.load(new InputStreamReader(stream, StandardCharsets.UTF_8));
            String value = properties.getProperty("version");
            if (value == null || value.isBlank()) {
                throw new IllegalStateException(
                        "Runtime version resource " + RESOURCE + " does not contain a 'version' entry");
            }
            String text = value.trim();
            try {
                return SemanticVersion.parse(text);
            } catch (IllegalArgumentException failure) {
                throw new IllegalStateException(
                        "Invalid version '" + text + "' in runtime version resource " + RESOURCE, failure);
            }
        } catch (IOException failure) {
            throw new IllegalStateException("Failed to read runtime version resource: " + RESOURCE, failure);
        }
    }
}
