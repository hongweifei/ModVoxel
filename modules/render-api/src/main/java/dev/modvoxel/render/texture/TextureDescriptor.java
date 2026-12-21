package dev.modvoxel.render.texture;

import java.util.Objects;

/**
 * 不可变的纹理创建参数。
 */
public record TextureDescriptor(
        String name,
        TextureFormat format,
        TextureFilter minFilter,
        TextureFilter magFilter,
        TextureWrap wrap,
        boolean generateMipmaps) {

    public TextureDescriptor {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(format, "format");
        Objects.requireNonNull(minFilter, "minFilter");
        Objects.requireNonNull(magFilter, "magFilter");
        Objects.requireNonNull(wrap, "wrap");
        if (name.isBlank()) {
            throw new IllegalArgumentException("Texture name must not be blank");
        }
    }

    /** 最近过滤、钳位图集纹理，无 mipmap。 */
    public static TextureDescriptor atlas(String name) {
        return new TextureDescriptor(
                name, TextureFormat.RGBA8, TextureFilter.NEAREST, TextureFilter.NEAREST,
                TextureWrap.CLAMP_TO_EDGE, false);
    }
}
