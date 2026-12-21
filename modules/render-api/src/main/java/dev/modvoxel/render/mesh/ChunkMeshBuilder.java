package dev.modvoxel.render.mesh;

/**
 * 后端-中性区块网格建设者。实现通过请求的查找读取模型并生成具有 {@link VertexLayout#POSITION_COLOR_UV} 的几何图形。网格划分不得接触 GPU 状态，并且当查找是线程安全时可以在工作线程上运行。
 */
@FunctionalInterface
public interface ChunkMeshBuilder {

    ChunkMesh build(ChunkMeshRequest request);
}
