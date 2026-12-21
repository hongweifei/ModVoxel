package dev.modvoxel.api.resource;

import dev.modvoxel.api.ResourceLocation;

import java.io.IOException;
import java.io.InputStream;
import java.util.Optional;

/**
 * 单一只读资源来源或资源包。
 *
 * <p>来源以逻辑 {@link ResourceLocation} 的精确定位为准：{@code namespace:path} 对应来源内部的
 * {@code namespace/path} 条目。来源每次被调用时返回新的输入流；不存在时返回空选项，存在但
 * 无法打开时抛出 {@link IOException}，由聚合资源管理器转换为带来源信息的
 * {@link ResourceException}。来源本身不缓存字节，也不拥有调用方的关闭生命周期。</p>
 */
@FunctionalInterface
public interface ResourceSource {

    /**
     * 打开指定逻辑资源的新输入流。
     *
     * @param location 已校验的逻辑资源位置
     * @return 资源输入流；来源不含该资源时为空
     * @throws IOException 资源存在但无法打开
     */
    Optional<InputStream> open(ResourceLocation location) throws IOException;

    /** 来源的人类可读名称，用于诊断与覆盖顺序说明。 */
    default String name() {
        return getClass().getName();
    }
}
