package dev.modvoxel.render.texture;

/**
 * 设备纹理手柄。
 */
public interface Texture extends AutoCloseable {

    TextureDescriptor descriptor();

    int width();

    int height();

    @Override
    void close();
}
