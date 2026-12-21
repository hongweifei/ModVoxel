package dev.modvoxel.desktop.gl;

import dev.modvoxel.render.RenderException;
import dev.modvoxel.render.mesh.MeshBuffer;
import dev.modvoxel.render.mesh.MeshData;
import dev.modvoxel.render.mesh.MeshUsage;
import dev.modvoxel.render.mesh.VertexAttribute;
import dev.modvoxel.render.mesh.VertexLayout;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL15;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;

/** VAO/VBO/EBO 支持网格缓冲区 OpenGL 3.3 和 OpenGL ES 3.0。 */
public final class GlMeshBuffer implements MeshBuffer {

    private final GlApi api;
    private final MeshUsage usage;
    private VertexLayout layout;
    private int vao;
    private int vbo;
    private int ebo;
    private int vertexCount;
    private int indexCount;
    private ByteBuffer vertexStaging;
    private ByteBuffer indexStaging;
    private FloatBuffer vertexStagingFloats;
    private IntBuffer indexStagingInts;
    private boolean closed;

    GlMeshBuffer(GlApi api, MeshData data, MeshUsage usage) {
        this.api = api;
        this.usage = usage;
        this.layout = data.layout();
        this.vao = api.genVertexArray();
        this.vbo = api.genBuffer();
        this.ebo = api.genBuffer();
        api.bindVertexArray(vao);
        api.bindBuffer(GL15.GL_ARRAY_BUFFER, vbo);
        api.bindBuffer(GL15.GL_ELEMENT_ARRAY_BUFFER, ebo);
        int strideBytes = layout.floatsPerVertex() * Float.BYTES;
        int location = 0;
        for (VertexAttribute attribute : layout.attributes()) {
            api.enableVertexAttribArray(location);
            api.vertexAttribPointer(
                    location,
                    attribute.components(),
                    GL11.GL_FLOAT,
                    false,
                    strideBytes,
                    (long) attribute.offsetFloats() * Float.BYTES);
            location++;
        }
        upload(data);
        api.bindVertexArray(0);
        int error = api.getError();
        if (error != GL11.GL_NO_ERROR) {
            close();
            throw new RenderException("OpenGL error 0x" + Integer.toHexString(error) + " creating mesh buffer");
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
        if (!data.layout().equals(layout)) {
            throw new IllegalArgumentException(
                    "Mesh buffer layout mismatch: buffer " + layout + ", data " + data.layout());
        }
        updateArrays(
                data.vertexDataUnsafe(), data.vertexCount(),
                data.indexDataUnsafe(), data.indexCount());
    }

    @Override
    public void updateRaw(
            VertexLayout rawLayout,
            float[] vertices,
            int vertexCountValue,
            int[] indices,
            int indexCountValue) {
        requireOpen();
        if (!rawLayout.equals(layout)) {
            throw new IllegalArgumentException(
                    "Mesh buffer layout mismatch: buffer " + layout + ", data " + rawLayout);
        }
        int requiredFloats = vertexCountValue * layout.floatsPerVertex();
        if (requiredFloats > vertices.length || indexCountValue > indices.length) {
            throw new IllegalArgumentException("Raw mesh arrays are smaller than supplied counts");
        }
        updateArrays(vertices, vertexCountValue, indices, indexCountValue);
    }

    private void updateArrays(
            float[] vertices, int vertexCountValue, int[] indices, int indexCountValue) {
        api.bindVertexArray(vao);
        int drawUsage = usage == MeshUsage.STATIC ? GL15.GL_STATIC_DRAW : GL15.GL_DYNAMIC_DRAW;
        int floatCount = vertexCountValue * layout.floatsPerVertex();
        int vertexBytes = floatCount * Float.BYTES;
        if (vertexBytes > 0) {
            boolean temporary = usage == MeshUsage.STATIC;
            ByteBuffer staging = ensureStaging(temporary ? null : vertexStaging, vertexBytes);
            staging.clear();
            FloatBuffer floats;
            if (temporary) {
                floats = staging.asFloatBuffer();
            } else {
                if (vertexStaging != staging) {
                    vertexStaging = staging;
                    vertexStagingFloats = staging.asFloatBuffer();
                }
                floats = vertexStagingFloats;
            }
            floats.clear();
            floats.put(vertices, 0, floatCount);
            staging.position(0).limit(vertexBytes);
            api.bindBuffer(GL15.GL_ARRAY_BUFFER, vbo);
            api.bufferData(GL15.GL_ARRAY_BUFFER, staging, drawUsage);
            if (temporary) {
                MemoryUtil.memFree(staging);
            }
        }
        int indexBytes = indexCountValue * Integer.BYTES;
        if (indexBytes > 0) {
            boolean temporary = usage == MeshUsage.STATIC;
            ByteBuffer staging = ensureStaging(temporary ? null : indexStaging, indexBytes);
            staging.clear();
            IntBuffer ints;
            if (temporary) {
                ints = staging.asIntBuffer();
            } else {
                if (indexStaging != staging) {
                    indexStaging = staging;
                    indexStagingInts = staging.asIntBuffer();
                }
                ints = indexStagingInts;
            }
            ints.clear();
            ints.put(indices, 0, indexCountValue);
            staging.position(0).limit(indexBytes);
            api.bindBuffer(GL15.GL_ELEMENT_ARRAY_BUFFER, ebo);
            api.bufferData(GL15.GL_ELEMENT_ARRAY_BUFFER, staging, drawUsage);
            if (temporary) {
                MemoryUtil.memFree(staging);
            }
        }
        this.vertexCount = vertexCountValue;
        this.indexCount = indexCountValue;
        int error = api.getError();
        if (error != GL11.GL_NO_ERROR) {
            close();
            throw new RenderException("OpenGL error 0x" + Integer.toHexString(error) + " updating mesh buffer");
        }
    }

    private void upload(MeshData data) {
        updateArrays(
                data.vertexDataUnsafe(), data.vertexCount(),
                data.indexDataUnsafe(), data.indexCount());
    }

    private static ByteBuffer ensureStaging(ByteBuffer existing, int bytes) {
        if (existing != null && existing.capacity() >= bytes) {
            return existing;
        }
        if (existing != null) {
            MemoryUtil.memFree(existing);
        }
        return MemoryUtil.memAlloc(bytes).order(ByteOrder.nativeOrder());
    }

    void bind(GlApi api) {
        requireOpen();
        api.bindVertexArray(vao);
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
        if (ebo != 0) {
            api.deleteBuffer(ebo);
            ebo = 0;
        }
        if (vbo != 0) {
            api.deleteBuffer(vbo);
            vbo = 0;
        }
        if (vao != 0) {
            api.deleteVertexArray(vao);
            vao = 0;
        }
        if (vertexStaging != null) {
            MemoryUtil.memFree(vertexStaging);
            vertexStaging = null;
            vertexStagingFloats = null;
        }
        if (indexStaging != null) {
            MemoryUtil.memFree(indexStaging);
            indexStaging = null;
            indexStagingInts = null;
        }
    }
}
