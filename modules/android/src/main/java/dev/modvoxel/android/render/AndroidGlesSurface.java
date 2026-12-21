package dev.modvoxel.android.render;

import dev.modvoxel.render.RenderException;
import dev.modvoxel.render.RenderFrame;
import dev.modvoxel.render.RenderSurface;
import dev.modvoxel.render.SurfaceDescriptor;

import java.util.Objects;

/**
 * 由当前 {@code GLSurfaceView} 可绘制对象支持的表面。其尺寸从 {@code Renderer.onSurfaceChanged} 更新；实际的缓冲区交换是在 {@code onDrawFrame} 返回后由 {@code GLSurfaceView} 执行的。
 */
public final class AndroidGlesSurface implements RenderSurface {

    private final AndroidGlesDevice device;
    private final SurfaceDescriptor descriptor;
    private int width;
    private int height;
    private int nextFrameIndex;
    private boolean closed;
    private AndroidGlesFrame reusableFrame;

    AndroidGlesSurface(AndroidGlesDevice device, SurfaceDescriptor descriptor, int width, int height) {
        this.device = Objects.requireNonNull(device, "device");
        this.descriptor = Objects.requireNonNull(descriptor, "descriptor");
        this.width = width;
        this.height = height;
    }

    /**
     * 当表面发生变化时更新可绘制尺寸。对于最小化或零尺寸的表面，接受零尺寸；负尺寸被拒绝。
     */
    public void resize(int newWidth, int newHeight) {
        if (newWidth < 0 || newHeight < 0) {
            throw new IllegalArgumentException(
                    "Surface dimensions must not be negative: " + newWidth + "x" + newHeight);
        }
        this.width = newWidth;
        this.height = newHeight;
    }

    @Override
    public SurfaceDescriptor descriptor() {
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
    public boolean isClosed() {
        return closed;
    }

    @Override
    public RenderFrame acquireFrame() {
        if (closed) {
            throw new RenderException("Android GLES surface is closed");
        }
        if (device.isClosed()) {
            throw new RenderException("Android GLES device is closed");
        }
        // 共享的 SceneRenderer 关闭零大小的帧，无需 present()/beginFrame（），
        // 匹配最小化/零大小的可绘制对象的 RenderSurface 契约。重复使用一个
        // 每个表面帧对象（在 GL 线程上一次仅获取一个帧）。
        int frameIndex = nextFrameIndex++;
        if (reusableFrame == null) {
            reusableFrame = new AndroidGlesFrame(this, device, frameIndex, width, height);
        } else {
            reusableFrame.reset(frameIndex, width, height);
        }
        return reusableFrame;
    }

    @Override
    public void close() {
        closed = true;
        reusableFrame = null;
    }
}
