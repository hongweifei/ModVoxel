package dev.modvoxel.desktop.gl;

import dev.modvoxel.render.RenderException;
import dev.modvoxel.render.texture.Texture;
import dev.modvoxel.render.texture.TextureData;
import dev.modvoxel.render.texture.TextureDescriptor;
import dev.modvoxel.render.texture.TextureFilter;
import dev.modvoxel.render.texture.TextureFormat;
import dev.modvoxel.render.texture.TextureWrap;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL30;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;

/** 由 OpenGL/GLES 纹理对象支持的 2D RGBA 纹理。 */
public final class GlTexture implements Texture {

    private final GlApi api;
    private final TextureDescriptor descriptor;
    private final int width;
    private final int height;
    private int id;
    private ByteBuffer uploadScratch;
    private boolean closed;

    GlTexture(GlApi api, TextureDescriptor descriptor, TextureData data) {
        this.api = api;
        this.descriptor = descriptor;
        this.width = data.width();
        this.height = data.height();
        this.id = api.genTexture();
        api.activeTexture(GL13.GL_TEXTURE0);
        api.bindTexture(GL11.GL_TEXTURE_2D, id);
        api.pixelStorei(GL11.GL_UNPACK_ALIGNMENT, 1);
        int wrap = descriptor.wrap() == TextureWrap.REPEAT ? GL11.GL_REPEAT : GL12.GL_CLAMP_TO_EDGE;
        api.texParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, wrap);
        api.texParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, wrap);
        int mag = descriptor.magFilter() == TextureFilter.NEAREST ? GL11.GL_NEAREST : GL11.GL_LINEAR;
        api.texParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, mag);
        int min;
        if (descriptor.generateMipmaps()) {
            min = descriptor.minFilter() == TextureFilter.NEAREST
                    ? GL11.GL_NEAREST_MIPMAP_NEAREST
                    : GL11.GL_LINEAR_MIPMAP_LINEAR;
        } else {
            min = descriptor.minFilter() == TextureFilter.NEAREST ? GL11.GL_NEAREST : GL11.GL_LINEAR;
        }
        api.texParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, min);
        int internalFormat;
        int format;
        switch (descriptor.format()) {
            case RGBA8 -> {
                internalFormat = GL11.GL_RGBA8;
                format = GL11.GL_RGBA;
            }
            case R8 -> {
                internalFormat = GL30.GL_R8;
                format = GL11.GL_RED;
            }
            case RG8 -> {
                internalFormat = GL30.GL_RG8;
                format = GL30.GL_RG;
            }
            case BGRA8 -> {
                internalFormat = GL11.GL_RGBA8;
                format = GL12.GL_BGRA;
            }
            default -> throw new RenderException("Unsupported texture format " + descriptor.format());
        }
        byte[] pixels = data.pixelsUnsafe();
        ByteBuffer buffer = ensureUploadScratch(pixels.length);
        buffer.clear();
        buffer.put(pixels);
        buffer.flip();
        api.texImage2D(
                GL11.GL_TEXTURE_2D, 0, internalFormat,
                width, height, 0, format, GL11.GL_UNSIGNED_BYTE, buffer);
        if (descriptor.generateMipmaps()) {
            api.generateMipmap(GL11.GL_TEXTURE_2D);
        }
        api.bindTexture(GL11.GL_TEXTURE_2D, 0);
        int error = api.getError();
        if (error != GL11.GL_NO_ERROR) {
            close();
            throw new RenderException(
                    "OpenGL error 0x" + Integer.toHexString(error) + " creating texture '" + descriptor.name() + "'");
        }
    }

    int id() {
        return id;
    }

    void updateRegion(int x, int y, int regionWidth, int regionHeight, TextureData data) {
        if (data.format() != descriptor.format()
                || data.width() != regionWidth || data.height() != regionHeight) {
            throw new IllegalArgumentException(
                    "Update data must match " + regionWidth + "x" + regionHeight + " " + descriptor.format());
        }
        byte[] pixels = data.pixelsUnsafe();
        updateRegionRaw(x, y, regionWidth, regionHeight, data.format(), pixels, 0, pixels.length);
    }

    void updateRegionRaw(
            int x, int y, int regionWidth, int regionHeight,
            TextureFormat format, byte[] pixels, int offset, int length) {
        if (closed) {
            throw new RenderException("Texture '" + descriptor.name() + "' is closed");
        }
        if (format == null || format != descriptor.format()) {
            throw new IllegalArgumentException(
                    "Update data must match " + regionWidth + "x" + regionHeight + " " + descriptor.format());
        }
        if (x < 0 || y < 0 || x + regionWidth > width || y + regionHeight > height) {
            throw new IllegalArgumentException(
                    "Update region " + x + "," + y + " " + regionWidth + "x" + regionHeight
                            + " is outside " + width + "x" + height);
        }
        long expected = (long) regionWidth * (long) regionHeight * (long) format.bytesPerPixel();
        if (regionWidth < 1 || regionHeight < 1 || pixels == null || length < 0 || length != expected
                || offset < 0 || (long) offset + (long) length > pixels.length) {
            throw new IllegalArgumentException(
                    "Raw texture update slice " + offset + "+" + length + " does not match "
                            + regionWidth + "x" + regionHeight + " " + format);
        }
        int glFormat;
        switch (format) {
            case RGBA8 -> glFormat = GL11.GL_RGBA;
            case R8 -> glFormat = GL11.GL_RED;
            case RG8 -> glFormat = GL30.GL_RG;
            case BGRA8 -> glFormat = GL12.GL_BGRA;
            default -> throw new RenderException("Unsupported texture format " + format);
        }
        ByteBuffer buffer = ensureUploadScratch(length);
        buffer.clear();
        buffer.put(pixels, offset, length);
        buffer.flip();
        api.activeTexture(GL13.GL_TEXTURE0);
        api.bindTexture(GL11.GL_TEXTURE_2D, id);
        api.pixelStorei(GL11.GL_UNPACK_ALIGNMENT, 1);
        api.texSubImage2D(GL11.GL_TEXTURE_2D, 0, x, y, regionWidth, regionHeight,
                glFormat, GL11.GL_UNSIGNED_BYTE, buffer);
        api.bindTexture(GL11.GL_TEXTURE_2D, 0);
        int error = api.getError();
        if (error != GL11.GL_NO_ERROR) {
            throw new RenderException(
                    "OpenGL error 0x" + Integer.toHexString(error)
                            + " updating texture '" + descriptor.name() + "'");
        }
    }

    private ByteBuffer ensureUploadScratch(int bytes) {
        if (uploadScratch == null || uploadScratch.capacity() < bytes) {
            if (uploadScratch != null) {
                MemoryUtil.memFree(uploadScratch);
            }
            uploadScratch = MemoryUtil.memAlloc(bytes);
        }
        return uploadScratch;
    }

    @Override
    public TextureDescriptor descriptor() {
        return descriptor;
    }

    @Override
    public int width() {
        return width;
    }

    @Override
    public int height() {
        return height;
    }

    @Override
    public void close() {
        if (closed) {
            return;
        }
        closed = true;
        if (uploadScratch != null) {
            MemoryUtil.memFree(uploadScratch);
            uploadScratch = null;
        }
        if (id != 0) {
            api.deleteTexture(id);
            id = 0;
        }
    }
}
