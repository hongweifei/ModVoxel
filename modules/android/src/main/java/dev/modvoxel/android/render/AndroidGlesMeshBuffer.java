package dev.modvoxel.android.render;

import android.opengl.GLES20;
import android.opengl.GLES30;

import dev.modvoxel.render.RenderException;
import dev.modvoxel.render.mesh.MeshBuffer;
import dev.modvoxel.render.mesh.MeshData;
import dev.modvoxel.render.mesh.MeshUsage;
import dev.modvoxel.render.mesh.VertexAttribute;
import dev.modvoxel.render.mesh.VertexLayout;

import java.nio.ByteBuffer;
import java.util.Objects;

/** VAO/VBO/EBO 网格缓冲区使用 OpenGL ES 3.0 和可重复使用的直接上传缓冲区。 */
public final class AndroidGlesMeshBuffer implements MeshBuffer {

    private final AndroidGlesDevice device;
    private final MeshUsage usage;
    private VertexLayout layout;
    private final int vao;
    private final int vbo;
    private final int ebo;
    private int vertexCount;
    private int indexCount;
    private MeshData lastDynamicData;
    private boolean closed;

    AndroidGlesMeshBuffer(AndroidGlesDevice device, MeshData data, MeshUsage usage) {
        this.device = device;
        this.usage = usage;
        this.layout = data.layout();
        this.vao = GlesObjects.genVertexArray();
        this.vbo = GlesObjects.genBuffer();
        this.ebo = GlesObjects.genBuffer();
        if (vao == 0 || vbo == 0 || ebo == 0) {
            close();
            throw new RenderException("OpenGL ES failed to create mesh buffer objects");
        }
        GLES30.glBindVertexArray(vao);
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vbo);
        GLES20.glBindBuffer(GLES20.GL_ELEMENT_ARRAY_BUFFER, ebo);
        configureAttributes(layout);
        uploadData(layout, data.vertexDataUnsafe(), data.vertexCount(),
                data.indexDataUnsafe(), data.indexCount());
        if (usage == MeshUsage.DYNAMIC) {
            lastDynamicData = data;
        }
        GLES30.glBindVertexArray(0);
        int error = GLES20.glGetError();
        if (error != GLES20.GL_NO_ERROR) {
            close();
            throw new RenderException(
                    "OpenGL ES error " + GlesObjects.glErrorName(error) + " creating mesh buffer");
        }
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
        requireOpen();
        Objects.requireNonNull(data, "data");
        if (!data.layout().equals(layout)) {
            throw new IllegalArgumentException(
                    "Mesh buffer layout mismatch: buffer " + layout + ", data " + data.layout());
        }
        if (usage == MeshUsage.DYNAMIC && data == lastDynamicData) {
            return;
        }
        GLES30.glBindVertexArray(vao);
        uploadData(layout, data.vertexDataUnsafe(), data.vertexCount(),
                data.indexDataUnsafe(), data.indexCount());
        if (usage == MeshUsage.DYNAMIC) {
            lastDynamicData = data;
        }
        GLES30.glBindVertexArray(0);
        if (device != null) {
            device.checkGlError("updating mesh buffer");
        }
    }

    @Override
    public void updateRaw(VertexLayout newLayout, float[] vertices, int newVertexCount,
            int[] indices, int newIndexCount) {
        requireOpen();
        Objects.requireNonNull(newLayout, "layout");
        Objects.requireNonNull(vertices, "vertices");
        Objects.requireNonNull(indices, "indices");
        int stride = newLayout.floatsPerVertex();
        if (newVertexCount < 0 || newIndexCount < 0
                || (long) newVertexCount * stride > vertices.length
                || newIndexCount > indices.length) {
            throw new IllegalArgumentException(
                    "Mesh counts exceed backing arrays: vertices=" + newVertexCount
                            + " stride=" + stride + " array=" + vertices.length
                            + " indices=" + newIndexCount + " array=" + indices.length);
        }
        GLES30.glBindVertexArray(vao);
        if (!newLayout.equals(layout)) {
            layout = newLayout;
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vbo);
            GLES20.glBindBuffer(GLES20.GL_ELEMENT_ARRAY_BUFFER, ebo);
            configureAttributes(layout);
        }
        uploadData(layout, vertices, newVertexCount, indices, newIndexCount);
        lastDynamicData = null;
        GLES30.glBindVertexArray(0);
        if (device != null) {
            device.checkGlError("updating mesh buffer");
        }
    }

    private void configureAttributes(VertexLayout targetLayout) {
        int strideBytes = targetLayout.floatsPerVertex() * Float.BYTES;
        int location = 0;
        for (VertexAttribute attribute : targetLayout.attributes()) {
            GLES20.glEnableVertexAttribArray(location);
            GLES20.glVertexAttribPointer(
                    location,
                    attribute.components(),
                    GLES20.GL_FLOAT,
                    false,
                    strideBytes,
                    attribute.offsetFloats() * Float.BYTES);
            location++;
        }
    }

    private void uploadData(VertexLayout targetLayout, float[] vertices, int newVertexCount,
            int[] indices, int newIndexCount) {
        this.vertexCount = newVertexCount;
        this.indexCount = newIndexCount;
        if (newVertexCount == 0 || newIndexCount == 0) {
            return;
        }
        long start = device != null && device.isUploadTracking() ? System.nanoTime() : 0L;
        boolean dynamic = usage == MeshUsage.DYNAMIC;
        int drawUsage = dynamic ? GLES20.GL_DYNAMIC_DRAW : GLES20.GL_STATIC_DRAW;
        int floatCount = Math.multiplyExact(newVertexCount, targetLayout.floatsPerVertex());
        // 每次上传时重复使用一个 GL 线程设备暂存缓冲区。这避免了分配
        // 每静态区块新鲜直接 ByteBuffer（每个 KB 数百个，世界期间搅拌 GC）
        // 加载），并避免为每个动态网格保留一个本机暂存缓冲区。
        ByteBuffer floatUpload = device != null
                ? device.prepareFloatUpload(vertices, floatCount)
                : GlesObjects.prepareFloats(null, vertices, floatCount);
        ByteBuffer intUpload = device != null
                ? device.prepareIntUpload(indices, newIndexCount)
                : GlesObjects.prepareInts(null, indices, newIndexCount);
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vbo);
        GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER,
                Math.multiplyExact(floatCount, Float.BYTES), floatUpload, drawUsage);
        GLES20.glBindBuffer(GLES20.GL_ELEMENT_ARRAY_BUFFER, ebo);
        GLES20.glBufferData(GLES20.GL_ELEMENT_ARRAY_BUFFER,
                Math.multiplyExact(newIndexCount, Integer.BYTES), intUpload, drawUsage);
        if (start != 0L) {
            device.recordUpload(System.nanoTime() - start);
        }
    }

    void bind() {
        requireOpen();
        GLES30.glBindVertexArray(vao);
    }

    private void requireOpen() {
        if (closed) {
            throw new IllegalStateException("Mesh buffer is closed");
        }
    }

    @Override
    public void close() {
        if (closed) {
            return;
        }
        closed = true;
        lastDynamicData = null;
        GlesObjects.deleteBuffer(ebo);
        GlesObjects.deleteBuffer(vbo);
        GlesObjects.deleteVertexArray(vao);
    }
}
