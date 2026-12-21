package dev.modvoxel.client.resource;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.resource.ClasspathResourceManager;
import dev.modvoxel.api.resource.ResourceManager;

import java.io.InputStream;
import java.util.Objects;

/**
 * 客户端核心命名空间资源访问入口。
 *
 * <p>核心资源位于 {@code client-core} 的 {@code src/main/resources/modvoxel/<path>}，通过
 * {@code modvoxel:<path>} 读取，例如
 * {@code ClientResources.readUtf8("modvoxel:ui/strings/en_us.tsv")}。底层共享 API 提供的线程安全
 * {@link ClasspathResourceManager}，只读缓存资源字节与严格 UTF-8 解码结果；缺失、损坏与关闭后
 * 读取均以 {@link dev.modvoxel.api.resource.ResourceException} 快速失败。</p>
 */
public final class ClientResources {

    private static final ResourceManager CORE = ClasspathResourceManager.core();

    private ClientResources() {
    }

    /** 返回 client-core 共享的核心类路径资源管理器。 */
    public static ResourceManager manager() {
        return CORE;
    }

    /** 读取严格 UTF-8 文本资源。 */
    public static String readUtf8(String location) {
        return CORE.readUtf8(location);
    }

    /** 读取严格 UTF-8 文本资源。 */
    public static String readUtf8(ResourceLocation location) {
        return CORE.readUtf8(Objects.requireNonNull(location, "location"));
    }

    /** 读取完整二进制资源。 */
    public static byte[] readBytes(String location) {
        return CORE.readBytes(location);
    }

    /** 读取完整二进制资源。 */
    public static byte[] readBytes(ResourceLocation location) {
        return CORE.readBytes(Objects.requireNonNull(location, "location"));
    }

    /** 打开调用方拥有的资源输入流。 */
    public static InputStream open(String location) {
        return CORE.open(location);
    }

    /** 打开调用方拥有的资源输入流。 */
    public static InputStream open(ResourceLocation location) {
        return CORE.open(Objects.requireNonNull(location, "location"));
    }

    /** 判断核心资源是否存在。 */
    public static boolean exists(String location) {
        return CORE.exists(location);
    }

    /** 判断核心资源是否存在。 */
    public static boolean exists(ResourceLocation location) {
        return CORE.exists(Objects.requireNonNull(location, "location"));
    }
}
