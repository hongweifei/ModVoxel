package dev.modvoxel.desktop.gl;

import dev.modvoxel.desktop.client.ClientWindow;
import dev.modvoxel.render.BackendKind;
import dev.modvoxel.render.RenderBackend;
import dev.modvoxel.render.RenderCapabilities;
import dev.modvoxel.render.RenderDevice;
import dev.modvoxel.render.RenderDeviceConfig;
import dev.modvoxel.render.RenderException;
import org.lwjgl.opengles.GLES;
import org.lwjgl.opengles.GLES20;
import org.lwjgl.opengles.GLESCapabilities;

/**
 * OpenGL ES 3.0 后端使用 GLFW EGL 上下文和 LWJGL GLES 绑定。如果平台无法创建 EGL OpenGL ES 3.0 上下文，{@link #open} 将失败并显示 GLFW EGL 诊断。
 */
public final class GlesBackend implements RenderBackend {

    private final ClientWindow window;
    private final GlApi api;
    private final String renderer;
    private final String version;
    private GlDevice device;
    private boolean closed;

    private GlesBackend(ClientWindow window, GlApi api, String renderer, String version) {
        this.window = window;
        this.api = api;
        this.renderer = renderer;
        this.version = version;
    }

    /** 创建一个带有 OpenGL ES 3.0 EGL 上下文的 GLFW 窗口并使其成为当前窗口。 */
    public static GlesBackend open(String title, int width, int height) {
        ClientWindow window = ClientWindow.createOpenGlEs(title, width, height);
        try {
            GLESCapabilities capabilities = GLES.createCapabilities();
            if (capabilities == null) {
                throw new RenderException("Failed to create OpenGL ES capabilities for the current context");
            }
            String version = GLES20.glGetString(GLES20.GL_VERSION);
            if (version == null || !isAtLeastEs3(version)) {
                throw new RenderException("OpenGL ES 3.0 is required; EGL context reports '" + version + "'");
            }
            String renderer = GLES20.glGetString(GLES20.GL_RENDERER);
            if (renderer == null || renderer.isBlank()) {
                renderer = "OpenGL ES";
            }
            return new GlesBackend(window, Gles30Api.INSTANCE, renderer, version);
        } catch (RuntimeException | Error failure) {
            window.close();
            throw failure;
        }
    }

    private static boolean isAtLeastEs3(String version) {
        String prefix = "OpenGL ES";
        String trimmed = version.startsWith(prefix) ? version.substring(prefix.length()).trim() : version.trim();
        int dot = trimmed.indexOf('.');
        String majorText = dot < 0 ? trimmed : trimmed.substring(0, dot);
        try {
            return Integer.parseInt(majorText) >= 3;
        } catch (NumberFormatException invalid) {
            return false;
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
        return BackendKind.OPENGL_ES;
    }

    @Override
    public RenderDevice createDevice(RenderDeviceConfig config) {
        if (closed) {
            throw new RenderException("OpenGL ES backend is closed");
        }
        if (device != null) {
            throw new RenderException("OpenGL ES backend already owns a device");
        }
        int maxTextureSize = api.maxTextureSize();
        if (maxTextureSize < 256) {
            throw new RenderException("OpenGL ES max texture size " + maxTextureSize + " is below 256");
        }
        RenderCapabilities capabilities = new RenderCapabilities(
                BackendKind.OPENGL_ES,
                renderer,
                maxTextureSize,
                config.preferredFramesInFlight(),
                false,
                false);
        device = new GlDevice(window, api, BackendKind.OPENGL_ES, capabilities, "OpenGL ES " + version);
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
