package dev.modvoxel.android.render;

import android.graphics.Bitmap;
import android.opengl.GLES20;
import android.opengl.GLES30;

import dev.modvoxel.render.RenderException;

import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;

/** 读取带内的默认帧缓冲区并写入垂直翻转的 PNG 屏幕截图。 */
final class GlScreenshotWriter {

    private static final int MAX_BAND_HEIGHT = 64;

    private GlScreenshotWriter() {
    }

    static void capture(int width, int height, Path file) {
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0);
        GLES20.glViewport(0, 0, width, height);
        final int bandHeight = Math.max(1, Math.min(height, MAX_BAND_HEIGHT));
        int bandBytes = Math.multiplyExact(Math.multiplyExact(width, bandHeight), 4);
        ByteBuffer buffer = ByteBuffer.allocateDirect(bandBytes).order(ByteOrder.nativeOrder());
        int[] argbBand = new int[Math.multiplyExact(width, bandHeight)];
        GLES20.glPixelStorei(GLES20.GL_PACK_ALIGNMENT, 1);
        GLES30.glReadBuffer(GLES30.GL_BACK);
        Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        try {
            for (int sourceY = 0; sourceY < height; sourceY += bandHeight) {
                int rows = Math.min(bandHeight, height - sourceY);
                buffer.clear();
                GLES20.glReadPixels(
                        0, sourceY, width, rows, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, buffer);
                int error = GLES20.glGetError();
                if (error != GLES20.GL_NO_ERROR) {
                    throw new RenderException(
                            "OpenGL ES error " + GlesObjects.glErrorName(error)
                                    + " reading frame for screenshot");
                }
                buffer.position(0);
                for (int row = 0; row < rows; row++) {
                    int targetRow = rows - 1 - row;
                    int targetBase = targetRow * width;
                    for (int x = 0; x < width; x++) {
                        int red = buffer.get() & 0xFF;
                        int green = buffer.get() & 0xFF;
                        int blue = buffer.get() & 0xFF;
                        int alpha = buffer.get() & 0xFF;
                        argbBand[targetBase + x] =
                                (alpha << 24) | (red << 16) | (green << 8) | blue;
                    }
                }
                bitmap.setPixels(argbBand, 0, width, 0, height - sourceY - rows, width, rows);
            }
            Path parent = file.toAbsolutePath().getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            try (FileOutputStream output = new FileOutputStream(file.toFile())) {
                if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)) {
                    throw new RenderException("PNG encoding failed for screenshot " + file);
                }
            }
        } catch (IOException failure) {
            throw new RenderException("Failed to write screenshot " + file, failure);
        } finally {
            bitmap.recycle();
        }
    }
}
