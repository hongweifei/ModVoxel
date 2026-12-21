package dev.modvoxel.desktop.vk;

import dev.modvoxel.render.RenderException;
import dev.modvoxel.render.mesh.MeshBuffer;
import dev.modvoxel.render.mesh.MeshData;
import dev.modvoxel.render.mesh.MeshUsage;
import dev.modvoxel.render.mesh.VertexLayout;
import org.lwjgl.vulkan.VK10;

import java.nio.FloatBuffer;
import java.nio.IntBuffer;

/** Vulkan 顶点/索引缓冲区；静态网格存在于设备本地内存中，动态的被映射。 */
public final class VulkanMeshBuffer implements MeshBuffer {

    private final VulkanDevice device;
    private final MeshUsage usage;
    private final VertexLayout layout;
    private VulkanBuffer vertexBuffer;
    private VulkanBuffer indexBuffer;
    private FloatBuffer vertexMappedFloats;
    private IntBuffer indexMappedInts;
    private long vertexCapacity;
    private long indexCapacity;
    private int vertexCount;
    private int indexCount;
    private boolean closed;

    VulkanMeshBuffer(VulkanDevice device, MeshData data, MeshUsage usage) {
        this.device = device;
        this.usage = usage;
        this.layout = data.layout();
        updateArrays(
                data.vertexDataUnsafe(), data.vertexCount(),
                data.indexDataUnsafe(), data.indexCount());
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
            throw new IllegalStateException("Vulkan mesh buffer is closed");
        }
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
        if (closed) {
            throw new IllegalStateException("Vulkan mesh buffer is closed");
        }
        if (!rawLayout.equals(layout)) {
            throw new IllegalArgumentException(
                    "Mesh buffer layout mismatch: buffer " + layout + ", data " + rawLayout);
        }
        if (vertexCountValue * layout.floatsPerVertex() > vertices.length
                || indexCountValue > indices.length) {
            throw new IllegalArgumentException("Raw mesh arrays are smaller than supplied counts");
        }
        updateArrays(vertices, vertexCountValue, indices, indexCountValue);
    }

    private void updateArrays(
            float[] vertices, int vertexCountValue, int[] indices, int indexCountValue) {
        int floatCount = vertexCountValue * layout.floatsPerVertex();
        long vertexBytes = (long) floatCount * Float.BYTES;
        long indexBytes = (long) indexCountValue * Integer.BYTES;
        // 持久主机可见一致缓冲区避免每区块分段分配和
        // 队列空闲传输往返；静态和动态网格缓冲区上传到位。
        if (vertexBytes > vertexCapacity) {
            device.waitIdle();
            if (vertexBuffer != null) {
                vertexBuffer.close();
            }
            vertexCapacity = Math.max(vertexBytes, 256L);
            vertexBuffer = device.createBuffer(
                    vertexCapacity,
                    VK10.VK_BUFFER_USAGE_VERTEX_BUFFER_BIT,
                    VK10.VK_MEMORY_PROPERTY_HOST_VISIBLE_BIT | VK10.VK_MEMORY_PROPERTY_HOST_COHERENT_BIT,
                    true);
            if (vertexCapacity > Integer.MAX_VALUE) {
                throw new RenderException("Vulkan vertex buffer exceeds 2 GiB");
            }
            vertexMappedFloats = vertexBuffer.mappedBuffer((int) vertexCapacity).asFloatBuffer();
        }
        if (indexBytes > indexCapacity) {
            device.waitIdle();
            if (indexBuffer != null) {
                indexBuffer.close();
            }
            indexCapacity = Math.max(indexBytes, 256L);
            indexBuffer = device.createBuffer(
                    indexCapacity,
                    VK10.VK_BUFFER_USAGE_INDEX_BUFFER_BIT,
                    VK10.VK_MEMORY_PROPERTY_HOST_VISIBLE_BIT | VK10.VK_MEMORY_PROPERTY_HOST_COHERENT_BIT,
                    true);
            if (indexCapacity > Integer.MAX_VALUE) {
                throw new RenderException("Vulkan index buffer exceeds 2 GiB");
            }
            indexMappedInts = indexBuffer.mappedBuffer((int) indexCapacity).asIntBuffer();
        }
        if (vertexBytes > 0) {
            vertexMappedFloats.clear();
            vertexMappedFloats.put(vertices, 0, floatCount);
        }
        if (indexBytes > 0) {
            indexMappedInts.clear();
            indexMappedInts.put(indices, 0, indexCountValue);
        }
        this.vertexCount = vertexCountValue;
        this.indexCount = indexCountValue;
    }

    long vertexBufferHandle() {
        if (vertexBuffer == null) {
            throw new RenderException("Vulkan mesh buffer has no vertex buffer");
        }
        return vertexBuffer.handle();
    }

    long indexBufferHandle() {
        if (indexBuffer == null) {
            throw new RenderException("Vulkan mesh buffer has no index buffer");
        }
        return indexBuffer.handle();
    }

    private void closeBuffers() {
        if (vertexBuffer != null) {
            vertexBuffer.close();
            vertexBuffer = null;
        }
        if (indexBuffer != null) {
            indexBuffer.close();
            indexBuffer = null;
        }
        vertexMappedFloats = null;
        indexMappedInts = null;
        vertexCapacity = 0L;
        indexCapacity = 0L;
    }

    @Override
    public void close() {
        if (closed) {
            return;
        }
        closed = true;
        closeBuffers();
        vertexCount = 0;
        indexCount = 0;
    }
}
