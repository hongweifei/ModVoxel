package dev.modvoxel.desktop.vk;

import dev.modvoxel.render.RenderFrame;

/** 其中一个获得了 Vulkan 交换链帧，由其 {@link VulkanFrameSession} 呈现。 */
public final class VulkanFrame implements RenderFrame {

    private final VulkanSurface surface;
    private final int index;
    private final int imageIndex;
    private final int width;
    private final int height;
    private VulkanFrameSession session;
    private boolean presented;
    private boolean closed;

    VulkanFrame(VulkanSurface surface, int index, int imageIndex, int width, int height) {
        this.surface = surface;
        this.index = index;
        this.imageIndex = imageIndex;
        this.width = width;
        this.height = height;
    }

    int imageIndex() {
        return imageIndex;
    }

    void attach(VulkanFrameSession session) {
        this.session = session;
    }

    VulkanSurface surface() {
        return surface;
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
        if (width <= 0 || height <= 0) {
            presented = true;
            return;
        }
        if (session == null) {
            throw new IllegalStateException("Frame has no render session");
        }
        session.present();
        presented = true;
    }

    @Override
    public void close() {
        if (closed) {
            return;
        }
        if (!presented) {
            if (session != null) {
                session.discard();
            } else if (width > 0 && height > 0) {
                surface.discardFrame(index, imageIndex);
            }
        }
        closed = true;
    }
}
