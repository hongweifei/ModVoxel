package dev.modvoxel.render.mesh;

/**
 * 设备网格缓冲区。关闭释放 GPU 内存；之后缓冲区无效。
 */
public interface MeshBuffer extends AutoCloseable {

    /**
     * 原始数组的可选免分配上传路径。默认委托为 {@link #update(MeshData)}；桌面实现会覆盖它以避免复制。
     */
    default void updateRaw(
            VertexLayout layout,
            float[] vertices,
            int vertexCount,
            int[] indices,
            int indexCount) {
        update(MeshData.owned(
                layout,
                java.util.Arrays.copyOf(vertices, vertexCount * layout.floatsPerVertex()),
                java.util.Arrays.copyOf(indices, indexCount),
                PrimitiveTopology.TRIANGLES));
    }

    MeshUsage usage();

    int vertexCount();

    int indexCount();

    /** 替换缓冲区内容；使用它的管线需要兼容的布局/拓扑。 */
    void update(MeshData data);

    @Override
    void close();
}
