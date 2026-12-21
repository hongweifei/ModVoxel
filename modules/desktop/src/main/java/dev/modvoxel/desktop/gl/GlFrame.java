package dev.modvoxel.desktop.gl;

import dev.modvoxel.desktop.client.ClientWindow;
import dev.modvoxel.render.RenderFrame;

/** 其中一个获取了 OpenGL 默认帧缓冲区帧。 */
final class GlFrame implements RenderFrame {

    private final GlSurface surface;
    private final int index;
    private final int width;
    private final int height;
    private boolean presented;
    private boolean closed;

    GlFrame(GlSurface surface, int index, int width, int height) {
        this.surface = surface;
        this.index = index;
        this.width = width;
        this.height = height;
    }

    @Override
    public int index() {
        return index;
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
    public boolean isPresented() {
        return presented;
    }

    @Override
    public void present() {
        if (closed) {
            throw new IllegalStateException("Frame is closed");
        }
        if (presented) {
            throw new IllegalStateException("Frame has already been presented");
        }
        if (width > 0 && height > 0) {
            surface.window().swapBuffers();
        }
        presented = true;
    }

    @Override
    public void close() {
        if (closed) {
            return;
        }
        closed = true;
    }
}
