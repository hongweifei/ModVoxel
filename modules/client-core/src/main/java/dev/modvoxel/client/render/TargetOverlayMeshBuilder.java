package dev.modvoxel.client.render;

import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.api.math.Direction;
import dev.modvoxel.client.world.BlockFaceGeometry;
import dev.modvoxel.client.world.BlockVisuals.BlockBox;
import dev.modvoxel.client.world.BlockVisuals.ShapeBox;
import dev.modvoxel.client.world.ProceduralAtlas;
import dev.modvoxel.client.world.TerrainVertexSink;
import dev.modvoxel.client.world.VoxelMesher;
import dev.modvoxel.render.mesh.MeshData;
import dev.modvoxel.render.mesh.PrimitiveTopology;
import dev.modvoxel.render.texture.AtlasSprite;

import java.util.List;
import java.util.Objects;

/** 为目标方块形状构建纹理映射的断裂裂纹覆盖面。 */
public final class TargetOverlayMeshBuilder {

    private static final float EXPANSION = 0.004f;
    private static final Direction[] DIRECTIONS = BlockFaceGeometry.DIRECTIONS;
    private static final int[][] CORNER_XYZ = BlockFaceGeometry.CORNER_XYZ;
    private static final float[][] CORNER_UV = BlockFaceGeometry.CORNER_UV;

    private TargetOverlayMeshBuilder() {
    }

    /** 破解阶段 {@code 0..3}，用于 {@code [0,1]} 中的进度分数。 */
    public static int crackStage(float progress) {
        if (!Float.isFinite(progress) || progress <= 0.0f) {
            return 0;
        }
        if (progress < 0.34f) {
            return 1;
        }
        if (progress < 0.67f) {
            return 2;
        }
        return 3;
    }

    /**
     * 使用共享的图集裂缝阶段精灵和地形顶点布局为目标方块构建裂缝叠加几何体。当进度为零或形状为空时，返回空的网格。
     */
    public static MeshData buildCrack(ProceduralAtlas atlas, SceneOverlay.TargetOverlay target) {
        Objects.requireNonNull(atlas, "atlas");
        Objects.requireNonNull(target, "target");
        int stage = crackStage(target.breakProgress());
        if (stage <= 0 || target.shape().empty() || target.shape().boxes().isEmpty()) {
            return empty();
        }
        AtlasSprite sprite = atlas.spriteForCrack(stage);
        BlockPos position = target.position();
        List<ShapeBox> boxes = target.shape().boxes();
        TerrainVertexSink sink = new TerrainVertexSink(boxes.size() * 6 * 4);
        for (ShapeBox shapeBox : boxes) {
            BlockBox box = shapeBox.box();
            float width = box.maxX() - box.minX();
            float height = box.maxY() - box.minY();
            float depth = box.maxZ() - box.minZ();
            float baseX = position.x() + box.minX();
            float baseY = position.y() + box.minY();
            float baseZ = position.z() + box.minZ();
            for (Direction direction : DIRECTIONS) {
                int face = direction.ordinal();
                int[] corners = CORNER_XYZ[face];
                float[] uvCorners = CORNER_UV[face];
                int first = sink.vertexCount();
                for (int corner = 0; corner < 4; corner++) {
                    float px = baseX + corners[corner * 3] * width + direction.stepX() * EXPANSION;
                    float py = baseY + corners[corner * 3 + 1] * height + direction.stepY() * EXPANSION;
                    float pz = baseZ + corners[corner * 3 + 2] * depth + direction.stepZ() * EXPANSION;
                    float u = uvCorners[corner * 2] == 0.0f ? sprite.u0() : sprite.u1();
                    float v = uvCorners[corner * 2 + 1] == 0.0f ? sprite.v0() : sprite.v1();
                    sink.addVertex(px, py, pz,
                            direction.stepX(), direction.stepY(), direction.stepZ(),
                            u, v, 1.0f, 1.0f, 1.0f, 1.0f);
                }
                sink.addQuadIndices(first);
            }
        }
        return sink.toMeshData();
    }

    public static MeshData empty() {
        return new MeshData(VoxelMesher.LAYOUT, new float[0], new int[0], PrimitiveTopology.TRIANGLES);
    }

}
