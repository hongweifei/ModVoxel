package dev.modvoxel.android.render;

import dev.modvoxel.render.RenderFrame;

/**
 * 默认 {@code GLSurfaceView} 帧缓冲区的 1 个帧。{@code GLSurfaceView} 在 {@code Renderer.onDrawFrame} 返回后交换 EGL 缓冲区，因此 {@link #present()} 将帧标记为已呈现，并且任何屏幕截图都会在此调用之前由帧会话捕获。
 */
public final class AndroidGlesFrame implements RenderFrame {

    private final AndroidGlesSurface surface;
    private final AndroidGlesDevice device;
    private int index;
    private int width;
    private int height;
    private boolean presented;
    private boolean closed;

    AndroidGlesFrame(AndroidGlesSurface surface, AndroidGlesDevice device, int index, int width, int height) {
        this.surface = surface;
        this.device = device;
        reset(index, width, height);
    }

    void reset(int newIndex, int newWidth, int newHeight) {
        this.index = newIndex;
        this.width = Math.max(0, newWidth);
        this.height = Math.max(0, newHeight);
        this.presented = false;
        this.closed = false;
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
        if (surface.isClosed()) {
            throw new IllegalStateException("Surface is closed");
        }
        device.checkGlError("presenting frame");
        presented = true;
    }

    @Override
    public void close() {
        closed = true;
    }
}
