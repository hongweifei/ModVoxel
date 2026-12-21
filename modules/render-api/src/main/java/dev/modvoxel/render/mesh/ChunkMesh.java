package dev.modvoxel.render.mesh;

import java.util.Objects;

/**
 * 网格划分一区块的结果：不透明和半透明几何体。
 */
public record ChunkMesh(MeshData opaque, MeshData translucent) {

    public static final ChunkMesh EMPTY = new ChunkMesh(MeshData.EMPTY, MeshData.EMPTY);

    public ChunkMesh {
        Objects.requireNonNull(opaque, "opaque");
        Objects.requireNonNull(translucent, "translucent");
    }
}
