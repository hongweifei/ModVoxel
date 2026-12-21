package dev.modvoxel.api;

import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * 用于内容、注册表、标签和数据资源的不可变命名空间标识符。
 *
 * <p>文本形式是 {@code namespace:path}。组件都是小写且经过验证：命名空间使用 {@code [a-z0-9_.-]}（1-64 个字符），路径使用 {@code [a-z0-9_./-]}（1-192 个字符），没有空、{@code .} 或 {@code ..}
 * 路径段，并且没有前导或尾随斜杠。这些规则使标识符可以在每个受支持的平台上安全地用作文件名。</p>
 */
public record ResourceLocation(String namespace, String path) implements Comparable<ResourceLocation> {

    /** {@link #fromPath(String)} 用于引擎内部标识符的命名空间。 */
    public static final String DEFAULT_NAMESPACE = "modvoxel";

    private static final Pattern NAMESPACE_PATTERN = Pattern.compile("[a-z0-9_.-]{1,64}");
    private static final Pattern PATH_PATTERN = Pattern.compile("[a-z0-9_./-]{1,192}");
    private static final int MAX_NAMESPACE_LENGTH = 64;
    private static final int MAX_PATH_LENGTH = 192;

    public ResourceLocation {
        validateNamespace(namespace);
        validatePath(path);
    }

    /**
     * 从已经分离的组件创建一个标识符。
     *
     * @throws IllegalArgumentException 如果组件无效
     */
    public static ResourceLocation of(String namespace, String path) {
        return new ResourceLocation(namespace, path);
    }

    /**
     * 解析 {@code namespace:path}。
     *
     * @throws IllegalArgumentException 如果文本为 null，没有冒号，包含多个
     * 冒号，或者组件无效
     */
    public static ResourceLocation parse(String value) {
        if (value == null) {
            throw new IllegalArgumentException("Resource location must not be null");
        }
        int colon = value.indexOf(':');
        if (colon <= 0 || colon != value.lastIndexOf(':') || colon == value.length() - 1) {
            throw new IllegalArgumentException(
                    "Invalid resource location '" + value + "': expected namespace:path");
        }
        return new ResourceLocation(value.substring(0, colon), value.substring(colon + 1));
    }

    /**
     * 在 {@link #DEFAULT_NAMESPACE} 中创建一个标识符。
     *
     * @throws IllegalArgumentException 如果路径无效
     */
    public static ResourceLocation fromPath(String path) {
        return new ResourceLocation(DEFAULT_NAMESPACE, path);
    }

    /**
     * {@link #parse(String)} 的非投掷变体。格式错误的输入会产生空选项。
     */
    public static Optional<ResourceLocation> tryParse(String value) {
        try {
            return Optional.of(parse(value));
        } catch (IllegalArgumentException invalid) {
            return Optional.empty();
        }
    }

    private static void validateNamespace(String namespace) {
        if (namespace == null || !NAMESPACE_PATTERN.matcher(namespace).matches()
                || ".".equals(namespace) || "..".equals(namespace)) {
            throw new IllegalArgumentException(
                    "Invalid resource namespace '" + namespace + "': must match "
                            + NAMESPACE_PATTERN.pattern() + " and be at most "
                            + MAX_NAMESPACE_LENGTH + " characters");
        }
    }

    private static void validatePath(String path) {
        if (path == null || !PATH_PATTERN.matcher(path).matches()) {
            throw new IllegalArgumentException(
                    "Invalid resource path '" + path + "': must match "
                            + PATH_PATTERN.pattern() + " and be at most "
                            + MAX_PATH_LENGTH + " characters");
        }
        if (path.indexOf('/') == 0 || path.lastIndexOf('/') == path.length() - 1) {
            throw new IllegalArgumentException(
                    "Invalid resource path '" + path + "': must not start or end with '/'");
        }
        int segmentStart = 0;
        while (segmentStart <= path.length()) {
            int slash = path.indexOf('/', segmentStart);
            int segmentEnd = slash < 0 ? path.length() : slash;
            String segment = path.substring(segmentStart, segmentEnd);
            if (segment.isEmpty() || ".".equals(segment) || "..".equals(segment)) {
                throw new IllegalArgumentException(
                        "Invalid resource path '" + path + "': path segments must not be empty, '.' or '..'");
            }
            if (slash < 0) {
                break;
            }
            segmentStart = slash + 1;
        }
    }

    @Override
    public int compareTo(ResourceLocation other) {
        int byNamespace = namespace.compareTo(other.namespace);
        return byNamespace != 0 ? byNamespace : path.compareTo(other.path);
    }

    @Override
    public String toString() {
        return namespace + ":" + path;
    }

    /** 按规范文本形式比较标识符。 */
    public static int compareText(ResourceLocation left, ResourceLocation right) {
        return Objects.requireNonNull(left, "left").toString().compareTo(Objects.requireNonNull(right, "right").toString());
    }
}
