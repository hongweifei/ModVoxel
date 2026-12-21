package dev.modvoxel.client.world;

import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.math.Direction;
import dev.modvoxel.client.world.BlockVisuals.BlockBox;
import dev.modvoxel.client.world.BlockVisuals.FaceSprites;
import dev.modvoxel.client.world.BlockVisuals.ShapeBox;
import dev.modvoxel.client.world.BlockVisuals.VisualShape;
import dev.modvoxel.render.mesh.ChunkMesh;
import dev.modvoxel.render.mesh.VertexLayout;
import dev.modvoxel.render.texture.AtlasSprite;

import java.util.List;
import java.util.Objects;

/**
 * 支持通用单盒和多盒方块形状的面剔除体素网格划分器。可见面以世界空间位置、面法线、图集 UV 和每顶点光数据发射。不透明和半透明的几何体是分开收集的。
 */
public final class VoxelMesher {

    public static final VertexLayout LAYOUT = VertexLayout.POSITION_NORMAL_UV_LIGHT;
    private static final int FLOATS_PER_VERTEX = LAYOUT.floatsPerVertex();
    private static final float EPSILON = BlockFaceGeometry.EPSILON;
    private static final float[] FACE_SHADE = BlockFaceGeometry.FACE_SHADE;
    private static final Direction[] DIRECTIONS = BlockFaceGeometry.DIRECTIONS;
    private static final int[][] CORNER_XYZ = BlockFaceGeometry.CORNER_XYZ;
    private static final float[][] CORNER_UV = BlockFaceGeometry.CORNER_UV;

    /** 方块查找；对于世界之外的单元格返回 {@code null}。 */
    @FunctionalInterface
    public interface BlockSource {
        BlockState blockAt(int x, int y, int z);
    }

    /** 网格生成器使用的形状查找（多框形状和面精灵）。 */
    @FunctionalInterface
    public interface ShapeLookup {
        VisualShape shape(BlockState state);
    }

    private VoxelMesher() {
    }

    /** 网格一个完整的区块列位于从 {@code (chunkX*16, minY, chunkZ*16)} 开始的世界坐标处。 */
    @SuppressWarnings("overloads")
    public static ChunkMesh meshColumn(
            int chunkX,
            int chunkZ,
            int minY,
            int height,
            BlockSource source,
            ShapeLookup shapes) {
        Objects.requireNonNull(source, "source");
        Objects.requireNonNull(shapes, "shapes");
        int originX = chunkX * 16;
        int originZ = chunkZ * 16;
        float[] skyTop = new float[16 * 16];
        for (int localZ = 0; localZ < 16; localZ++) {
            int worldZ = originZ + localZ;
            for (int localX = 0; localX < 16; localX++) {
                int worldX = originX + localX;
                float top = Float.NEGATIVE_INFINITY;
                for (int localY = height - 1; localY >= 0; localY--) {
                    BlockState state = source.blockAt(worldX, minY + localY, worldZ);
                    if (state == null) {
                        continue;
                    }
                    VisualShape shape = shapes.shape(state);
                    if (shape != null && !shape.empty() && shape.occludesNeighbors()) {
                        top = minY + localY;
                        break;
                    }
                }
                skyTop[localZ * 16 + localX] = top;
            }
        }
        TerrainVertexSink opaque = new TerrainVertexSink();
        TerrainVertexSink translucent = new TerrainVertexSink();
        for (int localY = 0; localY < height; localY++) {
            int worldY = minY + localY;
            for (int localZ = 0; localZ < 16; localZ++) {
                int worldZ = originZ + localZ;
                for (int localX = 0; localX < 16; localX++) {
                    int worldX = originX + localX;
                    BlockState state = source.blockAt(worldX, worldY, worldZ);
                    if (state == null) {
                        continue;
                    }
                    VisualShape shape = shapes.shape(state);
                    if (shape == null || shape.empty() || shape.boxes().isEmpty()) {
                        continue;
                    }
                    float sky = worldY >= skyTop[localZ * 16 + localX] ? 1.0f : 0.68f;
                    if (state.block().settings().liquid()) {
                        emitLiquid(translucent, source, shapes, state, shape, worldX, worldY, worldZ, sky);
                        continue;
                    }
                    TerrainVertexSink sink = shape.translucent() ? translucent : opaque;
                    List<ShapeBox> boxes = shape.boxes();
                    for (int boxIndex = 0; boxIndex < boxes.size(); boxIndex++) {
                        ShapeBox shapeBox = boxes.get(boxIndex);
                        BlockBox box = shapeBox.box();
                        for (Direction direction : DIRECTIONS) {
                            if (BlockFaceGeometry.coveredBySibling(boxes, boxIndex, direction)) {
                                continue;
                            }
                            if (BlockFaceGeometry.isExteriorFace(box, direction)
                                    && neighborCulls(source, shapes, state, shape,
                                    worldX, worldY, worldZ, direction)) {
                                continue;
                            }
                            emitFace(sink, worldX, worldY, worldZ, direction, box,
                                    shapeBox.sprites().forDirection(direction), shape, sky);
                        }
                    }
                }
            }
        }
        return new ChunkMesh(opaque.toMeshData(), translucent.toMeshData());
    }

    private static boolean neighborCulls(
            BlockSource source,
            ShapeLookup shapes,
            BlockState state,
            VisualShape shape,
            int x,
            int y,
            int z,
            Direction direction) {
        BlockState neighbor = source.blockAt(x + direction.stepX(), y + direction.stepY(), z + direction.stepZ());
        if (neighbor == null) {
            return false;
        }
        VisualShape neighborShape = shapes.shape(neighbor);
        if (neighborShape == null || neighborShape.empty()) {
            return false;
        }
        if (neighborShape.occludesNeighbors()) {
            return true;
        }
        return shape.translucent() && shape.fullCube()
                && neighborShape.translucent() && neighborShape.fullCube()
                && neighbor.block() == state.block();
    }

    /**
     * 液体路径匹配 {@link ChunkMesher} 的剔除规则：连续的列将较低的单元延伸至完整高度，共享的相同液体面和支撑的底部被剔除，并且不等高的邻居发出精确的一步面。
     */
    private static void emitLiquid(
            TerrainVertexSink sink,
            BlockSource source,
            ShapeLookup shapes,
            BlockState state,
            VisualShape shape,
            int x,
            int y,
            int z,
            float sky) {
        List<ShapeBox> boxes = shape.boxes();
        if (boxes.isEmpty()) {
            return;
        }
        BlockBox box = boxes.get(0).box();
        FaceSprites faces = boxes.get(0).sprites();
        float x0 = x + box.minX();
        float x1 = x + box.maxX();
        float z0 = z + box.minZ();
        float z1 = z + box.maxZ();
        BlockState above = source.blockAt(x, y + 1, z);
        BlockState below = source.blockAt(x, y - 1, z);
        boolean sameAbove = LiquidState.sameLiquid(state, above);
        boolean sameBelow = LiquidState.sameLiquid(state, below);
        float liquidHeight = liquidHeight(shape, state);
        float cellHeight = sameAbove ? 1.0f : liquidHeight;
        float surfaceY = y + liquidHeight;
        if (!sameAbove && !occludes(shapes, above)) {
            emitLiquidFace(sink, Direction.UP, x0, surfaceY, z0, x1, surfaceY, z1,
                    faces.forDirection(Direction.UP), shape, sky);
        }
        if (!sameBelow && !occludes(shapes, below)) {
            emitLiquidFace(sink, Direction.DOWN, x0, y, z0, x1, y, z1,
                    faces.forDirection(Direction.DOWN), shape, sky);
        }
        for (Direction direction : DIRECTIONS) {
            if (direction.stepY() != 0) {
                continue;
            }
            int dx = direction.stepX();
            int dz = direction.stepZ();
            BlockState neighbor = source.blockAt(x + dx, y, z + dz);
            float sideBottom = y;
            float sideTop = y + cellHeight;
            if (LiquidState.sameLiquid(state, neighbor)) {
                BlockState neighborAbove = source.blockAt(x + dx, y + 1, z + dz);
                float neighborHeight = LiquidState.sameLiquid(neighbor, neighborAbove)
                        ? 1.0f : liquidHeight(shapes.shape(neighbor), neighbor);
                if (neighborHeight >= cellHeight - EPSILON) {
                    continue;
                }
                sideBottom = y + neighborHeight;
                if (sideTop - sideBottom <= EPSILON) {
                    continue;
                }
            } else if (occludes(shapes, neighbor)) {
                continue;
            }
            AtlasSprite sprite = faces.forDirection(direction);
            switch (direction) {
                case NORTH -> emitLiquidFace(sink, direction, x0, sideBottom, z0, x1, sideTop, z0,
                        sprite, shape, sky);
                case SOUTH -> emitLiquidFace(sink, direction, x0, sideBottom, z1, x1, sideTop, z1,
                        sprite, shape, sky);
                case WEST -> emitLiquidFace(sink, direction, x0, sideBottom, z0, x0, sideTop, z1,
                        sprite, shape, sky);
                case EAST -> emitLiquidFace(sink, direction, x1, sideBottom, z0, x1, sideTop, z1,
                        sprite, shape, sky);
                default -> {
                }
            }
        }
    }

    private static float liquidHeight(VisualShape shape, BlockState state) {
        if (shape != null && !shape.boxes().isEmpty()) {
            float height = shape.boxes().get(0).box().maxY();
            if (height > 0.0f && height <= 1.0f) {
                return height;
            }
        }
        return LiquidState.surfaceHeight(state);
    }

    private static boolean occludes(ShapeLookup shapes, BlockState state) {
        if (state == null) {
            return false;
        }
        VisualShape shape = shapes.shape(state);
        return shape != null && !shape.empty() && shape.occludesNeighbors();
    }

    private static void emitLiquidFace(
            TerrainVertexSink sink,
            Direction direction,
            float minX,
            float minY,
            float minZ,
            float maxX,
            float maxY,
            float maxZ,
            AtlasSprite sprite,
            VisualShape shape,
            float sky) {
        if (sprite == null) {
            return;
        }
        int face = direction.ordinal();
        int[] corners = CORNER_XYZ[face];
        float[] uvCorners = CORNER_UV[face];
        float width = maxX - minX;
        float height = maxY - minY;
        float depth = maxZ - minZ;
        if (width <= EPSILON && height <= EPSILON) {
            return;
        }
        if ((face <= 1 && (width <= EPSILON || depth <= EPSILON))
                || (face == 2 || face == 3) && (width <= EPSILON || height <= EPSILON)
                || (face >= 4) && (depth <= EPSILON || height <= EPSILON)) {
            return;
        }
        float u0 = sprite.u0();
        float v0 = sprite.v0();
        float u1 = sprite.u1();
        float v1 = sprite.v1();
        float shade = FACE_SHADE[face];
        int firstVertex = sink.vertexCount();
        for (int corner = 0; corner < 4; corner++) {
            float cx = corners[corner * 3];
            float cy = corners[corner * 3 + 1];
            float cz = corners[corner * 3 + 2];
            float px = minX + cx * width;
            float py = minY + cy * height;
            float pz = minZ + cz * depth;
            float u = uvCorners[corner * 2] == 0.0f ? u0 : u1;
            float v = uvCorners[corner * 2 + 1] == 0.0f ? v0 : v1;
            sink.addVertex(
                    px, py, pz,
                    direction.stepX(), direction.stepY(), direction.stepZ(),
                    u, v, shade, sky, shape.emission(), shape.alpha());
        }
        sink.addQuadIndices(firstVertex);
    }

    private static void emitFace(
            TerrainVertexSink sink,
            int x,
            int y,
            int z,
            Direction direction,
            BlockBox box,
            AtlasSprite sprite,
            VisualShape shape,
            float sky) {
        if (sprite == null) {
            return;
        }
        int face = direction.ordinal();
        int[] corners = CORNER_XYZ[face];
        float[] uvCorners = CORNER_UV[face];
        float width = box.maxX() - box.minX();
        float height = box.maxY() - box.minY();
        float depth = box.maxZ() - box.minZ();
        float baseX = x + box.minX();
        float baseY = y + box.minY();
        float baseZ = z + box.minZ();
        float u0 = sprite.u0();
        float v0 = sprite.v0();
        float u1 = sprite.u1();
        float v1 = sprite.v1();
        float shade = FACE_SHADE[face];
        int firstVertex = sink.vertexCount();
        for (int corner = 0; corner < 4; corner++) {
            float cx = corners[corner * 3];
            float cy = corners[corner * 3 + 1];
            float cz = corners[corner * 3 + 2];
            float px = baseX + cx * width;
            float py = baseY + cy * height;
            float pz = baseZ + cz * depth;
            float u = uvCorners[corner * 2] == 0.0f ? u0 : u1;
            float v = uvCorners[corner * 2 + 1] == 0.0f ? v0 : v1;
            sink.addVertex(
                    px, py, pz,
                    direction.stepX(), direction.stepY(), direction.stepZ(),
                    u, v,
                    shade, sky, shape.emission(), shape.alpha());
        }
        sink.addQuadIndices(firstVertex);
    }
}
