package dev.modvoxel.render.texture;

import dev.modvoxel.api.ResourceLocation;

import java.util.Optional;
import java.util.Set;

/**
 * 打包精灵图集的只读视图。实现在构造后是不可变的，并且对于并发精灵查找是安全的；关闭释放图集纹理。
 */
public interface TextureAtlas extends AutoCloseable {

    int width();

    int height();

    Texture texture();

    Optional<AtlasSprite> find(ResourceLocation spriteId);

    /** 返回精灵或抛出 {@link IllegalArgumentException} 命名缺失的精灵。 */
    default AtlasSprite sprite(ResourceLocation spriteId) {
        return find(spriteId).orElseThrow(
                () -> new IllegalArgumentException("Texture atlas does not contain sprite '" + spriteId + "'"));
    }

    /** 所有精灵 id 都打包到这个图集中。 */
    Set<ResourceLocation> spriteIds();

    @Override
    void close();
}
