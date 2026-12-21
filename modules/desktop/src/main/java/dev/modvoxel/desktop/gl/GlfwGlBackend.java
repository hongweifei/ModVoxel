package dev.modvoxel.desktop.gl;

import dev.modvoxel.desktop.client.ClientWindow;
import dev.modvoxel.render.BackendKind;
import dev.modvoxel.render.RenderBackend;
import dev.modvoxel.render.RenderCapabilities;
import dev.modvoxel.render.RenderDevice;
import dev.modvoxel.render.RenderDeviceConfig;
import dev.modvoxel.render.RenderException;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GLCapabilities;
import org.lwjgl.opengl.GL11;

/**
 * OpenGL 3.3 核心后端。打开后端会创建 GLFW 窗口和当前 OpenGL 上下文；{@link #createDevice} 将上下文包装在 {@link GlDevice} 中。
 */
public final class GlfwGlBackend implements RenderBackend {

    private final ClientWindow window;
    private final GlApi api;
    private final String renderer;
    private final String version;
    private GlDevice device;
    private boolean closed;

    private GlfwGlBackend(ClientWindow window, GlApi api, String renderer, String version) {
        this.window = window;
        this.api = api;
        this.renderer = renderer;
        this.version = version;
    }

    /** 创建一个带有 OpenGL 3.3 核心上下文的 GLFW 窗口并使其成为当前窗口。 */
    public static GlfwGlBackend open(String title, int width, int height) {
        ClientWindow window = ClientWindow.createOpenGl(title, width, height);
        try {
            GLCapabilities capabilities = GL.createCapabilities();
            if (capabilities == null) {
                throw new RenderException("Failed to create OpenGL capabilities for the current context");
            }
            String version = GL11.glGetString(GL11.GL_VERSION);
            if (!capabilities.OpenGL33) {
                throw new RenderException("OpenGL 3.3 core is required; context reports '" + version + "'");
            }
            String renderer = GL11.glGetString(GL11.GL_RENDERER);
            if (renderer == null || renderer.isBlank()) {
                renderer = "OpenGL";
            }
            return new GlfwGlBackend(window, Gl33Api.INSTANCE, renderer, version);
        } catch (RuntimeException | Error failure) {
            window.close();
            throw failure;
        }
    }

    public String version() {
        return version;
    }

    public ClientWindow window() {
        return window;
    }

    @Override
    public BackendKind kind() {
        return BackendKind.OPENGL;
    }

    @Override
    public RenderDevice createDevice(RenderDeviceConfig config) {
        if (closed) {
            throw new RenderException("OpenGL backend is closed");
        }
        if (device != null) {
            throw new RenderException("OpenGL backend already owns a device");
        }
        int maxTextureSize = api.maxTextureSize();
        if (maxTextureSize < 256) {
            throw new RenderException("OpenGL max texture size " + maxTextureSize + " is below 256");
        }
        RenderCapabilities capabilities = new RenderCapabilities(
                BackendKind.OPENGL,
                renderer,
                maxTextureSize,
                config.preferredFramesInFlight(),
                false,
                true);
        device = new GlDevice(window, api, BackendKind.OPENGL, capabilities, "OpenGL " + version);
        return device;
    }

    @Override
    public void close() {
        if (closed) {
            return;
        }
        closed = true;
        window.close();
    }
}
