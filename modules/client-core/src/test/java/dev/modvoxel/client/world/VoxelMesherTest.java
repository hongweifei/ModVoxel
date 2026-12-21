package dev.modvoxel.client.world;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.BlockSettings;
import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.registry.GameRegistry;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.client.world.BlockVisuals;
import dev.modvoxel.client.world.ProceduralAtlas;
import dev.modvoxel.client.world.VoxelMesher;
import dev.modvoxel.render.mesh.ChunkMesh;
import dev.modvoxel.render.mesh.MeshData;
import dev.modvoxel.render.mesh.VertexAttribute;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VoxelMesherTest {

    private static final int FLOATS = VoxelMesher.LAYOUT.floatsPerVertex();

    private BlockState air;
    private BlockState stone;
    private BlockState glass;
    private BlockVisuals visuals;

    @BeforeEach
    void setUp() {
        GameRegistry registry = new GameRegistry();
        Block airBlock = new Block(BlockSettings.builder()
                .solid(false).fullCube(false).opaque(false).replaceable(true).breakable(false).build());
        Block stoneBlock = new Block(BlockSettings.builder().build());
        Block glassBlock = new Block(BlockSettings.builder().opaque(false).build());
        ResourceLocation airId = ResourceLocation.of("test", "air");
        registry.register(Registries.BLOCK, ResourceLocation.of("test", "stone"), stoneBlock);
        registry.register(Registries.BLOCK, ResourceLocation.of("test", "glass"), glassBlock);
        registry.register(Registries.BLOCK, airId, airBlock);
        air = airBlock.defaultState();
        stone = stoneBlock.defaultState();
        glass = glassBlock.defaultState();
        ProceduralAtlas atlas = ProceduralAtlas.generate(registry.registry(Registries.BLOCK));
        visuals = new BlockVisuals(registry.registry(Registries.BLOCK), atlas, airId);
    }

    private BlockState[][][] emptyGrid(int sizeX, int sizeY, int sizeZ) {
        BlockState[][][] grid = new BlockState[sizeX][sizeY][sizeZ];
        for (int x = 0; x < sizeX; x++) {
            for (int y = 0; y < sizeY; y++) {
                for (int z = 0; z < sizeZ; z++) {
                    grid[x][y][z] = air;
                }
            }
        }
        return grid;
    }

    private static VoxelMesher.BlockSource source(int originX, int originY, int originZ, BlockState[][][] grid, BlockState air) {
        return (x, y, z) -> {
            int lx = x - originX;
            int ly = y - originY;
            int lz = z - originZ;
            if (lx < 0 || ly < 0 || lz < 0
                    || lx >= grid.length || ly >= grid[0].length || lz >= grid[0][0].length) {
                return null;
            }
            return grid[lx][ly][lz];
        };
    }

    private ChunkMesh mesh(BlockState[][][] grid) {
        return VoxelMesher.meshColumn(0, 0, 0, 16, source(0, 0, 0, grid, air), visuals::shape);
    }

    @Test
    void singleAndAdjacentBlocksEmitCulledFacesWithLayoutAndLight() {
        singleBlockEmitsSixCulledFacesWithPositionsNormalsUvsAndLight();
        adjacentBlocksCullSharedFace();
        solidCubeSurfaceCountMatchesExposedFaces();
    }

    @Test
    void translucentGlassAndWorldCoordinatesRespectCulling() {
        translucentGlassCullsOnlySameBlockInteriorAndDoesNotOccludeStone();
        chunkColumnMeshUsesWorldCoordinates();
    }

    private void singleBlockEmitsSixCulledFacesWithPositionsNormalsUvsAndLight() {
        BlockState[][][] grid = emptyGrid(3, 3, 3);
        grid[1][1][1] = stone;
        ChunkMesh mesh = mesh(grid);
        MeshData opaque = mesh.opaque();
        assertEquals(VoxelMesher.LAYOUT, opaque.layout());
        assertEquals(List.of(
                        new VertexAttribute("position", 3, 0),
                        new VertexAttribute("normal", 3, 3),
                        new VertexAttribute("uv", 2, 6),
                        new VertexAttribute("light", 4, 8)),
                opaque.layout().attributes());
        assertEquals(24, opaque.vertexCount());
        assertEquals(36, opaque.indexCount());
        assertEquals(12, opaque.triangleCount());
        assertEquals(0, mesh.translucent().indexCount());

        float[] vertices = opaque.vertexData();
        int[] indices = opaque.indexData();
        Map<String, Integer> normals = new HashMap<>();
        for (int index = 0; index < opaque.vertexCount(); index++) {
            int base = index * FLOATS;
            float x = vertices[base];
            float y = vertices[base + 1];
            float z = vertices[base + 2];
            assertTrue(x >= 1.0f && x <= 2.0f, "x out of block bounds: " + x);
            assertTrue(y >= 1.0f && y <= 2.0f, "y out of block bounds: " + y);
            assertTrue(z >= 1.0f && z <= 2.0f, "z out of block bounds: " + z);
            float nx = vertices[base + 3];
            float ny = vertices[base + 4];
            float nz = vertices[base + 5];
            assertEquals(1.0f, nx * nx + ny * ny + nz * nz, 1.0e-5f);
            String key = Math.round(nx) + "," + Math.round(ny) + "," + Math.round(nz);
            normals.merge(key, 1, Integer::sum);
            float u = vertices[base + 6];
            float v = vertices[base + 7];
            assertTrue(u >= 0.0f && u <= 1.0f);
            assertTrue(v >= 0.0f && v <= 1.0f);
            float shade = vertices[base + 8];
            float sky = vertices[base + 9];
            float emission = vertices[base + 10];
            float alpha = vertices[base + 11];
            assertTrue(shade > 0.0f && shade <= 1.0f);
            assertTrue(sky > 0.0f && sky <= 1.0f);
            assertEquals(0.0f, emission);
            assertEquals(1.0f, alpha);
        }
        assertEquals(6, normals.size());
        for (int count : normals.values()) {
            assertEquals(4, count, "each face has four vertices sharing a normal");
        }
        assertEquals(36, indices.length);
        for (int triangle = 0; triangle < opaque.triangleCount(); triangle++) {
            int i0 = indices[triangle * 3];
            int i1 = indices[triangle * 3 + 1];
            int i2 = indices[triangle * 3 + 2];
            assertTrue(i0 >= 0 && i0 < opaque.vertexCount());
            assertTrue(i1 >= 0 && i1 < opaque.vertexCount());
            assertTrue(i2 >= 0 && i2 < opaque.vertexCount());
        }
    }

    private void adjacentBlocksCullSharedFace() {
        BlockState[][][] grid = emptyGrid(4, 3, 3);
        grid[1][1][1] = stone;
        grid[2][1][1] = stone;
        ChunkMesh mesh = mesh(grid);
        MeshData opaque = mesh.opaque();
        assertEquals(40, opaque.vertexCount());
        assertEquals(60, opaque.indexCount());
        float[] vertices = opaque.vertexData();
        int eastCount = 0;
        int westCount = 0;
        for (int index = 0; index < opaque.vertexCount(); index++) {
            int base = index * FLOATS;
            float nx = vertices[base + 3];
            float x = vertices[base];
            if (nx > 0.5f) {
                assertEquals(3.0f, x, 1.0e-5f, "east face of pair must be on x=3");
                eastCount++;
            } else if (nx < -0.5f) {
                assertEquals(1.0f, x, 1.0e-5f, "west face of pair must be on x=1");
                westCount++;
            }
        }
        assertEquals(4, eastCount);
        assertEquals(4, westCount);
    }

    private void solidCubeSurfaceCountMatchesExposedFaces() {
        BlockState[][][] grid = emptyGrid(4, 4, 4);
        for (int x = 1; x <= 2; x++) {
            for (int y = 1; y <= 2; y++) {
                for (int z = 1; z <= 2; z++) {
                    grid[x][y][z] = stone;
                }
            }
        }
        ChunkMesh mesh = mesh(grid);
        assertEquals(24 * 4, mesh.opaque().vertexCount());
        assertEquals(24 * 6, mesh.opaque().indexCount());
        assertEquals(0, mesh.translucent().indexCount());
    }

    private void translucentGlassCullsOnlySameBlockInteriorAndDoesNotOccludeStone() {
        BlockState[][][] grid = emptyGrid(5, 3, 3);
        grid[1][1][1] = glass;
        grid[2][1][1] = glass;
        grid[3][1][1] = stone;
        ChunkMesh mesh = mesh(grid);
        // 玻璃-玻璃内部和埋在石头上的玻璃面被剔除：5 + 4 = 9 个面。
        assertEquals(9 * 4, mesh.translucent().vertexCount());
        assertEquals(9 * 6, mesh.translucent().indexCount());
        // 石头在玻璃面前失去了西面？玻璃不会遮挡，因此所有六个石面都会渲染。
        assertEquals(6 * 4, mesh.opaque().vertexCount());
        assertFalse(mesh.translucent().indexCount() == 0);
    }

    private void chunkColumnMeshUsesWorldCoordinates() {
        int chunkX = 2;
        int chunkZ = -1;
        int originX = chunkX * 16;
        int originZ = chunkZ * 16;
        int minY = -64;
        VoxelMesher.BlockSource source = (x, y, z) -> {
            if (x == originX && y == minY && z == originZ) {
                return stone;
            }
            if (y < minY || y >= minY + 16) {
                return null;
            }
            return air;
        };
        ChunkMesh mesh = VoxelMesher.meshColumn(chunkX, chunkZ, minY, 16, source, visuals::shape);
        float[] vertices = mesh.opaque().vertexData();
        assertEquals(24, mesh.opaque().vertexCount());
        for (int index = 0; index < mesh.opaque().vertexCount(); index++) {
            int base = index * FLOATS;
            assertTrue(vertices[base] >= originX && vertices[base] <= originX + 1.0f);
            assertTrue(vertices[base + 1] >= minY && vertices[base + 1] <= minY + 1.0f);
            assertTrue(vertices[base + 2] >= originZ && vertices[base + 2] <= originZ + 1.0f);
        }
    }
}
