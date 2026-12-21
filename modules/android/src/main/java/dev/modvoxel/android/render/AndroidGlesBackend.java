package dev.modvoxel.android.render;

import android.opengl.GLES20;

import dev.modvoxel.render.BackendKind;
import dev.modvoxel.render.RenderBackend;
import dev.modvoxel.render.RenderDevice;
import dev.modvoxel.render.RenderDeviceConfig;
import dev.modvoxel.render.RenderException;

/**
 * OpenGL ES 3.0 为 Android 渲染后端。EGL 和窗口表面归 {@link android.opengl.GLSurfaceView} 所有；打开后端仅验证当前上下文并查询驱动程序功能。
 */
public final class AndroidGlesBackend implements RenderBackend {

    private final String version;
    private final String renderer;
    private final int maxTextureSize;
    private AndroidGlesDevice device;
    private boolean closed;

    private AndroidGlesBackend(String version, String renderer, int maxTextureSize) {
        this.version = version;
        this.renderer = renderer;
        this.maxTextureSize = maxTextureSize;
    }

    /**
     * 创建绑定到当前 EGL/GLES 上下文的后端。必须在 {@code GLSurfaceView} 创建上下文之后在 GL 线程上调用。
     *
     * @throws RenderException 如果当前没有上下文，则它早于 OpenGL ES 3.0，或者
     * 司机报告无法使用的限制
     */
    public static AndroidGlesBackend create() {
        String version = GLES20.glGetString(GLES20.GL_VERSION);
        String renderer = GLES20.glGetString(GLES20.GL_RENDERER);
        if (version == null || version.trim().isEmpty()) {
            throw new RenderException("No current OpenGL ES context (GL_VERSION is null)");
        }
        if (renderer == null || renderer.trim().isEmpty()) {
            throw new RenderException("OpenGL ES context reports no GL_RENDERER");
        }
        if (!isAtLeastEs3(version)) {
            throw new RenderException("OpenGL ES 3.0 or newer is required, context reports '" + version + "'");
        }
        int maxTextureSize = GlesObjects.getInteger(GLES20.GL_MAX_TEXTURE_SIZE);
        if (maxTextureSize < 256) {
            throw new RenderException("OpenGL ES driver reported invalid GL_MAX_TEXTURE_SIZE " + maxTextureSize);
        }
        return new AndroidGlesBackend(version, renderer, maxTextureSize);
    }

    /** 从 {@code "OpenGL ES 3.0 V@..."} 等字符串解析主要版本。 */
    static boolean isAtLeastEs3(String version) {
        String prefix = "OpenGL ES";
        int index = version.indexOf(prefix);
        if (index < 0) {
            return false;
        }
        int cursor = index + prefix.length();
        while (cursor < version.length() && (version.charAt(cursor) == ' ' || version.charAt(cursor) == '-')) {
            cursor++;
        }
        int start = cursor;
        while (cursor < version.length() && Character.isDigit(version.charAt(cursor))) {
            cursor++;
        }
        if (cursor == start) {
            return false;
        }
        try {
            return Integer.parseInt(version.substring(start, cursor)) >= 3;
        } catch (NumberFormatException invalid) {
            return false;
        }
    }

    public String version() {
        return version;
    }

    public String renderer() {
        return renderer;
    }

    @Override
    public BackendKind kind() {
        return BackendKind.OPENGL_ES;
    }

    @Override
    public RenderDevice createDevice(RenderDeviceConfig config) {
        if (closed) {
            throw new RenderException("Android GLES backend is closed");
        }
        if (config == null) {
            throw new NullPointerException("config");
        }
        if (device != null) {
            throw new RenderException("Android GLES backend supports one device per EGL context");
        }
        device = new AndroidGlesDevice(config, version, renderer, maxTextureSize);
        return device;
    }

    @Override
    public void close() {
        closed = true;
        if (device != null) {
            device.close();
        }
    }
}
