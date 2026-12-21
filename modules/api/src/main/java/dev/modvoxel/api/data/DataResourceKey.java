package dev.modvoxel.api.data;

import dev.modvoxel.api.ResourceLocation;

import java.util.Objects;

/**
 * 数据驱动资源的类型化标识符，例如配方 {@code modvoxel.base:oak_planks} 或方块纹理。
 *
 * <p>该键将资源类别与命名空间内容标识符分开，允许资源包和模组寻址资源而不会跨类别冲突。</p>
 */
public record DataResourceKey(DataResourceKind kind, ResourceLocation location) {

    public DataResourceKey {
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(location, "location");
    }

    public static DataResourceKey of(DataResourceKind kind, ResourceLocation location) {
        return new DataResourceKey(kind, location);
    }

    public static DataResourceKey parse(DataResourceKind kind, String locationText) {
        return new DataResourceKey(kind, ResourceLocation.parse(locationText));
    }

    /**
     * 相对资源路径，格式为 {@code <kind>/<namespace>/<path>}，带有正斜杠。
     */
    public String resourcePath() {
        return kind.directory() + "/" + location.namespace() + "/" + location.path();
    }

    @Override
    public String toString() {
        return kind.directory() + "/" + location;
    }
}
