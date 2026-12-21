package dev.modvoxel.client.render;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.client.text.FontCatalog;
import dev.modvoxel.client.text.FontMetrics;
import dev.modvoxel.client.text.GlyphAtlas;
import dev.modvoxel.client.text.GlyphBitmap;
import dev.modvoxel.client.text.GlyphSource;
import dev.modvoxel.client.ui.TextRenderer;
import dev.modvoxel.client.world.ProceduralAtlas;
import dev.modvoxel.render.BackendKind;
import dev.modvoxel.render.RenderCapabilities;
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
import dev.modvoxel.render.pipeline.ShaderStage;
import dev.modvoxel.render.texture.Texture;
import dev.modvoxel.render.texture.TextureData;
import dev.modvoxel.render.texture.TextureDescriptor;
import dev.modvoxel.render.texture.TextureFormat;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FontAtlasRegionUploadTest {

    @Test
    void uploadsSmallDirtyGlyphRegionsAcrossPagesWithoutOversizedBuffers() {
        GlyphAtlas glyphAtlas = new GlyphAtlas(64, 0, 2);
        GlyphSource source = new WideGlyphSource();
        TextRenderer text = new TextRenderer(FontCatalog.of(source), glyphAtlas);
        RecordingDevice device = new RecordingDevice();
        SceneRenderer renderer = new SceneRenderer(
                device,
                new FakeSurface(),
                ProceduralAtlas.generate(
                        List.of(ResourceLocation.of("modvoxel", "air")), List.of(), List.of()),
                dummyShaders(),
                text);

        renderer.syncFontAtlas();
        assertTrue(device.createdFontTextures().isEmpty());

        // 首先字形创建页面 0 并上传其初始整页脏矩形。
        assertNotNull(glyphAtlas.glyph(source, "g0", 12, false, false));
        renderer.syncFontAtlas();
        assertTrue(device.createdFontTextures().contains("font-atlas-0"));
        device.rawUpdates.clear();

        // 第 0 页上的第二个字形仅弄脏其 40x12 字形矩形，不会弄脏整个 64x64 页面。
        assertNotNull(glyphAtlas.glyph(source, "g1", 12, false, false));
        renderer.syncFontAtlas();
        RawUpdate smallPage0 = lastRawUpdate(device);
        assertEquals("font-atlas-0", smallPage0.textureName());
        assertEquals(40, smallPage0.width());
        assertEquals(12, smallPage0.height());
        assertEquals(TextureFormat.R8, smallPage0.format());
        assertEquals(40 * 12, smallPage0.length());
        assertEquals(40 * 12, smallPage0.bytes().length);
        assertTrue(smallPage0.sourceArrayLength() > smallPage0.length(),
                "raw update must accept the retained oversized scratch buffer");

        // 填充页 0，然后强制页 1 并验证其小脏更新。
        device.rawUpdates.clear();
        for (int index = 2; index < 5; index++) {
            assertNotNull(glyphAtlas.glyph(source, "g" + index, 12, false, false));
            renderer.syncFontAtlas();
        }
        assertNotNull(glyphAtlas.glyph(source, "g5", 12, false, false));
        renderer.syncFontAtlas();
        assertTrue(device.createdFontTextures().contains("font-atlas-1"));
        device.rawUpdates.clear();

        assertNotNull(glyphAtlas.glyph(source, "g6", 12, false, false));
        renderer.syncFontAtlas();
        RawUpdate smallPage1 = lastRawUpdate(device);
        assertEquals("font-atlas-1", smallPage1.textureName());
        assertEquals(40, smallPage1.width());
        assertEquals(12, smallPage1.height());
        assertEquals(40 * 12, smallPage1.length());
        assertEquals(2, glyphAtlas.pageCount());
        assertFalse(device.rawUpdates.isEmpty());
    }

    private static RawUpdate lastRawUpdate(RecordingDevice device) {
        assertFalse(device.rawUpdates.isEmpty(), "expected a region update");
        return device.rawUpdates.get(device.rawUpdates.size() - 1);
    }

    private static SceneShaders dummyShaders() {
        ShaderSource vertex = new ShaderSource(ShaderStage.VERTEX, "main", "void main() {}");
        ShaderSource fragment = new ShaderSource(ShaderStage.FRAGMENT, "main", "void main() {}");
        return new SceneShaders(vertex, fragment, vertex, fragment, vertex, fragment, vertex, fragment);
    }

    private static final class WideGlyphSource implements GlyphSource {
        @Override
        public String id() {
            return "wide";
        }

        @Override
        public boolean covers(int codePoint) {
            return codePoint != 0;
        }

        @Override
        public FontMetrics metrics(int pixelSize, boolean bold, boolean italic) {
            return new FontMetrics(10, 2, 0);
        }

        @Override
        public GlyphBitmap rasterize(String cluster, int pixelSize, boolean bold, boolean italic) {
            byte[] alpha = new byte[40 * 12];
            Arrays.fill(alpha, (byte) 0x7F);
            return new GlyphBitmap(40, 12, 0, 0, 40.0f, alpha);
        }
    }

    private record RawUpdate(
            String textureName,
            int x,
            int y,
            int width,
            int height,
            TextureFormat format,
            byte[] bytes,
            int sourceArrayLength) {
        int length() {
            return bytes.length;
        }
    }

    private static final class RecordingDevice implements ClientRenderDevice {
        final List<String> createdTextures = new ArrayList<>();
        final List<RawUpdate> rawUpdates = new ArrayList<>();

        List<String> createdFontTextures() {
            List<String> fonts = new ArrayList<>();
            for (String name : createdTextures) {
                if (name.startsWith("font-atlas")) {
                    fonts.add(name);
                }
            }
            return fonts;
        }

        @Override
        public BackendKind backendKind() {
            return BackendKind.OPENGL_ES;
        }

        @Override
        public RenderCapabilities capabilities() {
            return new RenderCapabilities(BackendKind.OPENGL_ES, "test", 1024, 2, false, false);
        }

        @Override
        public RenderSurface createSurface(SurfaceDescriptor descriptor) {
            return new FakeSurface();
        }

        @Override
        public MeshBuffer createMeshBuffer(MeshData data, MeshUsage usage) {
            return new FakeMeshBuffer(usage);
        }

        @Override
        public Texture createTexture(TextureDescriptor descriptor, TextureData data) {
            Objects.requireNonNull(descriptor, "descriptor");
            Objects.requireNonNull(data, "data");
            createdTextures.add(descriptor.name());
            return new FakeTexture(descriptor, data.width(), data.height());
        }

        @Override
        public void updateTexture(
                Texture texture, int x, int y, int width, int height, TextureData data) {
            throw new AssertionError("SceneRenderer must use updateTextureRaw for glyph regions");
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
            Objects.requireNonNull(texture, "texture");
            Objects.requireNonNull(format, "format");
            Objects.requireNonNull(pixels, "pixels");
            assertEquals((long) width * height * format.bytesPerPixel(), length);
            assertTrue(offset >= 0 && (long) offset + length <= pixels.length);
            byte[] bytes = Arrays.copyOfRange(pixels, offset, offset + length);
            rawUpdates.add(new RawUpdate(
                    texture.descriptor().name(), x, y, width, height, format, bytes, pixels.length));
        }

        @Override
        public ShaderModule compileShader(ShaderSource source) {
            return new FakeShaderModule(source.stage());
        }

        @Override
        public RenderPipeline createPipeline(PipelineDescriptor descriptor, List<ShaderModule> shaders) {
            return new FakePipeline(descriptor);
        }

        @Override
        public FrameSession beginFrame(RenderFrame frame, int width, int height) {
            throw new UnsupportedOperationException("Not used by this test");
        }

        @Override
        public void close() {
        }
    }

    private static final class FakeTexture implements Texture {
        private final TextureDescriptor descriptor;
        private final int width;
        private final int height;

        private FakeTexture(TextureDescriptor descriptor, int width, int height) {
            this.descriptor = descriptor;
            this.width = width;
            this.height = height;
        }

        @Override
        public TextureDescriptor descriptor() {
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
        public void close() {
        }
    }

    private static final class FakeMeshBuffer implements MeshBuffer {
        private final MeshUsage usage;

        private FakeMeshBuffer(MeshUsage usage) {
            this.usage = usage;
        }

        @Override
        public MeshUsage usage() {
            return usage;
        }

        @Override
        public int vertexCount() {
            return 0;
        }

        @Override
        public int indexCount() {
            return 0;
        }

        @Override
        public void update(MeshData data) {
        }

        @Override
        public void close() {
        }
    }

    private static final class FakeShaderModule implements ShaderModule {
        private final ShaderStage stage;

        private FakeShaderModule(ShaderStage stage) {
            this.stage = stage;
        }

        @Override
        public ShaderStage stage() {
            return stage;
        }

        @Override
        public String entryPoint() {
            return "main";
        }

        @Override
        public void close() {
        }
    }

    private static final class FakePipeline implements RenderPipeline {
        private final PipelineDescriptor descriptor;

        private FakePipeline(PipelineDescriptor descriptor) {
            this.descriptor = Objects.requireNonNull(descriptor, "descriptor");
        }

        @Override
        public PipelineDescriptor descriptor() {
            return descriptor;
        }

        @Override
        public void close() {
        }
    }

    private static final class FakeSurface implements RenderSurface {
        private final SurfaceDescriptor descriptor = SurfaceDescriptor.offscreen(64, 64);

        @Override
        public SurfaceDescriptor descriptor() {
            return descriptor;
        }

        @Override
        public int width() {
            return 64;
        }

        @Override
        public int height() {
            return 64;
        }

        @Override
        public boolean isClosed() {
            return false;
        }

        @Override
        public RenderFrame acquireFrame() {
            throw new UnsupportedOperationException("Not used by this test");
        }

        @Override
        public void close() {
        }
    }
}
