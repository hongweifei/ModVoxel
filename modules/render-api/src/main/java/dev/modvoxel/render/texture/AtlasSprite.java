package dev.modvoxel.render.texture;

import dev.modvoxel.api.ResourceLocation;

import java.util.Objects;

/**
 * {@link TextureAtlas} 内的一个精灵的归一化 UV 矩形。
 *
 * @param id 精灵身份，通常为 {@code <namespace>:block/<name>}
 * @param u0 {@code [0, 1]} 中的左 U 坐标
 * @param v0 {@code [0, 1]} 中的顶部 V 坐标
 * @param u1 {@code (u0, 1]} 中的右 U 坐标
 * @param v1 {@code (v0, 1]} 中的底部 V 坐标
 */
public record AtlasSprite(ResourceLocation id, float u0, float v0, float u1, float v1) {

    public AtlasSprite {
        Objects.requireNonNull(id, "id");
        if (!Float.isFinite(u0) || !Float.isFinite(v0) || !Float.isFinite(u1) || !Float.isFinite(v1)) {
            throw new IllegalArgumentException("Atlas UV coordinates must be finite");
        }
        if (u0 < 0.0f || v0 < 0.0f || u1 > 1.0f || v1 > 1.0f || u0 >= u1 || v0 >= v1) {
            throw new IllegalArgumentException(
                    "Atlas sprite UVs must satisfy 0 <= u0 < u1 <= 1 and 0 <= v0 < v1 <= 1");
        }
    }

    public float width() {
        return u1 - u0;
    }

    public float height() {
        return v1 - v0;
    }
}
