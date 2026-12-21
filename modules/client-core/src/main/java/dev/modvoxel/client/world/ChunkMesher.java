package dev.modvoxel.client.world;

import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.math.Direction;
import dev.modvoxel.client.world.BlockVisuals.BlockBox;
import dev.modvoxel.client.world.BlockVisuals.ShapeBox;
import dev.modvoxel.client.world.BlockVisuals.VisualShape;
import dev.modvoxel.client.world.ChunkVisualTable.Entry;
import dev.modvoxel.render.mesh.ChunkMesh;
import dev.modvoxel.render.texture.AtlasSprite;

import java.util.List;
import java.util.Objects;
import java.util.function.BooleanSupplier;

/**
 * 工作人员友好的区块网格划分器使用预先计算的 {@link ChunkVisualTable} 条目、池化划痕缓冲区、液体表面网格划分以及共面不透明全立方体面的可选贪婪合并。对于非液态状态，非贪婪输出匹配
 * {@link VoxelMesher}；贪婪四边形在地形着色器（标记 {@code normal.z=2}）的正常/光照通道中编码其精灵矩形。
 */
public final class ChunkMesher {

    private static final float EPSILON = BlockFaceGeometry.EPSILON;
    private static final Direction[] DIRECTIONS = BlockFaceGeometry.DIRECTIONS;
    private static final int[][] CORNER_XYZ = BlockFaceGeometry.CORNER_XYZ;
    private static final float[][] CORNER_UV = BlockFaceGeometry.CORNER_UV;
    private static final float[] FACE_SHADE = BlockFaceGeometry.FACE_SHADE;

    /** 可选源，报告中心区块的非空垂直范围。 */
    public interface RangeSource {
        int minNonEmptyY(ChunkVisualTable table);

        int maxNonEmptyYExclusive(ChunkVisualTable table);
    }

    private ChunkMesher() {
    }

    /** 每个工人可重复使用的划痕缓冲区。 */
    public static final class Workspace {
        int[] entries = new int[18 * 128 * 18];
        int[] mask = new int[16 * 128];
        final float[] skyTop = new float[16 * 16];
        final TerrainVertexSink opaque = new TerrainVertexSink(1024);
        final TerrainVertexSink translucent = new TerrainVertexSink(1024);
        int height;
        int minLocalY;
        int maxLocalY;

        public Workspace() {
        }

        void ensureHeight(int height) {
            int entrySize = 18 * height * 18;
            if (entries.length < entrySize) {
                entries = new int[entrySize];
            }
            int maskSize = 16 * height;
            if (mask.length < maskSize) {
                mask = new int[maskSize];
            }
            this.height = height;
        }

        public int opaqueVertexCount() {
            return opaque.vertexCount();
        }

        public int translucentVertexCount() {
            return translucent.vertexCount();
        }

        public ChunkMesh mesh(
                int chunkX,
                int chunkZ,
                int minY,
                int height,
                VoxelMesher.BlockSource source,
                ChunkVisualTable table,
                boolean greedy,
                BooleanSupplier cancelled) {
            return meshInternal(this, chunkX, chunkZ, minY, height, source, table, greedy, cancelled);
        }
    }

    public static ChunkMesh meshColumn(
            int chunkX,
            int chunkZ,
            int minY,
            int height,
            VoxelMesher.BlockSource source,
            ChunkVisualTable table,
            boolean greedy) {
        return new Workspace().mesh(chunkX, chunkZ, minY, height, source, table, greedy, null);
    }

    public static ChunkMesh meshColumn(
            int chunkX,
            int chunkZ,
            int minY,
            int height,
            VoxelMesher.BlockSource source,
            ChunkVisualTable table,
            boolean greedy,
            BooleanSupplier cancelled) {
        return new Workspace().mesh(chunkX, chunkZ, minY, height, source, table, greedy, cancelled);
    }

    /**
     * 网格一根 16 x 高 x 16 柱。当 {@code cancelled} 变为 true 时，返回 {@code null}。
     */
    public static ChunkMesh mesh(
            Workspace workspace,
            int chunkX,
            int chunkZ,
            int minY,
            int height,
            VoxelMesher.BlockSource source,
            ChunkVisualTable table,
            boolean greedy,
            BooleanSupplier cancelled) {
        return workspace.mesh(chunkX, chunkZ, minY, height, source, table, greedy, cancelled);
    }

    static boolean isCancelled(BooleanSupplier cancelled) {
        return cancelled != null && cancelled.getAsBoolean();
    }

    static int index(int lx, int y, int lz, int height) {
        return (y * 18 + (lz + 1)) * 18 + (lx + 1);
    }

    private static ChunkMesh meshInternal(
            Workspace ws,
            int chunkX,
            int chunkZ,
            int minY,
            int height,
            VoxelMesher.BlockSource source,
            ChunkVisualTable table,
            boolean greedy,
            BooleanSupplier cancelled) {
        ws.ensureHeight(height);
        ws.opaque.reset();
        ws.translucent.reset();
        int originX = chunkX * 16;
        int originZ = chunkZ * 16;
        if (isCancelled(cancelled)) {
            return null;
        }
        int activeMinY = minY;
        int activeMaxY = minY + height;
        if (source instanceof RangeSource rangeSource) {
            activeMinY = Math.max(minY, rangeSource.minNonEmptyY(table));
            activeMaxY = Math.min(minY + height, rangeSource.maxNonEmptyYExclusive(table));
            if (activeMaxY <= activeMinY) {
                return new ChunkMesh(ws.opaque.toMeshData(), ws.translucent.toMeshData());
            }
        }
        ws.minLocalY = activeMinY - minY;
        ws.maxLocalY = activeMaxY - minY;
        int[] entries = ws.entries;
        for (int ly = ws.minLocalY; ly < ws.maxLocalY; ly++) {
            int worldY = minY + ly;
            for (int lz = -1; lz <= 16; lz++) {
                int worldZ = originZ + lz;
                for (int lx = -1; lx <= 16; lx++) {
                    int worldX = originX + lx;
                    entries[index(lx, ly, lz, height)] = table.idOf(source.blockAt(worldX, worldY, worldZ));
                }
            }
        }
        if (isCancelled(cancelled)) {
            return null;
        }
        float[] skyTop = ws.skyTop;
        for (int lz = 0; lz < 16; lz++) {
            for (int lx = 0; lx < 16; lx++) {
                float top = Float.NEGATIVE_INFINITY;
                for (int ly = ws.maxLocalY - 1; ly >= ws.minLocalY; ly--) {
                    Entry entry = table.entry(entries[index(lx, ly, lz, height)]);
                    if (entry.occludes) {
                        top = minY + ly;
                        break;
                    }
                }
                skyTop[lz * 16 + lx] = top;
            }
        }
        if (greedy) {
            ChunkGreedyMesher.passes(ws, chunkX, chunkZ, minY, height, table, cancelled);
            if (isCancelled(cancelled)) {
                return null;
            }
        }
        for (int ly = ws.minLocalY; ly < ws.maxLocalY; ly++) {
            int worldY = minY + ly;
            for (int lz = 0; lz < 16; lz++) {
                int worldZ = originZ + lz;
                for (int lx = 0; lx < 16; lx++) {
                    int id = entries[index(lx, ly, lz, height)];
                    if (id == 0) {
                        continue;
                    }
                    Entry entry = table.entry(id);
                    if (entry.empty) {
                        continue;
                    }
                    float sky = worldY >= skyTop[lz * 16 + lx] ? 1.0f : 0.68f;
                    if (entry.liquid) {
                        emitLiquid(ws, entry, lx, ly, lz, originX, worldY, originZ, height, table, sky);
                        continue;
                    }
                    if (greedy && entry.greedyEligible) {
                        continue;
                    }
                    emitBoxes(ws, entry, lx, ly, lz, originX, worldY, originZ, height, table, sky);
                }
            }
        }
        if (isCancelled(cancelled)) {
            return null;
        }
        return new ChunkMesh(ws.opaque.toMeshData(), ws.translucent.toMeshData());
    }

    private static void emitBoxes(
            Workspace ws,
            Entry entry,
            int lx,
            int ly,
            int lz,
            int originX,
            int worldY,
            int originZ,
            int height,
            ChunkVisualTable table,
            float sky) {
        VisualShape shape = entry.shape;
        List<ShapeBox> boxes = shape.boxes();
        BlockState state = entry.state;
        int worldX = originX + lx;
        int worldZ = originZ + lz;
        TerrainVertexSink sink = shape.translucent() ? ws.translucent : ws.opaque;
        for (int boxIndex = 0; boxIndex < boxes.size(); boxIndex++) {
            ShapeBox shapeBox = boxes.get(boxIndex);
            BlockBox box = shapeBox.box();
            for (Direction direction : DIRECTIONS) {
                if (BlockFaceGeometry.coveredBySibling(boxes, boxIndex, direction)) {
                    continue;
                }
                if (BlockFaceGeometry.isExteriorFace(box, direction) && neighborCulls(
                        ws, entry, state, lx, ly, lz, direction, height, table)) {
                    continue;
                }
                AtlasSprite sprite = shapeBox.sprites().forDirection(direction);
                emitStandardFace(
                        sink, direction, box, worldX, worldY, worldZ, sprite,
                        FACE_SHADE[direction.ordinal()], sky, shape.emission(), shape.alpha());
            }
        }
    }

    private static boolean neighborCulls(
            Workspace ws,
            Entry entry,
            BlockState state,
            int lx,
            int ly,
            int lz,
            Direction direction,
            int height,
            ChunkVisualTable table) {
        int nid = neighborId(ws, lx, ly, lz, direction.stepX(), direction.stepY(), direction.stepZ(), height);
        if (nid == 0) {
            return false;
        }
        Entry neighbor = table.entry(nid);
        if (neighbor.empty) {
            return false;
        }
        if (neighbor.occludes) {
            return true;
        }
        return entry.translucent && entry.fullCube
                && neighbor.translucent && neighbor.fullCube
                && neighbor.state != null && state != null && neighbor.state.block() == state.block();
    }

    static int neighborId(
            Workspace ws, int lx, int ly, int lz, int dx, int dy, int dz, int height) {
        int ny = ly + dy;
        if (ny < ws.minLocalY || ny >= ws.maxLocalY) {
            return 0;
        }
        int nx = lx + dx;
        int nz = lz + dz;
        if (nx < -1 || nx > 16 || nz < -1 || nz > 16) {
            return 0;
        }
        return ws.entries[index(nx, ny, nz, height)];
    }

    private static void emitStandardFace(
            TerrainVertexSink sink,
            Direction direction,
            BlockBox box,
            int x,
            int y,
            int z,
            AtlasSprite sprite,
            float shade,
            float sky,
            float emission,
            float alpha) {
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
                    u, v, shade, sky, emission, alpha);
        }
        sink.addQuadIndices(firstVertex);
    }

    private static void emitRectFace(
            TerrainVertexSink sink,
            Direction direction,
            float minX, float minY, float minZ,
            float maxX, float maxY, float maxZ,
            AtlasSprite sprite,
            float shade,
            float sky,
            float emission,
            float alpha) {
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
                || (face >= 2 && face <= 3 && (width <= EPSILON || height <= EPSILON))
                || (face >= 4 && (depth <= EPSILON || height <= EPSILON))) {
            return;
        }
        float u0 = sprite.u0();
        float v0 = sprite.v0();
        float u1 = sprite.u1();
        float v1 = sprite.v1();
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
                    u, v, shade, sky, emission, alpha);
        }
        sink.addQuadIndices(firstVertex);
    }

    private static void emitLiquid(
            Workspace ws,
            Entry entry,
            int lx,
            int ly,
            int lz,
            int originX,
            int worldY,
            int originZ,
            int height,
            ChunkVisualTable table,
            float sky) {
        float x0 = originX + lx;
        float z0 = originZ + lz;
        float x1 = x0 + 1.0f;
        float z1 = z0 + 1.0f;
        float y0 = worldY;
        Entry above = table.entry(neighborId(ws, lx, ly, lz, 0, 1, 0, height));
        Entry below = table.entry(neighborId(ws, lx, ly, lz, 0, -1, 0, height));
        boolean sameAbove = sameLiquid(entry, above);
        boolean sameBelow = sameLiquid(entry, below);
        // 上面有相同液体的细胞是连续的：它的壁跨越
        // 完整方块高度（1.0），因此堆叠 0.875 表面高度的电池不会留下垂直间隙。
        // 只有液柱的顶部单元保持暴露的表面高度。
        float cellHeight = sameAbove ? 1.0f : entry.liquidHeight;
        float surfaceY = worldY + entry.liquidHeight;
        TerrainVertexSink sink = ws.translucent;
        if (!sameAbove && !above.occludes) {
            emitRectFace(sink, Direction.UP, x0, surfaceY, z0, x1, surfaceY, z1,
                    entry.sprite(Direction.UP), FACE_SHADE[Direction.UP.ordinal()],
                    sky, entry.emission, entry.alpha);
        }
        // 当底部有相同液体或顶部不透明的方块时，剔除底部
        // 面与 y0 共面（否则半透明的底面会与不透明的顶部进行 Z 轴对抗）。
        if (!sameBelow && !below.occludes) {
            emitRectFace(sink, Direction.DOWN, x0, y0, z0, x1, y0, z1,
                    entry.sprite(Direction.DOWN), FACE_SHADE[Direction.DOWN.ordinal()],
                    sky, entry.emission, entry.alpha);
        }
        for (Direction direction : DIRECTIONS) {
            if (direction.stepY() != 0) {
                continue;
            }
            int dx = direction.stepX();
            int dz = direction.stepZ();
            Entry neighbor = table.entry(neighborId(ws, lx, ly, lz, dx, 0, dz, height));
            float sideBottom = y0;
            float sideTop = worldY + cellHeight;
            if (sameLiquid(entry, neighbor)) {
                Entry neighborAbove = table.entry(neighborId(ws, lx, ly, lz, dx, 1, dz, height));
                float neighborHeight = sameLiquid(neighbor, neighborAbove)
                        ? 1.0f : neighbor.liquidHeight;
                if (neighborHeight >= cellHeight - EPSILON) {
                    continue;
                }
                sideBottom = worldY + neighborHeight;
                if (sideTop - sideBottom <= EPSILON) {
                    continue;
                }
            } else if (neighbor.occludes) {
                continue;
            }
            AtlasSprite sprite = entry.sprite(direction);
            switch (direction) {
                case NORTH -> emitRectFace(sink, direction, x0, sideBottom, z0, x1, sideTop, z0,
                        sprite, FACE_SHADE[direction.ordinal()], sky, entry.emission, entry.alpha);
                case SOUTH -> emitRectFace(sink, direction, x0, sideBottom, z1, x1, sideTop, z1,
                        sprite, FACE_SHADE[direction.ordinal()], sky, entry.emission, entry.alpha);
                case WEST -> emitRectFace(sink, direction, x0, sideBottom, z0, x0, sideTop, z1,
                        sprite, FACE_SHADE[direction.ordinal()], sky, entry.emission, entry.alpha);
                case EAST -> emitRectFace(sink, direction, x1, sideBottom, z0, x1, sideTop, z1,
                        sprite, FACE_SHADE[direction.ordinal()], sky, entry.emission, entry.alpha);
                default -> {
                }
            }
        }
    }

    private static boolean sameLiquid(Entry first, Entry second) {
        return first.liquid && second.liquid
                && first.state != null && second.state != null
                && first.state.block() == second.state.block();
    }

    /**
     * 实例视图，以便工作代码可以调用 {@code workspace.mesh(...)}；公开用于调度程序/测试。
     */
    public static final class Mesher {
        private final Workspace workspace;
        private final ChunkVisualTable table;

        public Mesher(ChunkVisualTable table) {
            this.table = Objects.requireNonNull(table, "table");
            this.workspace = new Workspace();
        }

        public ChunkMesh meshColumn(
                int chunkX,
                int chunkZ,
                int minY,
                int height,
                VoxelMesher.BlockSource source,
                boolean greedy,
                BooleanSupplier cancelled) {
            return workspace.mesh(chunkX, chunkZ, minY, height, source, table, greedy, cancelled);
        }
    }
}
