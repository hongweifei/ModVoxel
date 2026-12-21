package dev.modvoxel.client.world;

import dev.modvoxel.api.math.Direction;
import dev.modvoxel.client.world.ChunkMesher.Workspace;
import dev.modvoxel.client.world.ChunkVisualTable.Entry;
import dev.modvoxel.render.texture.AtlasSprite;

import java.util.Arrays;
import java.util.function.BooleanSupplier;

/** {@link ChunkMesher} 的贪婪共面不透明全立方体合并通道。 */
final class ChunkGreedyMesher {

    private static final int GREEDY_SKY_BIT = 1 << 30;
    private static final int GREEDY_ID_MASK = GREEDY_SKY_BIT - 1;
    private static final Direction[] DIRECTIONS = BlockFaceGeometry.DIRECTIONS;
    private static final float[] FACE_SHADE = BlockFaceGeometry.FACE_SHADE;
    private static final int[][] CORNER_XYZ = BlockFaceGeometry.CORNER_XYZ;
    private static final float[][] CORNER_UV = BlockFaceGeometry.CORNER_UV;

    private ChunkGreedyMesher() {
    }

    static void passes(
            Workspace ws,
            int chunkX,
            int chunkZ,
            int minY,
            int height,
            ChunkVisualTable table,
            BooleanSupplier cancelled) {
        int originX = chunkX * 16;
        int originZ = chunkZ * 16;
        int[] entries = ws.entries;
        float[] skyTop = ws.skyTop;
        int[] mask = ws.mask;
        int activeHeight = ws.maxLocalY - ws.minLocalY;
        for (int dirIndex = 0; dirIndex <= 1; dirIndex++) {
            Direction direction = DIRECTIONS[dirIndex];
            int dy = direction.stepY();
            float shade = FACE_SHADE[dirIndex];
            for (int ly = ws.minLocalY; ly < ws.maxLocalY; ly++) {
                if (ChunkMesher.isCancelled(cancelled)) {
                    return;
                }
                Arrays.fill(mask, 0, 256, 0);
                for (int lz = 0; lz < 16; lz++) {
                    for (int lx = 0; lx < 16; lx++) {
                        Entry entry = table.entry(entries[ChunkMesher.index(lx, ly, lz, height)]);
                        if (!entry.greedyEligible) {
                            continue;
                        }
                        int nid = ChunkMesher.neighborId(ws, lx, ly, lz, 0, dy, 0, height);
                        if (table.entry(nid).occludes) {
                            continue;
                        }
                        float sky = minY + ly >= skyTop[lz * 16 + lx] ? 1.0f : 0.68f;
                        mask[lz * 16 + lx] = entry.id | (sky >= 1.0f ? GREEDY_SKY_BIT : 0);
                    }
                }
                rectangles(ws, mask, 16, 16, direction, shade,
                        originX, minY + ly + (direction == Direction.UP ? 1 : 0), originZ,
                        true, table);
            }
        }
        for (int dirIndex = 2; dirIndex <= 3; dirIndex++) {
            Direction direction = DIRECTIONS[dirIndex];
            int dz = direction.stepZ();
            float shade = FACE_SHADE[dirIndex];
            int planeOffset = direction == Direction.SOUTH ? 1 : 0;
            for (int lz = 0; lz < 16; lz++) {
                if (ChunkMesher.isCancelled(cancelled)) {
                    return;
                }
                Arrays.fill(mask, 0, 16 * activeHeight, 0);
                for (int ly = ws.minLocalY; ly < ws.maxLocalY; ly++) {
                    for (int lx = 0; lx < 16; lx++) {
                        Entry entry = table.entry(entries[ChunkMesher.index(lx, ly, lz, height)]);
                        if (!entry.greedyEligible) {
                            continue;
                        }
                        int nid = ChunkMesher.neighborId(ws, lx, ly, lz, 0, 0, dz, height);
                        if (table.entry(nid).occludes) {
                            continue;
                        }
                        float sky = minY + ly >= skyTop[lz * 16 + lx] ? 1.0f : 0.68f;
                        mask[(ly - ws.minLocalY) * 16 + lx] =
                                entry.id | (sky >= 1.0f ? GREEDY_SKY_BIT : 0);
                    }
                }
                rectangles(ws, mask, 16, activeHeight, direction, shade,
                        originX, minY + ws.minLocalY, originZ + lz + planeOffset,
                        false, table);
            }
        }
        for (int dirIndex = 4; dirIndex <= 5; dirIndex++) {
            Direction direction = DIRECTIONS[dirIndex];
            int dx = direction.stepX();
            float shade = FACE_SHADE[dirIndex];
            int planeOffset = direction == Direction.EAST ? 1 : 0;
            for (int lx = 0; lx < 16; lx++) {
                if (ChunkMesher.isCancelled(cancelled)) {
                    return;
                }
                Arrays.fill(mask, 0, 16 * activeHeight, 0);
                for (int ly = ws.minLocalY; ly < ws.maxLocalY; ly++) {
                    for (int lz = 0; lz < 16; lz++) {
                        Entry entry = table.entry(entries[ChunkMesher.index(lx, ly, lz, height)]);
                        if (!entry.greedyEligible) {
                            continue;
                        }
                        int nid = ChunkMesher.neighborId(ws, lx, ly, lz, dx, 0, 0, height);
                        if (table.entry(nid).occludes) {
                            continue;
                        }
                        float sky = minY + ly >= skyTop[lz * 16 + lx] ? 1.0f : 0.68f;
                        mask[(ly - ws.minLocalY) * 16 + lz] =
                                entry.id | (sky >= 1.0f ? GREEDY_SKY_BIT : 0);
                    }
                }
                rectangles(ws, mask, 16, activeHeight, direction, shade,
                        originX + lx + planeOffset, minY + ws.minLocalY, originZ,
                        false, table);
            }
        }
    }

    /**
     * 合并具有相等掩码值的矩形。{@code horizontal} 区分宽度轴为 Z（西/东）和 X（北/南）的掩模；水平 UP/DOWN 使用专用的 16x16 路径。
     */
    private static void rectangles(
            Workspace ws,
            int[] mask,
            int width,
            int height,
            Direction direction,
            float shade,
            float originA,
            float originY,
            float originB,
            boolean xOuter,
            ChunkVisualTable table) {
        boolean sideX = direction == Direction.NORTH || direction == Direction.SOUTH;
        boolean sideZ = direction == Direction.WEST || direction == Direction.EAST;
        boolean horizontal = direction == Direction.UP || direction == Direction.DOWN;
        TerrainVertexSink sink = ws.opaque;
        for (int row = 0; row < height; row++) {
            for (int col = 0; col < width; col++) {
                int value = mask[row * width + col];
                if (value == 0) {
                    continue;
                }
                int w = 1;
                while (col + w < width && mask[row * width + col + w] == value) {
                    w++;
                }
                int h = 1;
                outer:
                while (row + h < height) {
                    for (int k = 0; k < w; k++) {
                        if (mask[(row + h) * width + col + k] != value) {
                            break outer;
                        }
                    }
                    h++;
                }
                int id = value & GREEDY_ID_MASK;
                float sky = (value & GREEDY_SKY_BIT) != 0 ? 1.0f : 0.68f;
                Entry entry = table.entry(id);
                AtlasSprite sprite = entry.faces == null ? null : entry.faces.forDirection(direction);
                if (horizontal) {
                    float x0 = originA + col;
                    float x1 = x0 + w;
                    float z0 = originB + row;
                    float z1 = z0 + h;
                    emitQuad(sink, direction, x0, originY, z0, x1, originY, z1,
                            sprite, w, h, shade, sky);
                } else if (sideX) {
                    float x0 = originA + col;
                    float x1 = x0 + w;
                    float y0 = originY + row;
                    float y1 = y0 + h;
                    emitQuad(sink, direction, x0, y0, originB, x1, y1, originB,
                            sprite, w, h, shade, sky);
                } else if (sideZ) {
                    float z0 = originB + col;
                    float z1 = z0 + w;
                    float y0 = originY + row;
                    float y1 = y0 + h;
                    emitQuad(sink, direction, originA, y0, z0, originA, y1, z1,
                            sprite, w, h, shade, sky);
                }
                for (int dr = 0; dr < h; dr++) {
                    for (int dc = 0; dc < w; dc++) {
                        mask[(row + dr) * width + col + dc] = 0;
                    }
                }
            }
        }
    }

    private static void emitQuad(
            TerrainVertexSink sink,
            Direction direction,
            float minX, float minY, float minZ,
            float maxX, float maxY, float maxZ,
            AtlasSprite sprite,
            float uExtent,
            float vExtent,
            float shade,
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
        int firstVertex = sink.vertexCount();
        float tileU0 = sprite.u0();
        float tileV0 = sprite.v0();
        float tileU1 = sprite.u1();
        float tileV1 = sprite.v1();
        for (int corner = 0; corner < 4; corner++) {
            float cx = corners[corner * 3];
            float cy = corners[corner * 3 + 1];
            float cz = corners[corner * 3 + 2];
            float px = minX + cx * width;
            float py = minY + cy * height;
            float pz = minZ + cz * depth;
            float u = uvCorners[corner * 2] * uExtent;
            float v = uvCorners[corner * 2 + 1] * vExtent;
            sink.addVertex(
                    px, py, pz,
                    tileU0, tileV0, 2.0f,
                    u, v, shade, sky, tileU1, tileV1);
        }
        sink.addQuadIndices(firstVertex);
    }
}
