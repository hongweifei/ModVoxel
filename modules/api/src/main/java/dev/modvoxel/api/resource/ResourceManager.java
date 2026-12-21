package dev.modvoxel.api.resource;

import dev.modvoxel.api.ResourceLocation;

import java.io.InputStream;

/**
 * 按逻辑 {@link ResourceLocation} 读取只读资源的管理器契约。
 *
 * <p>资源位置必须通过 {@link ResourceLocation} 的命名空间与路径校验；位置分隔符统一为
 * {@code namespace:path}，对应类路径中的 {@code namespace/path}。资源缺失、读取失败或文本资源
 * 含非法 UTF-8 时抛出 {@link ResourceException}，不返回空内容作为替代。所有读取方法按需缓存
 * 不可变字节内容；{@link #open} 返回调用方拥有的新输入流，{@link #readBytes} 返回独立副本，
 * 调用方修改结果不会污染缓存。</p>
 *
 * <p>实例的线程安全与关闭语义由实现定义；实现应保证并发读取安全，并使 {@link #close()} 幂等。
 * 关闭后继续读取应快速失败。</p>
 */
public interface ResourceManager extends AutoCloseable {

    /**
     * 打开资源的只读输入流；调用方负责关闭返回的流。
     *
     * @throws ResourceException 资源不存在、读取失败或管理器已关闭
     */
    InputStream open(ResourceLocation location);

    /**
     * 读取完整资源字节；返回独立副本，修改副本不会影响后续读取。
     *
     * @throws ResourceException 资源不存在、读取失败或管理器已关闭
     */
    byte[] readBytes(ResourceLocation location);

    /**
     * 读取严格 UTF-8 编码的完整文本；存在畸形字节时快速失败。
     *
     * @throws ResourceException 资源不存在、读取失败、UTF-8 损坏或管理器已关闭
     */
    String readUtf8(ResourceLocation location);

    /**
     * 判断资源是否存在；缺失返回 {@code false}，不应因普通缺失抛出异常。
     *
     * @throws ResourceException 来源无法打开资源或管理器已关闭
     */
    boolean exists(ResourceLocation location);

    /** 解析 {@code namespace:path} 后打开资源；非法文本以 {@link ResourceException} 失败。 */
    default InputStream open(String location) {
        return open(parseLocation(location));
    }

    /** 解析 {@code namespace:path} 后读取完整字节。 */
    default byte[] readBytes(String location) {
        return readBytes(parseLocation(location));
    }

    /** 解析 {@code namespace:path} 后读取严格 UTF-8 文本。 */
    default String readUtf8(String location) {
        return readUtf8(parseLocation(location));
    }

    /** 解析 {@code namespace:path} 后判断资源是否存在。 */
    default boolean exists(String location) {
        return exists(parseLocation(location));
    }

    /**
     * 释放实现持有的缓存与来源引用。关闭幂等；默认实现不持有跨调用资源。
     */
    @Override
    default void close() {
    }

    private static ResourceLocation parseLocation(String location) {
        try {
            return ResourceLocation.parse(location);
        } catch (IllegalArgumentException invalid) {
            throw new ResourceException(
                    location == null ? "null" : location,
                    "location-validation",
                    "Invalid resource location: " + invalid.getMessage(),
                    invalid);
        }
    }
}
