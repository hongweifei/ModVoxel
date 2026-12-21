package dev.modvoxel.android.render;

import dev.modvoxel.client.render.ClientRenderDevice;
import dev.modvoxel.render.BackendKind;
import dev.modvoxel.render.RenderCapabilities;
import dev.modvoxel.render.RenderDeviceConfig;
import dev.modvoxel.render.RenderException;
import dev.modvoxel.render.RenderFrame;
import dev.modvoxel.render.RenderSurface;
import dev.modvoxel.render.SurfaceDescriptor;
import dev.modvoxel.render.mesh.MeshBuffer;
import dev.modvoxel.render.mesh.MeshData;
import dev.modvoxel.render.mesh.MeshUsage;
import dev.modvoxel.render.pipeline.PipelineDescriptor;
import dev.modvoxel.render.pipeline.RenderPipeline;
import dev.modvoxel.render.pipeline.ShaderModule;
import dev.modvoxel.render.pipeline.ShaderSource;
import dev.modvoxel.render.texture.Texture;
import dev.modvoxel.render.texture.TextureData;
import dev.modvoxel.render.texture.TextureDescriptor;
import dev.modvoxel.render.texture.TextureFormat;

import java.nio.ByteBuffer;
import java.util.List;
import java.util.Objects;

/** GLES 3.0 客户端渲染设备绑定到 {@code GLSurfaceView} EGL 上下文。 */
public final class AndroidGlesDevice implements ClientRenderDevice {

    private final RenderCapabilities capabilities;
    private final String versionDescription;
    private boolean closed;
    private boolean uploadTracking;
    private long frameUploadNanos;
    private long frameUploadCount;
    private AndroidGlesFrameSession reusableSession;
    private ByteBuffer floatUploadScratch;
    private ByteBuffer intUploadScratch;
    private boolean glCheckEnabled;

    AndroidGlesDevice(RenderDeviceConfig config, String version, String renderer, int maxTextureSize) {
        Objects.requireNonNull(config, "config");
        this.capabilities = new RenderCapabilities(
                BackendKind.OPENGL_ES,
                renderer,
                maxTextureSize,
                2,
                false,
                false);
        this.versionDescription = version + " / " + renderer;
    }

    /** 启动诊断中使用的驱动程序版本和渲染器描述。 */
    public String versionDescription() {
        return versionDescription;
    }

    /** 启用基准测试使用的可选每帧 GL 上传计时。 */
    public void setUploadTrackingEnabled(boolean enabled) {
        this.uploadTracking = enabled;
    }

    boolean isUploadTracking() {
        return uploadTracking;
    }

    /** 在记录帧之前重置每个帧上传计数器。 */
    public void resetFrameUploadStats() {
        frameUploadNanos = 0L;
        frameUploadCount = 0L;
    }

    void recordUpload(long nanos) {
        if (uploadTracking) {
            frameUploadNanos += Math.max(0L, nanos);
            frameUploadCount++;
        }
    }

    public long frameUploadNanos() {
        return frameUploadNanos;
    }

    public long frameUploadCount() {
        return frameUploadCount;
    }

    ByteBuffer prepareFloatUpload(float[] data, int floatCount) {
        floatUploadScratch = GlesObjects.prepareFloats(floatUploadScratch, data, floatCount);
        return floatUploadScratch;
    }

    ByteBuffer prepareIntUpload(int[] data, int intCount) {
        intUploadScratch = GlesObjects.prepareInts(intUploadScratch, data, intCount);
        return intUploadScratch;
    }

    /** 启用每帧/诊断 glGetError 检查（默认情况下关闭）。 */
    public void setGlCheckEnabled(boolean enabled) {
        this.glCheckEnabled = enabled;
    }

    void checkGlError(String operation) {
        if (!glCheckEnabled) {
            return;
        }
        int error = android.opengl.GLES20.glGetError();
        if (error != android.opengl.GLES20.GL_NO_ERROR) {
            throw new RenderException("OpenGL ES error " + GlesObjects.glErrorName(error)
                    + " while " + operation);
        }
    }

    public boolean isClosed() {
        return closed;
    }

    @Override
    public BackendKind backendKind() {
        return BackendKind.OPENGL_ES;
    }

    @Override
    public RenderCapabilities capabilities() {
        return capabilities;
    }

    @Override
    public RenderSurface createSurface(SurfaceDescriptor descriptor) {
        requireOpen();
        Objects.requireNonNull(descriptor, "descriptor");
        return new AndroidGlesSurface(this, descriptor, descriptor.width(), descriptor.height());
    }

    @Override
    public MeshBuffer createMeshBuffer(MeshData data, MeshUsage usage) {
        requireOpen();
        Objects.requireNonNull(data, "data");
        Objects.requireNonNull(usage, "usage");
        return new AndroidGlesMeshBuffer(this, data, usage);
    }

    @Override
    public void updateTexture(Texture texture, int x, int y, int width, int height, TextureData data) {
        requireOpen();
        Objects.requireNonNull(texture, "texture");
        Objects.requireNonNull(data, "data");
        if (!(texture instanceof AndroidGlesTexture glesTexture)) {
            throw new RenderException("Texture was not created by the Android GLES device");
        }
        glesTexture.updateRegion(x, y, width, height, data);
    }

    @Override
    public void updateTextureRaw(
            Texture texture,
            int x,
            int y,
            int width,
            int height,
            TextureFormat format,
            byte[] pixels,
            int offset,
            int length) {
        requireOpen();
        Objects.requireNonNull(texture, "texture");
        Objects.requireNonNull(format, "format");
        Objects.requireNonNull(pixels, "pixels");
        if (!(texture instanceof AndroidGlesTexture glesTexture)) {
            throw new RenderException("Texture was not created by the Android GLES device");
        }
        glesTexture.updateRegionRaw(x, y, width, height, format, pixels, offset, length);
    }

    @Override
    public Texture createTexture(TextureDescriptor descriptor, TextureData data) {
        requireOpen();
        Objects.requireNonNull(descriptor, "descriptor");
        Objects.requireNonNull(data, "data");
        return new AndroidGlesTexture(this, descriptor, data);
    }

    @Override
    public ShaderModule compileShader(ShaderSource source) {
        requireOpen();
        Objects.requireNonNull(source, "source");
        return new AndroidGlesShaderModule(source);
    }

    @Override
    public RenderPipeline createPipeline(PipelineDescriptor descriptor, List<ShaderModule> shaders) {
        requireOpen();
        Objects.requireNonNull(descriptor, "descriptor");
        Objects.requireNonNull(shaders, "shaders");
        for (ShaderModule shader : shaders) {
            Objects.requireNonNull(shader, "shaders must not contain null");
        }
        return new AndroidGlesPipeline(descriptor, shaders);
    }

    @Override
    public FrameSession beginFrame(RenderFrame frame, int width, int height) {
        requireOpen();
        Objects.requireNonNull(frame, "frame");
        if (width < 1 || height < 1) {
            throw new IllegalArgumentException("Frame dimensions must be positive, got " + width + "x" + height);
        }
        if (reusableSession == null) {
            reusableSession = new AndroidGlesFrameSession();
        }
        reusableSession.reset(width, height);
        return reusableSession;
    }

    private void requireOpen() {
        if (closed) {
            throw new RenderException("Android GLES device is closed");
        }
    }

    @Override
    public void close() {
        if (closed) {
            return;
        }
        closed = true;
        reusableSession = null;
        floatUploadScratch = null;
        intUploadScratch = null;
    }
}
