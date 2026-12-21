package dev.modvoxel.desktop.gl;

import dev.modvoxel.desktop.client.ClientWindow;
import dev.modvoxel.render.RenderException;
import dev.modvoxel.render.RenderFrame;
import dev.modvoxel.render.RenderSurface;
import dev.modvoxel.render.SurfaceDescriptor;

import java.util.Objects;

/** GLFW-窗背 OpenGL/GLES 表面。 */
public final class GlSurface implements RenderSurface {

    private final GlDevice device;
    private final ClientWindow window;
    private final SurfaceDescriptor descriptor;
    private int requestedWidth;
    private int requestedHeight;
    private int resizeAnchorWidth = -1;
    private int resizeAnchorHeight = -1;
    private boolean resizeRequested;
    private int nextFrameIndex;
    private boolean closed;

    GlSurface(GlDevice device, ClientWindow window, SurfaceDescriptor descriptor) {
        this.device = Objects.requireNonNull(device, "device");
        this.window = Objects.requireNonNull(window, "window");
        this.descriptor = Objects.requireNonNull(descriptor, "descriptor");
    }

    ClientWindow window() {
        return window;
    }

    @Override
    public SurfaceDescriptor descriptor() {
        return descriptor;
    }

    @Override
    public void resize(int width, int height) {
        if (width < 0 || height < 0) {
            throw new IllegalArgumentException(
                    "Surface dimensions must not be negative, got " + width + "x" + height);
        }
        this.requestedWidth = width;
        this.requestedHeight = height;
        this.resizeAnchorWidth = Math.max(0, window.framebufferWidth());
        this.resizeAnchorHeight = Math.max(0, window.framebufferHeight());
        this.resizeRequested = true;
    }

    @Override
    public int width() {
        return resolvedWidth();
    }

    @Override
    public int height() {
        return resolvedHeight();
    }

    private int resolvedWidth() {
        int liveWidth = Math.max(0, window.framebufferWidth());
        int liveHeight = Math.max(0, window.framebufferHeight());
        if (liveWidth <= 0 || liveHeight <= 0) {
            return 0;
        }
        if (!hasExplicitSize()) {
            return liveWidth;
        }
        return Math.max(0, requestedWidth);
    }

    private int resolvedHeight() {
        int liveWidth = Math.max(0, window.framebufferWidth());
        int liveHeight = Math.max(0, window.framebufferHeight());
        if (liveWidth <= 0 || liveHeight <= 0) {
            return 0;
        }
        if (!hasExplicitSize()) {
            return liveHeight;
        }
        return Math.max(0, requestedHeight);
    }

    private boolean hasExplicitSize() {
        if (!resizeRequested) {
            return false;
        }
        int liveWidth = Math.max(0, window.framebufferWidth());
        int liveHeight = Math.max(0, window.framebufferHeight());
        if (liveWidth != resizeAnchorWidth || liveHeight != resizeAnchorHeight) {
            // 真实的窗口大小调整取代了显式尺寸。
            resizeRequested = false;
            return false;
        }
        return true;
    }

    @Override
    public boolean isClosed() {
        return closed;
    }

    @Override
    public RenderFrame acquireFrame() {
        if (closed) {
            throw new RenderException("OpenGL surface is closed");
        }
        if (device.isClosed()) {
            throw new RenderException("OpenGL device is closed");
        }
        int width = width();
        int height = height();
        if (width <= 0 || height <= 0) {
            return new GlFrame(this, nextFrameIndex++, 0, 0);
        }
        return new GlFrame(this, nextFrameIndex++, width, height);
    }

    @Override
    public void close() {
        closed = true;
    }
}
