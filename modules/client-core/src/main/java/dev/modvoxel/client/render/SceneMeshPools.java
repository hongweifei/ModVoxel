package dev.modvoxel.client.render;

import dev.modvoxel.client.world.HudBuilder;
import dev.modvoxel.render.RenderDevice;
import dev.modvoxel.render.RenderException;
import dev.modvoxel.render.mesh.MeshBuffer;
import dev.modvoxel.render.mesh.MeshData;
import dev.modvoxel.render.mesh.MeshUsage;
import dev.modvoxel.render.mesh.PrimitiveTopology;
import dev.modvoxel.render.mesh.VertexLayout;

import java.util.Arrays;

/** 每个帧-in-flight GPU 网格缓冲区池，具有内容签名上传重复数据删除功能。 */
final class SceneMeshPools implements AutoCloseable {

    private final RenderDevice device;
    private final int slots;
    private final MeshBuffer[] skyBuffers;
    private final MeshBuffer[] hudBuffers;
    private final MeshBuffer[] hudOverlayBuffers;
    private final MeshBuffer[] entityOpaqueBuffers;
    private final MeshBuffer[] entityTranslucentBuffers;
    private final MeshBuffer[] crackBuffers;
    private final MeshBuffer[] overlayBuffers;
    private final MeshBuffer[] particleBuffers;
    private final long[] skySignatures;
    private final long[] hudSignatures;
    private final long[] hudOverlaySignatures;
    private final long[] entityOpaqueSignatures;
    private final long[] entityTranslucentSignatures;
    private final long[] crackSignatures;
    private final long[] overlaySignatures;
    private final long[] particleSignatures;
    private final MeshBuffer[][] textBuffers;
    private final long[][] textBufferSignatures;

    SceneMeshPools(RenderDevice device, int slots, int maxTextPages) {
        if (slots < 1) {
            throw new IllegalArgumentException("slots must be positive, got " + slots);
        }
        if (maxTextPages < 0) {
            throw new IllegalArgumentException("maxTextPages must not be negative");
        }
        this.device = device;
        this.slots = slots;
        this.hudBuffers = new MeshBuffer[slots];
        this.skyBuffers = new MeshBuffer[slots];
        this.hudOverlayBuffers = new MeshBuffer[slots];
        this.entityOpaqueBuffers = new MeshBuffer[slots];
        this.entityTranslucentBuffers = new MeshBuffer[slots];
        this.crackBuffers = new MeshBuffer[slots];
        this.overlayBuffers = new MeshBuffer[slots];
        this.particleBuffers = new MeshBuffer[slots];
        MeshData emptyHud = new MeshData(
                HudBuilder.LAYOUT, new float[0], new int[0], PrimitiveTopology.TRIANGLES);
        try {
            for (int index = 0; index < slots; index++) {
                hudBuffers[index] = device.createMeshBuffer(emptyHud, MeshUsage.DYNAMIC);
            }
        } catch (RuntimeException | Error failure) {
            closeQuietly(failure);
            throw failure;
        }
        this.skySignatures = emptySignatures(slots);
        this.hudSignatures = emptySignatures(slots);
        this.hudOverlaySignatures = emptySignatures(slots);
        this.entityOpaqueSignatures = emptySignatures(slots);
        this.entityTranslucentSignatures = emptySignatures(slots);
        this.crackSignatures = emptySignatures(slots);
        this.overlaySignatures = emptySignatures(slots);
        this.particleSignatures = emptySignatures(slots);
        this.textBuffers = new MeshBuffer[slots][maxTextPages];
        this.textBufferSignatures = new long[slots][maxTextPages];
        for (long[] row : textBufferSignatures) {
            Arrays.fill(row, Long.MIN_VALUE);
        }
    }

    int slots() {
        return slots;
    }

    MeshBuffer[] skyBuffers() {
        return skyBuffers;
    }

    long[] skySignatures() {
        return skySignatures;
    }

    MeshBuffer[] hudBuffers() {
        return hudBuffers;
    }

    long[] hudSignatures() {
        return hudSignatures;
    }

    MeshBuffer[] hudOverlayBuffers() {
        return hudOverlayBuffers;
    }

    long[] hudOverlaySignatures() {
        return hudOverlaySignatures;
    }

    MeshBuffer[] entityOpaqueBuffers() {
        return entityOpaqueBuffers;
    }

    long[] entityOpaqueSignatures() {
        return entityOpaqueSignatures;
    }

    MeshBuffer[] entityTranslucentBuffers() {
        return entityTranslucentBuffers;
    }

    long[] entityTranslucentSignatures() {
        return entityTranslucentSignatures;
    }

    MeshBuffer[] crackBuffers() {
        return crackBuffers;
    }

    long[] crackSignatures() {
        return crackSignatures;
    }

    MeshBuffer[] overlayBuffers() {
        return overlayBuffers;
    }

    long[] overlaySignatures() {
        return overlaySignatures;
    }

    MeshBuffer[] particleBuffers() {
        return particleBuffers;
    }

    long[] particleSignatures() {
        return particleSignatures;
    }

    MeshBuffer[] textBuffers(int slot) {
        return textBuffers[slot];
    }

    long[] textSignatures(int slot) {
        return textBufferSignatures[slot];
    }

    MeshBuffer updateRaw(
            MeshBuffer[] pool,
            long[] signatures,
            int slot,
            VertexLayout layout,
            float[] vertices,
            int vertexCount,
            int[] indices,
            int indexCount,
            long signature) {
        if (indexCount == 0 || vertexCount == 0) {
            return null;
        }
        MeshBuffer buffer = pool[slot];
        if (buffer != null && signatures[slot] == signature) {
            return buffer;
        }
        if (buffer == null) {
            buffer = device.createMeshBuffer(
                    new MeshData(layout, new float[0], new int[0], PrimitiveTopology.TRIANGLES),
                    MeshUsage.DYNAMIC);
            pool[slot] = buffer;
        }
        buffer.updateRaw(layout, vertices, vertexCount, indices, indexCount);
        signatures[slot] = signature;
        return buffer;
    }

    static long contentSignature(
            VertexLayout layout,
            float[] vertices,
            int vertexCount,
            int[] indices,
            int indexCount) {
        long hash = 0xCBF29CE484222325L;
        int floats = vertexCount * layout.floatsPerVertex();
        hash = mix(hash, floats);
        hash = mix(hash, indexCount);
        for (int index = 0; index < floats; index++) {
            hash = mix(hash, Float.floatToIntBits(vertices[index]));
        }
        for (int index = 0; index < indexCount; index++) {
            hash = mix(hash, indices[index]);
        }
        return hash == Long.MIN_VALUE ? 0L : hash;
    }

    private static long mix(long hash, long value) {
        return (hash ^ value) * 0x100000001B3L;
    }

    private static long[] emptySignatures(int slots) {
        long[] signatures = new long[slots];
        Arrays.fill(signatures, Long.MIN_VALUE);
        return signatures;
    }

    @Override
    public void close() {
        RuntimeException failure = null;
        for (MeshBuffer buffer : hudBuffers) {
            failure = closeBuffer(buffer, failure);
        }
        for (MeshBuffer[] pool : new MeshBuffer[][] {
                skyBuffers, hudOverlayBuffers, entityOpaqueBuffers, entityTranslucentBuffers,
                crackBuffers, overlayBuffers, particleBuffers}) {
            for (MeshBuffer buffer : pool) {
                failure = closeBuffer(buffer, failure);
            }
        }
        for (MeshBuffer[] pool : textBuffers) {
            for (MeshBuffer buffer : pool) {
                failure = closeBuffer(buffer, failure);
            }
        }
        if (failure != null) {
            throw failure;
        }
    }

    private void closeQuietly(Throwable failure) {
        for (MeshBuffer buffer : hudBuffers) {
            if (buffer != null) {
                try {
                    buffer.close();
                } catch (Exception closeError) {
                    failure.addSuppressed(closeError);
                }
            }
        }
    }

    private static RuntimeException closeBuffer(MeshBuffer buffer, RuntimeException failure) {
        if (buffer == null) {
            return failure;
        }
        try {
            buffer.close();
        } catch (RuntimeException error) {
            RuntimeException wrapped = error instanceof RenderException
                    ? error : new RenderException("Failed to close scene mesh buffer", error);
            if (failure == null) {
                return wrapped;
            }
            failure.addSuppressed(wrapped);
        }
        return failure;
    }
}
