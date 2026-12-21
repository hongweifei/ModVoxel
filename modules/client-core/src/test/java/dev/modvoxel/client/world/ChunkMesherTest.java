package dev.modvoxel.client.world;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.BlockProperty;
import dev.modvoxel.api.content.BlockSettings;
import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.registry.GameRegistry;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.client.scene.EnvironmentState;
import dev.modvoxel.client.scene.LiquidViewState;
import dev.modvoxel.client.scene.UnderwaterState;
import dev.modvoxel.render.mesh.ChunkMesh;
import dev.modvoxel.render.mesh.MeshData;
import dev.modvoxel.render.texture.AtlasSprite;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ChunkMesherTest {

    private static final int FLOATS = VoxelMesher.LAYOUT.floatsPerVertex();

    private GameRegistry registry;
    private Block air;
    private Block stone;
    private Block dirt;
    private Block glass;
    private Block water;
    private Block lava;
    private BlockProperty<Integer> levelProperty;
    private BlockProperty<Boolean> fallingProperty;
    private BlockVisuals visuals;
    private ProceduralAtlas atlas;
    private ChunkVisualTable table;
    private ResourceLocation waterId;
    private ResourceLocation lavaId;

    @BeforeEach
    void setUp() {
        registry = new GameRegistry();
        air = new Block(BlockSettings.builder()
                .solid(false).fullCube(false).opaque(false).replaceable(true).breakable(false).build());
        stone = new Block(BlockSettings.builder().build());
        dirt = new Block(BlockSettings.builder().build());
        glass = new Block(BlockSettings.builder().opaque(false).build());
        levelProperty = BlockProperty.integer("level", 1, 8, 8);
        fallingProperty = BlockProperty.bool("falling", false);
        water = new Block(BlockSettings.builder()
                .solid(false).fullCube(false).opaque(false).liquid(true).breakable(false)
                .property(levelProperty)
                .property(fallingProperty)
                .build());
        lava = new Block(BlockSettings.builder()
                .solid(false).fullCube(false).opaque(false).liquid(true).breakable(false)
                .lightEmission(15)
                .property(levelProperty)
                .property(fallingProperty)
                .build());
        register("air", air);
        register("stone", stone);
        register("dirt", dirt);
        register("glass", glass);
        waterId = ResourceLocation.of("test", "water");
        registry.register(Registries.BLOCK, waterId, water);
        lavaId = ResourceLocation.of("test", "lava");
        registry.register(Registries.BLOCK, lavaId, lava);
        atlas = ProceduralAtlas.generate(registry.registry(Registries.BLOCK));
        visuals = new BlockVisuals(registry.registry(Registries.BLOCK), atlas, ResourceLocation.of("test", "air"));
        table = new ChunkVisualTable(registry.registry(Registries.BLOCK), visuals, atlas);
    }

    private void register(String path, Block block) {
        registry.register(Registries.BLOCK, ResourceLocation.of("test", path), block);
    }

    private BlockState airState() {
        return air.defaultState();
    }

    private BlockState stoneState() {
        return stone.defaultState();
    }

    private BlockState waterState(int level, boolean falling) {
        return water.defaultState()
                .with(levelProperty, level)
                .with(fallingProperty, falling);
    }

    private BlockState lavaState(int level, boolean falling) {
        return lava.defaultState()
                .with(levelProperty, level)
                .with(fallingProperty, falling);
    }

    private static VoxelMesher.BlockSource source(int height, Map<Long, BlockState> blocks, BlockState air) {
        return (x, y, z) -> {
            if (y < 0 || y >= height || x < -1 || x > 16 || z < -1 || z > 16) {
                return null;
            }
            BlockState state = blocks.get(key(x, y, z));
            return state == null ? air : state;
        };
    }

    private static long key(int x, int y, int z) {
        return ((long) (x + 64) << 32) ^ ((long) (y + 64) << 16) ^ (z + 64);
    }

    private ChunkMesh oldMesh(int height, VoxelMesher.BlockSource source) {
        VoxelMesher.ShapeLookup lookup = visuals::shape;
        return VoxelMesher.meshColumn(0, 0, 0, height, source, lookup);
    }

    private ChunkMesh newMesh(int height, VoxelMesher.BlockSource source, boolean greedy) {
        return ChunkMesher.meshColumn(0, 0, 0, height, source, table, greedy);
    }

    @Test
    void greedyAndLegacyMeshersProduceEquivalentCulledGeometry() {
        nonGreedyMesherMatchesLegacyVoxelMesherOutput();
        greedyMergesFlatFullCubeFacesWithoutChangingSurfaceArea();
    }

    @Test
    void liquidSurfaceHeightsCullingAndStackingFollowRules() {
        liquidSurfaceHeightsFollowLevelAndFallingRules();
        liquidCullsInternalFacesAndKeepsExposedTopBottomSides();
        stackedLiquidColumnsHaveNoVerticalGapAndCenterCompatibleSideSegments();
    }

    @Test
    void liquidBasinsStepsBordersAndVolumesEmitExactFaces() {
        twoLayerBasinEmitsOnlyExposedTopSurface();
        unequalLiquidHeightsEmitExactlyOneStepFaceWithoutDuplicates();
        equalEffectiveHeightVariantsCullSharedLiquidSide();
        sharedLiquidFacesCullAcrossChunkBorders();
        largeWaterAndLavaVolumesEmitOnlyBoundaryFaces();
    }

    @Test
    void lavaAndLiquidInterfacesRespectEmissiveBoundaryAndUnderwaterRules() {
        lavaBasinCullsInternalFacesAndIsFullbrightOpaque();
        differentLiquidTypesDoNotCullTheirSharedInterface();
        lavaUsesSameLevelAndFallingCullingRules();
        underwaterStateSuppliesDenseFogAndHidesSky();
    }

    @Test
    void flowingAndFallingLiquidStatesEmitExactStepAndColumnFaces() {
        flowingCascadeLowersEveryLevelAndEmitsOneStepFacePerBoundary();
        fallingColumnsEmitFullHeightSidesTopAndAirExposedBottom();
        cornerFlowStepsMeetWithoutDuplicateCoplanarFaces();
    }

    @Test
    void liquidShorelineCullsOpaqueBoundsAndKeepsAirExposedSidesOutward() {
        Map<Long, BlockState> shoreline = new HashMap<>();
        shoreline.put(key(8, 1, 8), stoneState());
        shoreline.put(key(9, 1, 8), stoneState());
        shoreline.put(key(8, 2, 8), waterState(8, false));
        shoreline.put(key(9, 2, 8), dirt.defaultState());
        ChunkMesh shoreMesh = newMesh(8, source(8, shoreline, airState()), true);
        assertEquals(16, shoreMesh.translucent().vertexCount(),
                "top plus three open sides emit, while the dirt boundary and stone floor are culled");
        assertTrue(hasFace(shoreMesh.translucent(), 0f, 1f, 0f));
        assertFalse(hasFace(shoreMesh.translucent(), 0f, -1f, 0f));
        assertFalse(hasFace(shoreMesh.translucent(), 1f, 0f, 0f),
                "solid dirt at the shoreline must cull the coplanar water wall");
        assertTrue(quadsOnPlane(shoreMesh.translucent(), 1f, 0f, 0f, 0, 9.0f).isEmpty());
        assertTrue(hasFace(shoreMesh.translucent(), -1f, 0f, 0f));
        assertTrue(hasFace(shoreMesh.translucent(), 0f, 0f, -1f));
        assertTrue(hasFace(shoreMesh.translucent(), 0f, 0f, 1f));
        float[] shoreVertices = shoreMesh.translucent().vertexData();
        for (int vertex = 0; vertex < shoreMesh.translucent().vertexCount(); vertex++) {
            int offset = vertex * FLOATS;
            if (shoreVertices[offset + 4] == 1.0f) {
                assertEquals(2.0f + 8.0f / 9.0f, shoreVertices[offset + 1], 1.0e-5f,
                        "shoreline water top stays at the continuous surface height");
            }
        }

        Map<Long, BlockState> openAir = new HashMap<>(shoreline);
        openAir.put(key(9, 2, 8), airState());
        ChunkMesh airMesh = newMesh(8, source(8, openAir, airState()), true);
        assertEquals(20, airMesh.translucent().vertexCount(),
                "an air-exposed side must emit exactly one outward-facing quad");
        assertTrue(hasFace(airMesh.translucent(), 1f, 0f, 0f));
        assertEquals(1, quadsOnPlane(airMesh.translucent(), 1f, 0f, 0f, 0, 9.0f).size(),
                "air-exposed side wall must not be duplicated");
    }

    private void flowingCascadeLowersEveryLevelAndEmitsOneStepFacePerBoundary() {
        Map<Long, BlockState> cascade = new HashMap<>();
        for (int index = 0; index < 8; index++) {
            int x = 1 + index;
            int level = 8 - index;
            cascade.put(key(x, 1, 8), stoneState());
            cascade.put(key(x, 2, 8), waterState(level, false));
        }
        ChunkMesh mesh = newMesh(8, source(8, cascade, airState()), true);
        // 8 个顶面 + 东西外侧 2 + 南北外侧 16 + 7 个相邻台阶面 = 33 个四边形。
        assertEquals(33 * 4, mesh.translucent().vertexCount(),
                "a full 8-level cascade must emit one top, one step per boundary, and outer sides");
        assertTrue(quadsOnPlane(mesh.translucent(), 0f, -1f, 0f, 1, 2.0f).isEmpty(),
                "stone floor must cull every bottom face");
        float[] vertices = mesh.translucent().vertexData();
        for (int index = 0; index < 8; index++) {
            int level = 8 - index;
            int x0 = 1 + index;
            int x1 = x0 + 1;
            float expectedTop = 2.0f + level / 9.0f;
            boolean foundTop = false;
            for (int vertex = 0; vertex < mesh.translucent().vertexCount(); vertex++) {
                int offset = vertex * FLOATS;
                if (vertices[offset + 4] == 1.0f
                        && vertices[offset] >= x0 - 1.0e-4f && vertices[offset] <= x1 + 1.0e-4f
                        && Math.abs(vertices[offset + 2] - 8.5f) <= 0.51f
                        && Math.abs(vertices[offset + 1] - expectedTop) <= 1.0e-5f) {
                    foundTop = true;
                    break;
                }
            }
            assertTrue(foundTop, "level " + level + " must emit its top at " + expectedTop);
            if (index > 0) {
                int boundaryX = x0;
                java.util.List<float[]> steps = quadsOnPlane(
                        mesh.translucent(), 1f, 0f, 0f, 0, boundaryX);
                assertEquals(1, steps.size(), "only the higher cell emits step face at x=" + boundaryX);
                assertEquals(2.0f + level / 9.0f, steps.get(0)[0], 1.0e-5f);
                assertEquals(2.0f + (level + 1) / 9.0f, steps.get(0)[1], 1.0e-5f);
                assertTrue(quadsOnPlane(mesh.translucent(), -1f, 0f, 0f, 0, boundaryX).isEmpty(),
                        "lower cell must not duplicate the step face from the opposite side");
            }
        }
        java.util.List<float[]> west = quadsOnPlane(mesh.translucent(), -1f, 0f, 0f, 0, 1.0f);
        assertEquals(1, west.size());
        assertEquals(2.0f, west.get(0)[0], 1.0e-5f);
        assertEquals(2.0f + 8.0f / 9.0f, west.get(0)[1], 1.0e-5f);
        java.util.List<float[]> east = quadsOnPlane(mesh.translucent(), 1f, 0f, 0f, 0, 9.0f);
        assertEquals(1, east.size());
        assertEquals(2.0f, east.get(0)[0], 1.0e-5f);
        assertEquals(2.0f + 1.0f / 9.0f, east.get(0)[1], 1.0e-5f);
    }

    private void fallingColumnsEmitFullHeightSidesTopAndAirExposedBottom() {
        Map<Long, BlockState> fallingOverStone = new HashMap<>();
        for (int index = 0; index < 8; index++) {
            int x = 1 + index * 2;
            fallingOverStone.put(key(x, 1, 8), stoneState());
            fallingOverStone.put(key(x, 2, 8), waterState(index + 1, true));
        }
        ChunkMesh fallingMesh = newMesh(8, source(8, fallingOverStone, airState()), true);
        assertEquals(8 * 5 * 4, fallingMesh.translucent().vertexCount(),
                "each falling cell emits a full-height top and four sides while the floor culls its bottom");
        assertTrue(quadsOnPlane(fallingMesh.translucent(), 0f, -1f, 0f, 1, 2.0f).isEmpty());
        float[] fallingVertices = fallingMesh.translucent().vertexData();
        for (int index = 0; index < 8; index++) {
            int x = 1 + index * 2;
            boolean hasTop = false;
            for (int vertex = 0; vertex < fallingMesh.translucent().vertexCount(); vertex++) {
                int offset = vertex * FLOATS;
                if (fallingVertices[offset + 4] == 1.0f
                        && Math.abs(fallingVertices[offset] - (x + 0.5f)) <= 0.51f
                        && Math.abs(fallingVertices[offset + 1] - 3.0f) <= 1.0e-5f) {
                    hasTop = true;
                    break;
                }
            }
            assertTrue(hasTop, "falling water level " + (index + 1) + " must reach full cell height");
        }

        Map<Long, BlockState> airBelow = new HashMap<>();
        airBelow.put(key(8, 2, 8), waterState(8, true));
        ChunkMesh unsupported = newMesh(8, source(8, airBelow, airState()), true);
        assertEquals(6 * 4, unsupported.translucent().vertexCount(),
                "unsupported falling water emits top, bottom and four full-height sides");
        assertTrue(hasFace(unsupported.translucent(), 0f, 1f, 0f));
        assertTrue(hasFace(unsupported.translucent(), 0f, -1f, 0f));
        assertTrue(quadsOnPlane(unsupported.translucent(), -1f, 0f, 0f, 0, 8.0f).stream()
                .anyMatch(range -> Math.abs(range[0] - 2.0f) <= 1.0e-5f
                        && Math.abs(range[1] - 3.0f) <= 1.0e-5f));

        Map<Long, BlockState> sourceAboveFalling = new HashMap<>();
        sourceAboveFalling.put(key(8, 1, 8), stoneState());
        sourceAboveFalling.put(key(8, 2, 8), waterState(8, true));
        sourceAboveFalling.put(key(8, 3, 8), waterState(8, false));
        ChunkMesh columnMesh = newMesh(8, source(8, sourceAboveFalling, airState()), true);
        assertEquals(9 * 4, columnMesh.translucent().vertexCount(),
                "stacked falling and source cells share one continuous column without internal caps");
        float maxY = Float.NEGATIVE_INFINITY;
        float[] columnVertices = columnMesh.translucent().vertexData();
        for (int vertex = 0; vertex < columnMesh.translucent().vertexCount(); vertex++) {
            maxY = Math.max(maxY, columnVertices[vertex * FLOATS + 1]);
        }
        assertEquals(3.0f + 8.0f / 9.0f, maxY, 1.0e-5f);
        java.util.List<float[]> west = quadsOnPlane(columnMesh.translucent(), -1f, 0f, 0f, 0, 8.0f);
        assertEquals(2, west.size());
        float[][] ranges = west.stream()
                .map(quad -> new float[] {quad[0], quad[1]})
                .sorted((a, b) -> Float.compare(a[0], b[0]))
                .toArray(float[][]::new);
        assertEquals(2.0f, ranges[0][0], 1.0e-5f);
        assertEquals(3.0f, ranges[0][1], 1.0e-5f);
        assertEquals(3.0f, ranges[1][0], 1.0e-5f);
        assertEquals(3.0f + 8.0f / 9.0f, ranges[1][1], 1.0e-5f);
    }

    private void cornerFlowStepsMeetWithoutDuplicateCoplanarFaces() {
        Map<Long, BlockState> corner = new HashMap<>();
        corner.put(key(4, 1, 4), stoneState());
        corner.put(key(5, 1, 4), stoneState());
        corner.put(key(4, 1, 5), stoneState());
        corner.put(key(4, 2, 4), waterState(8, false));
        corner.put(key(5, 2, 4), waterState(4, false));
        corner.put(key(4, 2, 5), waterState(6, false));
        ChunkMesh mesh = newMesh(8, source(8, corner, airState()), true);
        assertEquals(13 * 4, mesh.translucent().vertexCount(),
                "corner flow emits three tops, two steps and eight outer side quads once");
        java.util.List<float[]> xPlane = quadsOnPlane(mesh.translucent(), 1f, 0f, 0f, 0, 5.0f);
        assertEquals(2, xPlane.size(),
                "x=5 plane holds the high-to-east step and the adjacent east outer face");
        java.util.List<float[]> sortedX = xPlane.stream()
                .sorted((a, b) -> Float.compare(a[0], b[0]))
                .toList();
        assertEquals(2.0f, sortedX.get(0)[0], 1.0e-5f);
        assertEquals(2.0f + 6.0f / 9.0f, sortedX.get(0)[1], 1.0e-5f);
        assertEquals(2.0f + 4.0f / 9.0f, sortedX.get(1)[0], 1.0e-5f);
        assertEquals(2.0f + 8.0f / 9.0f, sortedX.get(1)[1], 1.0e-5f);
        java.util.List<float[]> zPlane = quadsOnPlane(mesh.translucent(), 0f, 0f, 1f, 2, 5.0f);
        assertEquals(2, zPlane.size(),
                "z=5 plane holds the high-to-south step and the adjacent south outer face");
        java.util.List<float[]> sortedZ = zPlane.stream()
                .sorted((a, b) -> Float.compare(a[0], b[0]))
                .toList();
        assertEquals(2.0f, sortedZ.get(0)[0], 1.0e-5f);
        assertEquals(2.0f + 4.0f / 9.0f, sortedZ.get(0)[1], 1.0e-5f);
        assertEquals(2.0f + 6.0f / 9.0f, sortedZ.get(1)[0], 1.0e-5f);
        assertEquals(2.0f + 8.0f / 9.0f, sortedZ.get(1)[1], 1.0e-5f);
    }

    private void nonGreedyMesherMatchesLegacyVoxelMesherOutput() {
        int height = 16;
        Map<Long, BlockState> blocks = new HashMap<>();
        for (int x = 1; x <= 10; x++) {
            for (int z = 2; z <= 9; z++) {
                blocks.put(key(x, 0, z), stoneState());
                if ((x + z) % 3 == 0) {
                    blocks.put(key(x, 1, z), stoneState());
                }
            }
        }
        blocks.put(key(4, 2, 4), glass.defaultState());
        blocks.put(key(5, 2, 4), glass.defaultState());
        VoxelMesher.BlockSource source = source(height, blocks, airState());

        ChunkMesh legacy = oldMesh(height, source);
        ChunkMesh fast = newMesh(height, source, false);

        assertEquals(legacy.opaque(), fast.opaque());
        assertEquals(legacy.translucent(), fast.translucent());
        assertTrue(fast.opaque().indexCount() > 0);
        assertTrue(fast.translucent().indexCount() > 0);
    }

    private void greedyMergesFlatFullCubeFacesWithoutChangingSurfaceArea() {
        int height = 8;
        Map<Long, BlockState> blocks = new HashMap<>();
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                for (int y = 0; y < 4; y++) {
                    blocks.put(key(x, y, z), stoneState());
                }
            }
        }
        VoxelMesher.BlockSource source = source(height, blocks, airState());
        ChunkMesh legacy = newMesh(height, source, false);
        ChunkMesh greedy = newMesh(height, source, true);

        assertTrue(greedy.opaque().vertexCount() < legacy.opaque().vertexCount() / 4,
                "flat cube faces should merge into a small number of quads: legacy="
                        + legacy.opaque().vertexCount() + " greedy=" + greedy.opaque().vertexCount());
        assertEquals(totalArea(legacy.opaque()), totalArea(greedy.opaque()), 1.0e-3);
        assertEquals(legacy.translucent(), greedy.translucent());

        float[] vertices = greedy.opaque().vertexData();
        int greedyVertices = 0;
        for (int index = 0; index < greedy.opaque().vertexCount(); index++) {
            int offset = index * FLOATS;
            if (vertices[offset + 5] == 2.0f) {
                greedyVertices++;
                float tileMinU = vertices[offset + 3];
                float tileMinV = vertices[offset + 4];
                float tileMaxU = vertices[offset + 10];
                float tileMaxV = vertices[offset + 11];
                assertTrue(tileMaxU > tileMinU && tileMaxV > tileMinV,
                        "greedy quad must carry a valid sprite rectangle");
                assertTrue(vertices[offset + 8] >= 0.55f && vertices[offset + 8] <= 1.0f);
                assertTrue(vertices[offset + 9] == 1.0f || vertices[offset + 9] == 0.68f);
            }
        }
        assertTrue(greedyVertices > 0);
    }

    private void liquidSurfaceHeightsFollowLevelAndFallingRules() {
        assertEquals(8.0f / 9.0f, LiquidState.surfaceHeight(waterState(8, false)), 1.0e-6f);
        assertEquals(4.0f / 9.0f, LiquidState.surfaceHeight(waterState(4, false)), 1.0e-6f);
        assertEquals(1.0f / 9.0f, LiquidState.surfaceHeight(waterState(1, false)), 1.0e-6f);
        assertEquals(1.0f, LiquidState.surfaceHeight(waterState(2, true)), 1.0e-6f);
        assertEquals(8, LiquidState.level(airState()));
        assertFalse(LiquidState.isLiquid(stoneState()));
        assertTrue(LiquidState.sameLiquid(waterState(8, false), waterState(4, true)));
        // 连续的柱子将较低的单元延伸至整个高度；暴露的表面细胞保持 FluidState 高度。
        assertEquals(1.0f, LiquidState.effectiveSurfaceHeight(
                waterState(8, false), waterState(8, false)), 1.0e-6f);
        assertEquals(1.0f, LiquidState.effectiveSurfaceHeight(
                waterState(4, false), waterState(2, true)), 1.0e-6f);
        assertEquals(4.0f / 9.0f, LiquidState.effectiveSurfaceHeight(
                waterState(4, false), airState()), 1.0e-6f);

        Map<Long, BlockState> blocks = new HashMap<>();
        blocks.put(key(2, 2, 2), waterState(8, false));
        blocks.put(key(12, 2, 2), waterState(4, false));
        blocks.put(key(12, 2, 12), waterState(2, true));
        ChunkMesh mesh = newMesh(8, source(8, blocks, airState()), true);
        assertTrue(mesh.opaque().indexCount() == 0);
        float[] vertices = mesh.translucent().vertexData();
        float[] upHeights = new float[] {Float.NaN, Float.NaN, Float.NaN};
        for (int index = 0; index < mesh.translucent().vertexCount(); index++) {
            int offset = index * FLOATS;
            float nx = vertices[offset + 3];
            float ny = vertices[offset + 4];
            float px = vertices[offset];
            float py = vertices[offset + 1];
            float pz = vertices[offset + 2];
            if (ny > 0.5f) {
                if (px >= 1.9f && px <= 3.1f && pz >= 1.9f && pz <= 3.1f) {
                    upHeights[0] = py;
                } else if (px >= 11.9f && px <= 13.1f && pz >= 1.9f && pz <= 3.1f) {
                    upHeights[1] = py;
                } else if (px >= 11.9f && px <= 13.1f && pz >= 11.9f && pz <= 13.1f) {
                    upHeights[2] = py;
                }
            }
            assertTrue(Float.isFinite(nx + ny));
        }
        assertEquals(2.0f + 8.0f / 9.0f, upHeights[0], 1.0e-5f, "source level 8 top");
        assertEquals(2.0f + 4.0f / 9.0f, upHeights[1], 1.0e-5f, "flowing level 4 top");
        // 落柱占满方块单元高度，与 surfaceHeight 一致。
        assertEquals(3.0f, upHeights[2], 1.0e-5f, "falling top");
    }

    private void liquidCullsInternalFacesAndKeepsExposedTopBottomSides() {
        Map<Long, BlockState> single = new HashMap<>();
        single.put(key(8, 2, 8), waterState(8, false));
        ChunkMesh singleMesh = newMesh(8, source(8, single, airState()), true);
        assertEquals(24, singleMesh.translucent().vertexCount(), "six exposed faces = 24 vertices");
        assertTrue(hasFace(singleMesh.translucent(), 0f, 1f, 0f));
        assertTrue(hasFace(singleMesh.translucent(), 0f, -1f, 0f));
        float[] vertices = singleMesh.translucent().vertexData();
        float maxY = Float.NEGATIVE_INFINITY;
        for (int index = 0; index < singleMesh.translucent().vertexCount(); index++) {
            maxY = Math.max(maxY, vertices[index * FLOATS + 1]);
        }
        assertEquals(2.0f + 8.0f / 9.0f, maxY, 1.0e-5f);

        Map<Long, BlockState> adjacent = new HashMap<>();
        adjacent.put(key(8, 2, 8), waterState(8, false));
        adjacent.put(key(9, 2, 8), waterState(8, false));
        ChunkMesh adjacentMesh = newMesh(8, source(8, adjacent, airState()), true);
        assertEquals(40, adjacentMesh.translucent().vertexCount(),
                "shared liquid side is culled (10 exposed faces)");
        float[] adjacentVertices = adjacentMesh.translucent().vertexData();
        for (int index = 0; index < adjacentMesh.translucent().vertexCount(); index++) {
            int offset = index * FLOATS;
            if (Math.abs(adjacentVertices[offset + 3]) > 0.5f && adjacentVertices[offset] == 9.0f) {
                throw new AssertionError("internal liquid side at x=9 should be culled");
            }
        }

        Map<Long, BlockState> stacked = new HashMap<>();
        stacked.put(key(8, 2, 8), waterState(8, false));
        stacked.put(key(8, 3, 8), waterState(8, false));
        ChunkMesh stackedMesh = newMesh(8, source(8, stacked, airState()), true);
        assertEquals(40, stackedMesh.translucent().vertexCount(),
                "internal horizontal faces between same liquid are culled");

        Map<Long, BlockState> aboveStone = new HashMap<>();
        aboveStone.put(key(8, 1, 8), stoneState());
        aboveStone.put(key(8, 2, 8), waterState(8, false));
        ChunkMesh aboveStoneMesh = newMesh(8, source(8, aboveStone, airState()), true);
        assertFalse(hasFace(aboveStoneMesh.translucent(), 0f, -1f, 0f),
                "liquid bottom coplanar with solid ground must be culled to avoid z-fighting");
    }

    private void stackedLiquidColumnsHaveNoVerticalGapAndCenterCompatibleSideSegments() {
        Map<Long, BlockState> stacked = new HashMap<>();
        stacked.put(key(8, 1, 8), stoneState());
        stacked.put(key(8, 2, 8), waterState(8, false));
        stacked.put(key(8, 3, 8), waterState(8, false));
        ChunkMesh mesh = newMesh(8, source(8, stacked, airState()), true);
        // 底部在石地板上方被剔除；顶部 + 4 条边 x 2 个单元 = 9 个面 = 36 顶点。
        assertEquals(36, mesh.translucent().vertexCount());
        assertFalse(hasFace(mesh.translucent(), 0f, -1f, 0f));
        java.util.List<float[]> west = quadsOnPlane(mesh.translucent(), -1f, 0f, 0f, 0, 8.0f);
        assertEquals(2, west.size(), "one west face per water cell");
        // 下部单元格跨度 [2, 3] 和上部单元格 [3, 3.8889]：连续，无垂直间隙。
        float[][] ranges = west.stream()
                .map(quad -> new float[] {quad[0], quad[1]})
                .sorted((a, b) -> Float.compare(a[0], b[0]))
                .toArray(float[][]::new);
        assertEquals(2.0f, ranges[0][0], 1.0e-5f);
        assertEquals(3.0f, ranges[0][1], 1.0e-5f);
        assertEquals(3.0f, ranges[1][0], 1.0e-5f);
        assertEquals(3.0f + 8.0f / 9.0f, ranges[1][1], 1.0e-5f);
    }

    private void twoLayerBasinEmitsOnlyExposedTopSurface() {
        int baseY = 2;
        Map<Long, BlockState> blocks = new HashMap<>();
        for (int x = 0; x <= 5; x++) {
            for (int z = 0; z <= 5; z++) {
                blocks.put(key(x, baseY - 1, z), stoneState());
                boolean perimeter = x == 0 || x == 5 || z == 0 || z == 5;
                for (int y = baseY; y <= baseY + 1; y++) {
                    blocks.put(key(x, y, z), perimeter ? stoneState() : waterState(8, false));
                }
            }
        }
        ChunkMesh mesh = newMesh(8, source(8, blocks, airState()), true);
        // 仅 4x4 顶部四边形：无支撑底面（与地板共面），无内部
        // 两个水层之间的面，并且所有盆壁侧面都被遮挡。
        assertEquals(16 * 4, mesh.translucent().vertexCount(),
                "basin must emit only 16 exposed top quads");
        assertEquals(16 * 6, mesh.translucent().indexCount());
        assertFalse(hasFace(mesh.translucent(), 0f, -1f, 0f), "no submerged floor-aligned bottom");
        assertFalse(hasFace(mesh.translucent(), 1f, 0f, 0f), "no basin-wall side faces");
        assertFalse(hasFace(mesh.translucent(), -1f, 0f, 0f));
        assertFalse(hasFace(mesh.translucent(), 0f, 0f, 1f));
        assertFalse(hasFace(mesh.translucent(), 0f, 0f, -1f));
        // 确定性重复网格划分产生相同的几何形状。
        assertEquals(mesh.translucent(),
                newMesh(8, source(8, blocks, airState()), true).translucent());
        ChunkMesh legacy = oldMesh(8, source(8, blocks, airState()));
        assertEquals(16 * 4, legacy.translucent().vertexCount(),
                "legacy VoxelMesher liquid path uses the same exposed-face rules");
        assertFalse(hasFace(legacy.translucent(), 0f, -1f, 0f));
    }

    private void unequalLiquidHeightsEmitExactlyOneStepFaceWithoutDuplicates() {
        Map<Long, BlockState> blocks = new HashMap<>();
        blocks.put(key(8, 2, 8), waterState(8, false));
        blocks.put(key(9, 2, 8), waterState(4, false));
        ChunkMesh mesh = newMesh(8, source(8, blocks, airState()), true);
        // 顶部 x2 + 底部 x2 + 外侧 x6 + 一个共享台阶面 = 11 个四边形 = 44 顶点。
        assertEquals(44, mesh.translucent().vertexCount());
        java.util.List<float[]> eastAtNine = quadsOnPlane(mesh.translucent(), 1f, 0f, 0f, 0, 9.0f);
        assertEquals(1, eastAtNine.size(), "only the higher cell emits the step face");
        assertEquals(2.0f + 4.0f / 9.0f, eastAtNine.get(0)[0], 1.0e-5f);
        assertEquals(2.0f + 8.0f / 9.0f, eastAtNine.get(0)[1], 1.0e-5f);
        assertTrue(quadsOnPlane(mesh.translucent(), -1f, 0f, 0f, 0, 9.0f).isEmpty(),
                "lower cell must not emit a coplanar duplicate west face");
    }

    private void equalEffectiveHeightVariantsCullSharedLiquidSide() {
        Map<Long, BlockState> blocks = new HashMap<>();
        blocks.put(key(8, 2, 8), waterState(8, true));
        blocks.put(key(9, 2, 8), waterState(2, true));
        ChunkMesh mesh = newMesh(8, source(8, blocks, airState()), true);
        assertEquals(40, mesh.translucent().vertexCount(),
                "falling states share the full-cell height and cull the shared side");
    }

    private void sharedLiquidFacesCullAcrossChunkBorders() {
        Map<Long, BlockState> blocks = new HashMap<>();
        blocks.put(key(15, 2, 8), waterState(8, false));
        blocks.put(key(16, 2, 8), waterState(8, false));
        VoxelMesher.BlockSource worldSource = (x, y, z) -> {
            if (y < 0 || y >= 8 || x < -1 || x > 40 || z < -1 || z > 16) {
                return airState();
            }
            return blocks.getOrDefault(key(x, y, z), airState());
        };
        ChunkMesh left = ChunkMesher.meshColumn(0, 0, 0, 8, worldSource, table, true);
        ChunkMesh right = ChunkMesher.meshColumn(1, 0, 0, 8, worldSource, table, true);
        assertEquals(20, left.translucent().vertexCount(), "left chunk exposes 5 faces");
        assertEquals(20, right.translucent().vertexCount(), "right chunk exposes 5 faces");
        assertTrue(quadsOnPlane(left.translucent(), 1f, 0f, 0f, 0, 16.0f).isEmpty(),
                "chunk 0 must cull its border side against chunk 1 liquid");
        assertTrue(quadsOnPlane(right.translucent(), -1f, 0f, 0f, 0, 16.0f).isEmpty(),
                "chunk 1 must cull its border side against chunk 0 liquid");
    }

    private void lavaBasinCullsInternalFacesAndIsFullbrightOpaque() {
        int baseY = 2;
        Map<Long, BlockState> blocks = new HashMap<>();
        for (int x = 0; x <= 5; x++) {
            for (int z = 0; z <= 5; z++) {
                blocks.put(key(x, baseY - 1, z), stoneState());
                boolean perimeter = x == 0 || x == 5 || z == 0 || z == 5;
                for (int y = baseY; y <= baseY + 1; y++) {
                    blocks.put(key(x, y, z), perimeter ? stoneState() : lavaState(8, false));
                }
            }
        }
        ChunkMesh mesh = newMesh(8, source(8, blocks, airState()), true);
        assertEquals(16 * 4, mesh.translucent().vertexCount(),
                "lava basin must emit only its 16 exposed top quads");
        float[] vertices = mesh.translucent().vertexData();
        for (int vertex = 0; vertex < mesh.translucent().vertexCount(); vertex++) {
            int offset = vertex * FLOATS;
            assertEquals(1.0f, vertices[offset + 10], 1.0e-6f, "lava must be fullbright emissive");
            assertEquals(1.0f, vertices[offset + 11], 1.0e-6f, "opaque lava vertex alpha must be 1");
            assertTrue(vertices[offset + 4] > 0.5f, "only upward surface faces remain");
        }
        assertFalse(hasFace(mesh.translucent(), 0f, -1f, 0f));
        AtlasSprite lavaFrame0 = atlas.liquidFrame0(lavaId);
        assertNotNull(lavaFrame0);
        float minU = lavaFrame0.u0() - 1.0e-5f;
        float maxU = lavaFrame0.u1() + 1.0e-5f;
        for (int vertex = 0; vertex < mesh.translucent().vertexCount(); vertex++) {
            float u = vertices[vertex * FLOATS + 6];
            assertTrue(u >= minU && u <= maxU, "lava geometry uses the lava frame-0 atlas region");
        }
    }

    private void largeWaterAndLavaVolumesEmitOnlyBoundaryFaces() {
        int width = 6;
        int depth = 5;
        int height = 3;
        int expectedQuads = width * depth + 2 * height * (width + depth);
        for (BlockState liquidState : new BlockState[] {waterState(8, false), lavaState(8, false)}) {
            Map<Long, BlockState> blocks = new HashMap<>();
            for (int x = 1; x <= width + 2; x++) {
                for (int z = 1; z <= depth + 2; z++) {
                    blocks.put(key(x, 1, z), stoneState());
                }
            }
            for (int y = 2; y < 2 + height; y++) {
                for (int x = 2; x < 2 + width; x++) {
                    for (int z = 2; z < 2 + depth; z++) {
                        blocks.put(key(x, y, z), liquidState);
                    }
                }
            }
            ChunkMesh mesh = newMesh(10, source(10, blocks, airState()), true);
            assertEquals(expectedQuads * 4, mesh.translucent().vertexCount(),
                    "only exposed top + exterior boundary side faces may be emitted");
            assertFalse(hasFace(mesh.translucent(), 0f, -1f, 0f), "supported bottoms must be culled");
            // 内部垂直平面不得包含任何发射侧面。
            for (int interiorX = 3; interiorX <= 2 + width - 1; interiorX++) {
                assertTrue(quadsOnPlane(mesh.translucent(), 1f, 0f, 0f, 0, interiorX).isEmpty(),
                        "interior +X plane must be culled");
                assertTrue(quadsOnPlane(mesh.translucent(), -1f, 0f, 0f, 0, interiorX).isEmpty(),
                        "interior -X plane must be culled");
            }
            for (int interiorZ = 3; interiorZ <= 2 + depth - 1; interiorZ++) {
                assertTrue(quadsOnPlane(mesh.translucent(), 0f, 0f, 1f, 2, interiorZ).isEmpty(),
                        "interior +Z plane must be culled");
                assertTrue(quadsOnPlane(mesh.translucent(), 0f, 0f, -1f, 2, interiorZ).isEmpty(),
                        "interior -Z plane must be culled");
            }
        }
    }

    private void differentLiquidTypesDoNotCullTheirSharedInterface() {
        Map<Long, BlockState> blocks = new HashMap<>();
        blocks.put(key(8, 2, 8), waterState(8, false));
        blocks.put(key(9, 2, 8), lavaState(8, false));
        ChunkMesh mesh = newMesh(8, source(8, blocks, airState()), true);
        // 每个单元保持顶部 + 底部 + 4 条边：共享平面不位于流体的内部。
        assertEquals(12 * 4, mesh.translucent().vertexCount());
        assertEquals(1, quadsOnPlane(mesh.translucent(), 1f, 0f, 0f, 0, 9.0f).size(),
                "water side at the water/lava interface");
        assertEquals(1, quadsOnPlane(mesh.translucent(), -1f, 0f, 0f, 0, 9.0f).size(),
                "lava side at the water/lava interface");
    }

    private void lavaUsesSameLevelAndFallingCullingRules() {
        Map<Long, BlockState> stepped = new HashMap<>();
        stepped.put(key(8, 2, 8), lavaState(8, false));
        stepped.put(key(9, 2, 8), lavaState(4, false));
        assertEquals(44, newMesh(8, source(8, stepped, airState()), true).translucent().vertexCount(),
                "unequal lava heights emit exactly one step face");
        Map<Long, BlockState> equal = new HashMap<>();
        equal.put(key(8, 2, 8), lavaState(8, true));
        equal.put(key(9, 2, 8), lavaState(2, true));
        assertEquals(40, newMesh(8, source(8, equal, airState()), true).translucent().vertexCount(),
                "falling lava states at equal effective height cull the shared side");
    }

    private void underwaterStateSuppliesDenseFogAndHidesSky() {
        LiquidViewState water = LiquidViewState.submerged(
                LiquidAppearance.forBlockId(ResourceLocation.of("test", "water")));
        UnderwaterState surface = UnderwaterState.of(EnvironmentState.DAY, LiquidViewState.NONE);
        assertFalse(surface.underwater());
        assertFalse(surface.hideSky());
        UnderwaterState submerged = UnderwaterState.of(EnvironmentState.DAY, water);
        assertTrue(submerged.underwater());
        assertTrue(submerged.hideSky());
        assertTrue(submerged.fogEndFraction() < surface.fogEndFraction());
        assertTrue(submerged.fogColor().blue() > submerged.fogColor().red() * 2.0f);
        assertTrue(submerged.ambientScale() < 1.0f);
        UnderwaterState night = UnderwaterState.of(EnvironmentState.NIGHT, water);
        assertTrue(night.fogColor().blue() < submerged.fogColor().blue());
        assertTrue(submerged.tintAlpha() > 0.0f);
    }

    /**
     * 对于具有给定法线且位于 {@code x = planeX} 上的每个发出的四边形，返回 {@code [minY, maxY]}。Liquid 四边形始终在索引前添加四个连续的顶点。
     */
    private static java.util.List<float[]> quadsOnPlane(
            MeshData mesh, float nx, float ny, float nz, int axis, float planeValue) {
        float[] vertices = mesh.vertexData();
        java.util.List<float[]> result = new java.util.ArrayList<>();
        for (int vertex = 0; vertex + 3 < mesh.vertexCount(); vertex += 4) {
            boolean matches = true;
            for (int corner = 0; corner < 4; corner++) {
                int offset = (vertex + corner) * FLOATS;
                if (vertices[offset + 3] != nx || vertices[offset + 4] != ny || vertices[offset + 5] != nz
                        || Math.abs(vertices[offset + axis] - planeValue) > 1.0e-4f) {
                    matches = false;
                    break;
                }
            }
            if (matches) {
                float minY = Float.POSITIVE_INFINITY;
                float maxY = Float.NEGATIVE_INFINITY;
                for (int corner = 0; corner < 4; corner++) {
                    float py = vertices[(vertex + corner) * FLOATS + 1];
                    minY = Math.min(minY, py);
                    maxY = Math.max(maxY, py);
                }
                result.add(new float[] {minY, maxY});
            }
        }
        return result;
    }

    private static boolean hasFace(MeshData mesh, float nx, float ny, float nz) {
        float[] vertices = mesh.vertexData();
        for (int index = 0; index < mesh.vertexCount(); index++) {
            int offset = index * FLOATS;
            if (vertices[offset + 3] == nx && vertices[offset + 4] == ny && vertices[offset + 5] == nz) {
                return true;
            }
        }
        return false;
    }

    private static double totalArea(MeshData mesh) {
        float[] vertices = mesh.vertexData();
        int[] indices = mesh.indexData();
        double area = 0.0;
        for (int index = 0; index < indices.length; index += 3) {
            int a = indices[index] * FLOATS;
            int b = indices[index + 1] * FLOATS;
            int c = indices[index + 2] * FLOATS;
            double ux = vertices[b] - vertices[a];
            double uy = vertices[b + 1] - vertices[a + 1];
            double uz = vertices[b + 2] - vertices[a + 2];
            double vx = vertices[c] - vertices[a];
            double vy = vertices[c + 1] - vertices[a + 1];
            double vz = vertices[c + 2] - vertices[a + 2];
            double cx = uy * vz - uz * vy;
            double cy = uz * vx - ux * vz;
            double cz = ux * vy - uy * vx;
            area += 0.5 * Math.sqrt(cx * cx + cy * cy + cz * cz);
        }
        return area;
    }

    private static byte[] tileBytes(ProceduralAtlas atlas, ResourceLocation spriteId) {
        AtlasSprite sprite = atlas.sprite(spriteId);
        int originX = Math.round(sprite.u0() * atlas.width());
        int originY = Math.round(sprite.v0() * atlas.height());
        byte[] pixels = atlas.textureData().pixels();
        int rowBytes = ProceduralAtlas.TILE_SIZE * 4;
        byte[] tile = new byte[rowBytes * ProceduralAtlas.TILE_SIZE];
        for (int y = 0; y < ProceduralAtlas.TILE_SIZE; y++) {
            System.arraycopy(pixels, ((originY + y) * atlas.width() + originX) * 4,
                    tile, y * rowBytes, rowBytes);
        }
        return tile;
    }
}
