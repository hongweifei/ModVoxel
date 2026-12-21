package dev.modvoxel.client.world;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.client.TestWorld;
import dev.modvoxel.client.scene.SceneCamera;
import dev.modvoxel.engine.world.World;
import dev.modvoxel.render.BackendKind;
import dev.modvoxel.render.RenderCapabilities;
import dev.modvoxel.render.RenderDevice;
import dev.modvoxel.render.RenderSurface;
import dev.modvoxel.render.SurfaceDescriptor;
import dev.modvoxel.render.mesh.MeshBuffer;
import dev.modvoxel.render.mesh.MeshData;
import dev.modvoxel.render.mesh.MeshUsage;
import dev.modvoxel.render.pipeline.PipelineDescriptor;
import dev.modvoxel.render.pipeline.RenderPipeline;
import dev.modvoxel.render.pipeline.ShaderModule;
import dev.modvoxel.render.pipeline.ShaderSource;
import dev.modvoxel.render.scene.Camera;
import dev.modvoxel.render.scene.Frustum;
import dev.modvoxel.render.texture.Texture;
import dev.modvoxel.render.texture.TextureData;
import dev.modvoxel.render.texture.TextureDescriptor;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

/** 流体刻/网络同步改变 World 方块状态后，客户端网格必须自动重建并显示新的液面高度。 */
class ChunkRendererFluidUpdateTest {

    @Test
    void fluidStateChangesRebuildChunkMeshesAndUpdateSurfaceHeight() throws InterruptedException {
        TestWorld fixture = TestWorld.create();
        World world = fixture.newWorld();
        world.setBlockState(8, 1, 8, fixture.stone.defaultState());
        world.setBlockState(8, 2, 8, waterState(fixture, 8, false));
        RecordingDevice device = new RecordingDevice();
        ChunkRenderer chunks = createRenderer(fixture, world, device);
        try {
            SceneCamera sceneCamera = new SceneCamera(
                    new Vec3(8.5, 5.0, 12.5), 0.0f, -35.0f, 70.0f, 0.1f);
            float aspect = 1280.0f / 720.0f;
            Camera camera = sceneCamera.toCamera(aspect, 96.0f);
            Frustum frustum = Frustum.fromViewProjection(camera.viewProjection(aspect));
            Vec3 eye = sceneCamera.eyePosition();

            pumpUntilUpload(chunks, eye, frustum, 1L);
            assertEquals(2.0f + 8.0f / 9.0f, maxLiquidY(device), 1.0e-5f,
                    "source water must render at FluidState height");

            long beforeLevelChange = chunks.uploadCount();
            world.setBlockState(8, 2, 8, waterState(fixture, 4, false));
            pumpUntilUpload(chunks, eye, frustum, beforeLevelChange + 1L);
            assertEquals(2.0f + 4.0f / 9.0f, maxLiquidY(device), 1.0e-5f,
                    "flowing level 4 update must replace the full-height mesh");

            long beforeFalling = chunks.uploadCount();
            world.setBlockState(8, 2, 8, waterState(fixture, 8, true));
            pumpUntilUpload(chunks, eye, frustum, beforeFalling + 1L);
            assertEquals(3.0f, maxLiquidY(device), 1.0e-5f,
                    "falling water update must raise the mesh to full cell height");

            long beforeRemoval = chunks.uploadCount();
            world.setBlockState(8, 2, 8, fixture.air.defaultState());
            pumpUntilUpload(chunks, eye, frustum, beforeRemoval + 1L);
            assertTrue(Float.isNaN(maxLiquidY(device)),
                    "draining a fluid cell must remove stale translucent liquid geometry");
        } finally {
            chunks.close();
            device.close();
        }
    }

    @Test
    void fluidChangesAtChunkBorderRemeshTheAdjacentChunk() throws InterruptedException {
        TestWorld fixture = TestWorld.create();
        World world = fixture.newWorld();
        for (int x = 15; x <= 16; x++) {
            world.setBlockState(x, 1, 8, fixture.stone.defaultState());
            world.setBlockState(x, 2, 8, waterState(fixture, 8, false));
        }
        RecordingDevice device = new RecordingDevice();
        ChunkRenderer chunks = createRenderer(fixture, world, device);
        try {
            SceneCamera sceneCamera = new SceneCamera(
                    new Vec3(8.5, 5.0, 12.5), 0.0f, -35.0f, 70.0f, 0.1f);
            float aspect = 1280.0f / 720.0f;
            Camera camera = sceneCamera.toCamera(aspect, 96.0f);
            Frustum frustum = Frustum.fromViewProjection(camera.viewProjection(aspect));
            Vec3 eye = sceneCamera.eyePosition();

            pumpUntilUpload(chunks, eye, frustum, 1L);
            long before = chunks.uploadCount();
            world.setBlockState(16, 2, 8, waterState(fixture, 4, false));
            pumpUntilUpload(chunks, eye, frustum, before + 2L);
            assertTrue(chunks.uploadCount() >= before + 2L,
                    "border fluid change must rebuild both the owning chunk and its neighbor");
        } finally {
            chunks.close();
            device.close();
        }
    }

    private static ChunkRenderer createRenderer(TestWorld fixture, World world, RecordingDevice device) {
        ProceduralAtlas atlas = ProceduralAtlas.generate(
                world.registries().registry(Registries.BLOCK),
                world.registries().registry(Registries.FLUID),
                world.registries().registry(Registries.ENTITY_TYPE),
                world.registries().registry(Registries.ITEM));
        BlockVisuals visuals = new BlockVisuals(
                world.registries().registry(Registries.BLOCK),
                world.registries().registry(Registries.FLUID),
                atlas,
                ResourceLocation.of("test", "air"));
        return new ChunkRenderer(device, world, visuals, 1, false, 1, 64, 0L);
    }

    private static BlockState waterState(TestWorld fixture, int level, boolean falling) {
        return fixture.water.defaultState()
                .with(TestWorld.FLUID_LEVEL, level)
                .with(TestWorld.FLUID_FALLING, falling);
    }

    private static void pumpUntilUpload(
            ChunkRenderer chunks, Vec3 eye, Frustum frustum, long minimumUploads) throws InterruptedException {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        int stable = 0;
        long lastUploads = -1L;
        while (System.nanoTime() < deadline) {
            chunks.update(eye, frustum);
            long uploads = chunks.uploadCount();
            if (uploads >= minimumUploads
                    && chunks.pendingBuildCount() == 0
                    && chunks.readyBuildCount() == 0
                    && uploads == lastUploads) {
                stable++;
                if (stable >= 3) {
                    return;
                }
            } else {
                stable = 0;
            }
            lastUploads = uploads;
            Thread.sleep(2L);
        }
        fail("Timed out waiting for chunk mesh upload; uploads=" + chunks.uploadCount()
                + " pending=" + chunks.pendingBuildCount() + " ready=" + chunks.readyBuildCount());
    }

    private static float maxLiquidY(RecordingDevice device) {
        int floats = VoxelMesher.LAYOUT.floatsPerVertex();
        float maxY = Float.NaN;
        for (RecordingMeshBuffer buffer : device.buffers) {
            if (buffer.closed || buffer.layout == null || !buffer.layout.equals(VoxelMesher.LAYOUT)) {
                continue;
            }
            for (int vertex = 0; vertex < buffer.vertexCount; vertex++) {
                int offset = vertex * floats;
                if (buffer.vertices[offset + 11] < 0.99f) {
                    float y = buffer.vertices[offset + 1];
                    maxY = Float.isNaN(maxY) ? y : Math.max(maxY, y);
                }
            }
        }
        return maxY;
    }

    private static final class RecordingDevice implements RenderDevice {
        final List<RecordingMeshBuffer> buffers = new ArrayList<>();

        @Override
        public BackendKind backendKind() {
            return BackendKind.OPENGL_ES;
        }

        @Override
        public RenderCapabilities capabilities() {
            return new RenderCapabilities(BackendKind.OPENGL_ES, "fluid-update-test", 256, 1, false, false);
        }

        @Override
        public RenderSurface createSurface(SurfaceDescriptor descriptor) {
            throw new UnsupportedOperationException("surface not needed for mesh update tests");
        }

        @Override
        public MeshBuffer createMeshBuffer(MeshData data, MeshUsage usage) {
            RecordingMeshBuffer buffer = new RecordingMeshBuffer(usage);
            buffer.update(data);
            buffers.add(buffer);
            return buffer;
        }

        @Override
        public Texture createTexture(TextureDescriptor descriptor, TextureData data) {
            throw new UnsupportedOperationException("texture not needed for mesh update tests");
        }

        @Override
        public ShaderModule compileShader(ShaderSource source) {
            throw new UnsupportedOperationException("shader not needed for mesh update tests");
        }

        @Override
        public RenderPipeline createPipeline(PipelineDescriptor descriptor, List<ShaderModule> shaders) {
            throw new UnsupportedOperationException("pipeline not needed for mesh update tests");
        }

        @Override
        public void close() {
        }
    }

    private static final class RecordingMeshBuffer implements MeshBuffer {
        private final MeshUsage usage;
        private dev.modvoxel.render.mesh.VertexLayout layout;
        private float[] vertices = new float[0];
        private int vertexCount;
        private int indexCount;
        private boolean closed;

        private RecordingMeshBuffer(MeshUsage usage) {
            this.usage = usage;
        }

        @Override
        public MeshUsage usage() {
            return usage;
        }

        @Override
        public int vertexCount() {
            return vertexCount;
        }

        @Override
        public int indexCount() {
            return indexCount;
        }

        @Override
        public void update(MeshData data) {
            if (closed) {
                throw new IllegalStateException("Mesh buffer is closed");
            }
            layout = data.layout();
            vertexCount = data.vertexCount();
            indexCount = data.indexCount();
            vertices = Arrays.copyOf(
                    data.vertexDataUnsafe(), vertexCount * layout.floatsPerVertex());
        }

        @Override
        public void close() {
            closed = true;
            vertices = new float[0];
            vertexCount = 0;
            indexCount = 0;
        }
    }
}
