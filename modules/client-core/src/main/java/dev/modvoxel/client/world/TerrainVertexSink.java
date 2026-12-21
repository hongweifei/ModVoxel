package dev.modvoxel.client.world;

import dev.modvoxel.render.mesh.MeshData;
import dev.modvoxel.render.mesh.PrimitiveTopology;
import dev.modvoxel.render.mesh.VertexLayout;

import java.util.Arrays;

/**
 * 可重复使用的可增长顶点/{@link VoxelMesher#LAYOUT} 中的索引水槽。由地形、实体、目标覆盖和贪婪的网格构建器共享，因此每个构建器不携带自己的副本。
 */
public final class TerrainVertexSink {

    private static final int FLOATS_PER_VERTEX = VoxelMesher.LAYOUT.floatsPerVertex();

    private float[] vertices;
    private int[] indices;
    private int vertexCount;
    private int indexCount;

    public TerrainVertexSink() {
        this(256);
    }

    public TerrainVertexSink(int initialVertices) {
        if (initialVertices < 4) {
            throw new IllegalArgumentException("initialVertices must be at least 4");
        }
        this.vertices = new float[FLOATS_PER_VERTEX * initialVertices];
        this.indices = new int[6 * Math.max(1, initialVertices / 4)];
    }

    public void reset() {
        vertexCount = 0;
        indexCount = 0;
    }

    public void addVertex(
            float px, float py, float pz,
            float nx, float ny, float nz,
            float u, float v,
            float shade, float sky, float emission, float alpha) {
        int needed = (vertexCount + 1) * FLOATS_PER_VERTEX;
        if (needed > vertices.length) {
            vertices = Arrays.copyOf(vertices, Math.max(needed, vertices.length * 2));
        }
        int offset = vertexCount * FLOATS_PER_VERTEX;
        vertices[offset] = px;
        vertices[offset + 1] = py;
        vertices[offset + 2] = pz;
        vertices[offset + 3] = nx;
        vertices[offset + 4] = ny;
        vertices[offset + 5] = nz;
        vertices[offset + 6] = u;
        vertices[offset + 7] = v;
        vertices[offset + 8] = shade;
        vertices[offset + 9] = sky;
        vertices[offset + 10] = emission;
        vertices[offset + 11] = alpha;
        vertexCount++;
    }

    public void addQuadIndices(int firstVertex) {
        if (indexCount + 6 > indices.length) {
            indices = Arrays.copyOf(indices, Math.max(indexCount + 6, indices.length * 2));
        }
        indices[indexCount++] = firstVertex;
        indices[indexCount++] = firstVertex + 1;
        indices[indexCount++] = firstVertex + 2;
        indices[indexCount++] = firstVertex;
        indices[indexCount++] = firstVertex + 2;
        indices[indexCount++] = firstVertex + 3;
    }

    public int vertexCount() {
        return vertexCount;
    }

    public int indexCount() {
        return indexCount;
    }

    public float[] vertexDataUnsafe() {
        return vertices;
    }

    public int[] indexDataUnsafe() {
        return indices;
    }

    public MeshData toMeshData() {
        if (indexCount == 0) {
            return new MeshData(VoxelMesher.LAYOUT, new float[0], new int[0], PrimitiveTopology.TRIANGLES);
        }
        return MeshData.owned(
                VoxelMesher.LAYOUT,
                Arrays.copyOf(vertices, vertexCount * FLOATS_PER_VERTEX),
                Arrays.copyOf(indices, indexCount),
                PrimitiveTopology.TRIANGLES);
    }

    public MeshData toMeshData(VertexLayout layout) {
        if (indexCount == 0) {
            return new MeshData(layout, new float[0], new int[0], PrimitiveTopology.TRIANGLES);
        }
        return MeshData.owned(
                layout,
                Arrays.copyOf(vertices, vertexCount * FLOATS_PER_VERTEX),
                Arrays.copyOf(indices, indexCount),
                PrimitiveTopology.TRIANGLES);
    }
}
