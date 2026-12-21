package dev.modvoxel.render.mesh;

import java.util.Arrays;
import java.util.Objects;

/**
 * 不可变的 CPU 侧索引网格。
 *
 * <p>顶点是由 {@link #layout()} 描述的紧密堆积的交错浮点数；指数指的是顶点。输入数组在构造和访问时复制，因此网格值在验证后无法更改。</p>
 */
public final class MeshData {

    /** 使用 {@link VertexLayout#POSITION_COLOR_UV} 的空三角形网格。 */
    public static final MeshData EMPTY = new MeshData(
            VertexLayout.POSITION_COLOR_UV, new float[0], new int[0], PrimitiveTopology.TRIANGLES);

    private final VertexLayout layout;
    private final float[] vertices;
    private final int[] indices;
    private final PrimitiveTopology topology;

    /**
     * @param layout 顶点布局
     * @param vertices 交错顶点浮动；长度必须是布局步幅的倍数
     * @param indices 顶点指数；每个索引必须引用现有的顶点
     * @param topology 原始拓扑；索引计数必须在结构上有效
     */
    public MeshData(VertexLayout layout, float[] vertices, int[] indices, PrimitiveTopology topology) {
        this(layout, vertices, indices, topology, true);
    }

    private MeshData(
            VertexLayout layout,
            float[] vertices,
            int[] indices,
            PrimitiveTopology topology,
            boolean copyArrays) {
        this.layout = Objects.requireNonNull(layout, "layout");
        Objects.requireNonNull(vertices, "vertices");
        Objects.requireNonNull(indices, "indices");
        this.topology = Objects.requireNonNull(topology, "topology");
        if (vertices.length % layout.floatsPerVertex() != 0) {
            throw new IllegalArgumentException(
                    "Vertex float count " + vertices.length + " is not a multiple of stride "
                            + layout.floatsPerVertex());
        }
        int vertexCount = vertices.length / layout.floatsPerVertex();
        for (int index = 0; index < indices.length; index++) {
            int vertexIndex = indices[index];
            if (vertexIndex < 0 || vertexIndex >= vertexCount) {
                throw new IllegalArgumentException(
                        "Index " + index + " references vertex " + vertexIndex + " outside [0, " + vertexCount + ")");
            }
        }
        if (!topology.isValidIndexCount(indices.length)) {
            throw new IllegalArgumentException(
                    "Index count " + indices.length + " is invalid for topology " + topology);
        }
        this.vertices = copyArrays ? vertices.clone() : vertices;
        this.indices = copyArrays ? indices.clone() : indices;
    }

    /**
     * 创建一个网格，它无需复制即可获取所提供数组的所有权。调用者在传递数组后不得改变数组；由已经分配精确大小输出数组的每个帧网格构建器使用。
     */
    public static MeshData owned(
            VertexLayout layout, float[] vertices, int[] indices, PrimitiveTopology topology) {
        return new MeshData(layout, vertices, indices, topology, false);
    }

    /** 用于免分配 GPU 上传的支持顶点数组的只读视图。 */
    public float[] vertexDataUnsafe() {
        return vertices;
    }

    /** 用于免分配 GPU 上传的后备索引数组的只读视图。 */
    public int[] indexDataUnsafe() {
        return indices;
    }

    public VertexLayout layout() {
        return layout;
    }

    public PrimitiveTopology topology() {
        return topology;
    }

    public int vertexCount() {
        return vertices.length / layout.floatsPerVertex();
    }

    public int indexCount() {
        return indices.length;
    }

    public int triangleCount() {
        return switch (topology) {
            case TRIANGLES -> indices.length / 3;
            case TRIANGLE_STRIP -> Math.max(0, indices.length - 2);
            case LINES -> 0;
        };
    }

    /** 返回交错的顶点浮点数的防御性副本。 */
    public float[] vertexData() {
        return vertices.clone();
    }

    /** 返回索引数据的防御副本。 */
    public int[] indexData() {
        return indices.clone();
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        return other instanceof MeshData mesh
                && layout.equals(mesh.layout)
                && topology == mesh.topology
                && Arrays.equals(vertices, mesh.vertices)
                && Arrays.equals(indices, mesh.indices);
    }

    @Override
    public int hashCode() {
        int result = Objects.hash(layout, topology);
        result = 31 * result + Arrays.hashCode(vertices);
        result = 31 * result + Arrays.hashCode(indices);
        return result;
    }
}
