package dev.modvoxel.android.render;

import android.opengl.GLES20;
import android.opengl.GLES30;

import dev.modvoxel.render.RenderException;
import dev.modvoxel.render.texture.Texture;
import dev.modvoxel.render.texture.TextureData;
import dev.modvoxel.render.texture.TextureDescriptor;
import dev.modvoxel.render.texture.TextureFilter;
import dev.modvoxel.render.texture.TextureFormat;
import dev.modvoxel.render.texture.TextureWrap;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/** 由 OpenGL ES 3.0 纹理对象支持的 2D RGBA/R/RG 纹理。 */
public final class AndroidGlesTexture implements Texture {

    private final AndroidGlesDevice device;
    private final TextureDescriptor descriptor;
    private final int width;
    private final int height;
    private int id;
    private ByteBuffer uploadScratch;
    private boolean closed;

    AndroidGlesTexture(AndroidGlesDevice device, TextureDescriptor descriptor, TextureData data) {
        this.device = device;
        this.descriptor = descriptor;
        this.width = data.width();
        this.height = data.height();
        this.id = GlesObjects.genTexture();
        if (id == 0) {
            throw new RenderException("OpenGL ES failed to create texture '" + descriptor.name() + "'");
        }
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0);
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, id);
        GLES20.glPixelStorei(GLES20.GL_UNPACK_ALIGNMENT, 1);
        int wrap = descriptor.wrap() == TextureWrap.REPEAT
                ? GLES20.GL_REPEAT
                : GLES20.GL_CLAMP_TO_EDGE;
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, wrap);
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, wrap);
        int mag = descriptor.magFilter() == TextureFilter.NEAREST
                ? GLES20.GL_NEAREST
                : GLES20.GL_LINEAR;
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, mag);
        int min;
        if (descriptor.generateMipmaps()) {
            min = descriptor.minFilter() == TextureFilter.NEAREST
                    ? GLES20.GL_NEAREST_MIPMAP_NEAREST
                    : GLES20.GL_LINEAR_MIPMAP_LINEAR;
        } else {
            min = descriptor.minFilter() == TextureFilter.NEAREST
                    ? GLES20.GL_NEAREST
                    : GLES20.GL_LINEAR;
        }
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, min);
        int internalFormat;
        int format;
        switch (descriptor.format()) {
            case RGBA8 -> {
                internalFormat = GLES30.GL_RGBA8;
                format = GLES20.GL_RGBA;
            }
            case R8 -> {
                internalFormat = GLES30.GL_R8;
                format = GLES30.GL_RED;
            }
            case RG8 -> {
                internalFormat = GLES30.GL_RG8;
                format = GLES30.GL_RG;
            }
            case BGRA8 -> throw new RenderException(
                    "BGRA8 textures are not supported by the Android GLES backend (texture '"
                            + descriptor.name() + "')");
            default -> throw new RenderException("Unsupported texture format " + descriptor.format());
        }
        long uploadStart = device != null && device.isUploadTracking() ? System.nanoTime() : 0L;
        byte[] pixels = data.pixelsUnsafe();
        ByteBuffer buffer = ByteBuffer.allocateDirect(pixels.length).order(ByteOrder.nativeOrder());
        buffer.put(pixels);
        buffer.position(0);
        GLES20.glTexImage2D(
                GLES20.GL_TEXTURE_2D, 0, internalFormat,
                width, height, 0, format, GLES20.GL_UNSIGNED_BYTE, buffer);
        if (descriptor.generateMipmaps()) {
            GLES20.glGenerateMipmap(GLES20.GL_TEXTURE_2D);
        }
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, 0);
        if (uploadStart != 0L) {
            device.recordUpload(System.nanoTime() - uploadStart);
        }
        int error = GLES20.glGetError();
        if (error != GLES20.GL_NO_ERROR) {
            close();
            throw new RenderException(
                    "OpenGL ES error " + GlesObjects.glErrorName(error)
                            + " creating texture '" + descriptor.name() + "'");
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
        if (descriptor.format() == TextureFormat.BGRA8) {
            throw new RenderException("BGRA8 texture updates are not supported by the Android GLES backend");
        }
        long expected = (long) regionWidth * (long) regionHeight * (long) format.bytesPerPixel();
        if (regionWidth < 1 || regionHeight < 1 || pixels == null || length < 0 || length != expected
                || offset < 0 || (long) offset + (long) length > pixels.length) {
            throw new IllegalArgumentException(
                    "Raw texture update slice " + offset + "+" + length + " does not match "
                            + regionWidth + "x" + regionHeight + " " + format);
        }
        int glFormat = switch (descriptor.format()) {
            case RGBA8 -> GLES20.GL_RGBA;
            case R8 -> GLES30.GL_RED;
            case RG8 -> GLES30.GL_RG;
            default -> throw new RenderException("Unsupported texture format " + descriptor.format());
        };
        long uploadStart = device != null && device.isUploadTracking() ? System.nanoTime() : 0L;
        if (uploadScratch == null || uploadScratch.capacity() < length) {
            uploadScratch = ByteBuffer.allocateDirect(length).order(ByteOrder.nativeOrder());
        }
        uploadScratch.clear();
        uploadScratch.put(pixels, offset, length);
        uploadScratch.position(0);
        uploadScratch.limit(length);
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0);
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, id);
        GLES20.glPixelStorei(GLES20.GL_UNPACK_ALIGNMENT, 1);
        GLES20.glTexSubImage2D(GLES20.GL_TEXTURE_2D, 0, x, y, regionWidth, regionHeight,
                glFormat, GLES20.GL_UNSIGNED_BYTE, uploadScratch);
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, 0);
        if (uploadStart != 0L) {
            device.recordUpload(System.nanoTime() - uploadStart);
        }
        if (device != null) {
            device.checkGlError("updating texture '" + descriptor.name() + "'");
        }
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
        uploadScratch = null;
        if (id != 0) {
            GlesObjects.deleteTexture(id);
            id = 0;
        }
    }
}
