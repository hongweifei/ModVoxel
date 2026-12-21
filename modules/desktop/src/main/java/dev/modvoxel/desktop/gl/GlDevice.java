package dev.modvoxel.desktop.gl;

import dev.modvoxel.desktop.client.ClientWindow;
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
import java.util.List;
import java.util.Objects;

/** OpenGL / OpenGL ES 设备共享一个 GLFW 窗口上下文。 */
public final class GlDevice implements ClientRenderDevice {

    private final ClientWindow window;
    private final GlApi api;
    private final BackendKind kind;
    private final RenderCapabilities capabilities;
    private final String versionDescription;
    private boolean closed;

    GlDevice(
            ClientWindow window,
            GlApi api,
            BackendKind kind,
            RenderCapabilities capabilities,
            String versionDescription) {
        this.window = Objects.requireNonNull(window, "window");
        this.api = Objects.requireNonNull(api, "api");
        this.kind = Objects.requireNonNull(kind, "kind");
        this.capabilities = Objects.requireNonNull(capabilities, "capabilities");
        this.versionDescription = Objects.requireNonNull(versionDescription, "versionDescription");
    }

    public String versionDescription() {
        return versionDescription;
    }

    public ClientWindow window() {
        return window;
    }

    public boolean isClosed() {
        return closed;
    }

    @Override
    public BackendKind backendKind() {
        return kind;
    }

    @Override
    public RenderCapabilities capabilities() {
        return capabilities;
    }

    @Override
    public RenderSurface createSurface(SurfaceDescriptor descriptor) {
        requireOpen();
        Objects.requireNonNull(descriptor, "descriptor");
        return new GlSurface(this, window, descriptor);
    }

    @Override
    public MeshBuffer createMeshBuffer(MeshData data, MeshUsage usage) {
        requireOpen();
        Objects.requireNonNull(data, "data");
        Objects.requireNonNull(usage, "usage");
        return new GlMeshBuffer(api, data, usage);
    }

    @Override
    public Texture createTexture(TextureDescriptor descriptor, TextureData data) {
        requireOpen();
        Objects.requireNonNull(descriptor, "descriptor");
        Objects.requireNonNull(data, "data");
        return new GlTexture(api, descriptor, data);
    }

    @Override
    public void updateTexture(Texture texture, int x, int y, int width, int height, TextureData data) {
        requireOpen();
        Objects.requireNonNull(texture, "texture");
        Objects.requireNonNull(data, "data");
        if (!(texture instanceof GlTexture glTexture)) {
            throw new RenderException("Texture was not created by an OpenGL device");
        }
        glTexture.updateRegion(x, y, width, height, data);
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
        if (!(texture instanceof GlTexture glTexture)) {
            throw new RenderException("Texture was not created by an OpenGL device");
        }
        glTexture.updateRegionRaw(x, y, width, height, format, pixels, offset, length);
    }

    @Override
    public ShaderModule compileShader(ShaderSource source) {
        requireOpen();
        Objects.requireNonNull(source, "source");
        return new GlShaderModule(api, source);
    }

    @Override
    public RenderPipeline createPipeline(PipelineDescriptor descriptor, List<ShaderModule> shaders) {
        requireOpen();
        Objects.requireNonNull(descriptor, "descriptor");
        Objects.requireNonNull(shaders, "shaders");
        for (ShaderModule shader : shaders) {
            Objects.requireNonNull(shader, "shaders must not contain null");
        }
        return new GlPipeline(api, descriptor, shaders);
    }

    @Override
    public FrameSession beginFrame(RenderFrame frame, int width, int height) {
        requireOpen();
        Objects.requireNonNull(frame, "frame");
        if (width < 0 || height < 0) {
            throw new IllegalArgumentException("Frame dimensions must not be negative, got " + width + "x" + height);
        }
        return new GlFrameSession(api, width, height);
    }

    private void requireOpen() {
        if (closed) {
            throw new RenderException("OpenGL device is closed");
        }
    }

    @Override
    public void close() {
        closed = true;
    }
}
