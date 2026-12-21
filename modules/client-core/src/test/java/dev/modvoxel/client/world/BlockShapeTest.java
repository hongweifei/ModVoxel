package dev.modvoxel.client.world;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Axis;
import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.BlockProperty;
import dev.modvoxel.api.content.BlockSettings;
import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.math.Direction;
import dev.modvoxel.api.registry.GameRegistry;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.client.world.BlockVisuals.BlockBox;
import dev.modvoxel.client.world.BlockVisuals.ShapeBox;
import dev.modvoxel.client.world.BlockVisuals.VisualShape;
import dev.modvoxel.render.mesh.ChunkMesh;
import dev.modvoxel.render.mesh.MeshData;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BlockShapeTest {

    private enum SlabType {
        BOTTOM, TOP, DOUBLE
    }

    private enum IciclePart {
        BASE, MIDDLE, TIP
    }

    private GameRegistry registry;
    private Block air;
    private Block stone;
    private Block slab;
    private Block stairs;
    private Block wall;
    private Block pillar;
    private Block icicle;
    private Block crystal;
    private Block brittle;
    private BlockVisuals visuals;
    private ProceduralAtlas atlas;

    @BeforeEach
    void setUp() {
        registry = new GameRegistry();
        air = new Block(BlockSettings.builder()
                .solid(false).fullCube(false).opaque(false).replaceable(true).breakable(false).build());
        stone = new Block(BlockSettings.builder().build());
        slab = new Block(BlockSettings.builder().fullCube(false)
                .property(BlockProperty.enumOf("type", SlabType.class, SlabType.BOTTOM)).build());
        stairs = new Block(BlockSettings.builder().fullCube(false)
                .property(BlockProperty.enumOf("facing", Direction.class, Direction.NORTH))
                .property(BlockProperty.bool("top", false)).build());
        wall = new Block(BlockSettings.builder().fullCube(false)
                .property(BlockProperty.bool("up", true))
                .property(BlockProperty.bool("north", false))
                .property(BlockProperty.bool("south", false))
                .property(BlockProperty.bool("east", false))
                .property(BlockProperty.bool("west", false)).build());
        pillar = new Block(BlockSettings.builder()
                .property(BlockProperty.enumOf("axis", Axis.class, Axis.Y)).build());
        icicle = new Block(BlockSettings.builder().fullCube(false).opaque(false)
                .property(BlockProperty.enumOf("part", IciclePart.class, IciclePart.BASE))
                .property(BlockProperty.enumOf("facing", Direction.class, Direction.DOWN)).build());
        crystal = new Block(BlockSettings.builder().fullCube(false).opaque(false).lightEmission(4)
                .property(BlockProperty.enumOf("facing", Direction.class, Direction.UP)).build());
        brittle = new Block(BlockSettings.builder()
                .property(BlockProperty.integer("crack", 0, 3, 0)).build());
        register("air", air);
        register("stone", stone);
        register("packed_ice_brick_slab", slab);
        register("packed_ice_brick_stairs", stairs);
        register("packed_ice_brick_wall", wall);
        register("calcite_pillar", pillar);
        register("icicle", icicle);
        register("ice_crystal", crystal);
        register("brittle_ice", brittle);
        atlas = ProceduralAtlas.generate(registry.registry(Registries.BLOCK));
        visuals = new BlockVisuals(
                registry.registry(Registries.BLOCK), atlas, ResourceLocation.of("test", "air"));
    }

    private void register(String path, Block block) {
        registry.register(Registries.BLOCK, ResourceLocation.of("test", path), block);
    }

    private static BlockState stateWith(Block block, String property, Object value) {
        for (BlockState state : block.states()) {
            if (value.equals(state.values().get(property))) {
                return state;
            }
        }
        throw new IllegalArgumentException("No state with " + property + "=" + value);
    }

    private ChunkMesh mesh(BlockState... statesAtCenter) {
        BlockState[][][] grid = new BlockState[3][3][3];
        for (int x = 0; x < 3; x++) {
            for (int y = 0; y < 3; y++) {
                for (int z = 0; z < 3; z++) {
                    grid[x][y][z] = air.defaultState();
                }
            }
        }
        for (int index = 0; index < statesAtCenter.length; index++) {
            grid[1 + index][1][1] = statesAtCenter[index];
        }
        VoxelMesher.BlockSource source = (x, y, z) -> {
            if (x < 0 || y < 0 || z < 0 || x >= 3 || y >= 3 || z >= 3) {
                return null;
            }
            return grid[x][y][z];
        };
        return VoxelMesher.meshColumn(0, 0, 0, 16, source, visuals::shape);
    }

    private static int faces(MeshData data) {
        return data.vertexCount() / 4;
    }

    private static BlockBox box(VisualShape shape, int index) {
        return shape.boxes().get(index).box();
    }

    private static void assertBox(BlockBox box, float minX, float minY, float minZ, float maxX, float maxY, float maxZ) {
        assertEquals(minX, box.minX(), 1.0e-5f);
        assertEquals(minY, box.minY(), 1.0e-5f);
        assertEquals(minZ, box.minZ(), 1.0e-5f);
        assertEquals(maxX, box.maxX(), 1.0e-5f);
        assertEquals(maxY, box.maxY(), 1.0e-5f);
        assertEquals(maxZ, box.maxZ(), 1.0e-5f);
    }

    @Test
    void slabStairsWallAndPillarShapesCullAndRotateCorrectly() {
        slabsUseHalfBoxesAndDoubleSlabUsesFullGeometryWithoutFullCubeOcclusion();
        stairsRotateStepHalfAndFlipWithTopProperty();
        wallBuildsPostAndConnectionArmsWithCorrectInternalCulling();
        pillarRotatesEndTextureByAxisAndKeepsFullCubeGeometry();
    }

    @Test
    void iceFeaturesAndFaceCullingRespectShapeAndOpacity() {
        iciclePartsTaperAndOrientAlongFacing();
        crystalFacingProducesDirectionalCluster();
        brittleIceCrackStagesSwitchFaceSpritesAndTint();
        faceCullingOnlyAgainstFullOpaqueCubes();
    }

    private void slabsUseHalfBoxesAndDoubleSlabUsesFullGeometryWithoutFullCubeOcclusion() {
        BlockState bottom = stateWith(slab, "type", SlabType.BOTTOM);
        VisualShape bottomShape = visuals.shape(bottom);
        assertEquals(1, bottomShape.boxes().size());
        assertBox(box(bottomShape, 0), 0, 0, 0, 1, 0.5f, 1);
        assertFalse(bottomShape.fullCube());
        assertFalse(bottomShape.occludesNeighbors());

        BlockState top = stateWith(slab, "type", SlabType.TOP);
        assertBox(box(visuals.shape(top), 0), 0, 0.5f, 0, 1, 1, 1);

        BlockState doubleSlab = stateWith(slab, "type", SlabType.DOUBLE);
        VisualShape doubleShape = visuals.shape(doubleSlab);
        assertBox(box(doubleShape, 0), 0, 0, 0, 1, 1, 1);
        // 对于 slab 来说，Settings.fullCube 是 false，所以即使是双 slab 也不能剔除邻居。
        assertFalse(doubleShape.occludesNeighbors());
        assertFalse(doubleShape.fullCube());

        assertEquals(6, faces(mesh(bottom).opaque()));
        assertEquals(6, faces(mesh(top).opaque()));
        assertEquals(6, faces(mesh(doubleSlab).opaque()));
    }

    private void stairsRotateStepHalfAndFlipWithTopProperty() {
        Map<Direction, float[]> stepByFacing = new HashMap<>();
        stepByFacing.put(Direction.NORTH, new float[] {0, 0.5f, 0, 1, 1, 0.5f});
        stepByFacing.put(Direction.SOUTH, new float[] {0, 0.5f, 0.5f, 1, 1, 1});
        stepByFacing.put(Direction.WEST, new float[] {0, 0.5f, 0, 0.5f, 1, 1});
        stepByFacing.put(Direction.EAST, new float[] {0.5f, 0.5f, 0, 1, 1, 1});
        for (Direction facing : new Direction[] {Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST}) {
            BlockState state = stateWith(stairs, "facing", facing);
            state = state.with(BlockProperty.bool("top", false), false);
            VisualShape shape = visuals.shape(state);
            assertEquals(2, shape.boxes().size());
            assertBox(box(shape, 0), 0, 0, 0, 1, 0.5f, 1);
            float[] expected = stepByFacing.get(facing);
            assertBox(box(shape, 1), expected[0], expected[1], expected[2], expected[3], expected[4], expected[5]);
            assertFalse(shape.occludesNeighbors());
            // 底座顶面保留（部分暴露）；台阶底面是内部的并被剔除。
            assertEquals(11, faces(mesh(state).opaque()));
        }
        BlockState topState = stateWith(stairs, "facing", Direction.NORTH);
        topState = topState.with(BlockProperty.bool("top", true), true);
        VisualShape topShape = visuals.shape(topState);
        assertBox(box(topShape, 0), 0, 0.5f, 0, 1, 1, 1);
        assertBox(box(topShape, 1), 0, 0, 0, 1, 0.5f, 0.5f);
        assertEquals(11, faces(mesh(topState).opaque()));
    }

    private void wallBuildsPostAndConnectionArmsWithCorrectInternalCulling() {
        BlockState bare = wall.defaultState();
        VisualShape bareShape = visuals.shape(bare);
        assertEquals(1, bareShape.boxes().size());
        assertBox(box(bareShape, 0), 0.3125f, 0, 0.3125f, 0.6875f, 1, 0.6875f);
        assertEquals(6, faces(mesh(bare).opaque()));

        BlockState connected = bare
                .with(BlockProperty.bool("north", false), true)
                .with(BlockProperty.bool("east", false), true)
                .with(BlockProperty.bool("up", true), true);
        VisualShape connectedShape = visuals.shape(connected);
        assertEquals(3, connectedShape.boxes().size());
        assertBox(box(connectedShape, 1), 0.375f, 0, 0, 0.625f, 1, 0.3125f);
        assertBox(box(connectedShape, 2), 0.6875f, 0, 0.375f, 1, 1, 0.625f);
        // 每个臂的埋入端面都靠着柱子进行剔除；由于部分暴露，柱面保持不变。
        assertEquals(16, faces(mesh(connected).opaque()));

        BlockState low = bare.with(BlockProperty.bool("up", true), false);
        VisualShape lowShape = visuals.shape(low);
        assertEquals(0.8125f, box(lowShape, 0).maxY(), 1.0e-6f);
    }

    private void pillarRotatesEndTextureByAxisAndKeepsFullCubeGeometry() {
        ResourceLocation pillarId = ResourceLocation.of("test", "calcite_pillar");
        String sideId = ProceduralAtlas.spriteId(pillarId).toString();
        String topId = ProceduralAtlas.variantSpriteId(pillarId, "top").toString();
        assertNotEquals(sideId, topId);
        for (Axis axis : Axis.values()) {
            BlockState state = pillar.defaultState().with(
                    BlockProperty.enumOf("axis", Axis.class, Axis.Y), axis);
            VisualShape shape = visuals.shape(state);
            assertEquals(1, shape.boxes().size());
            assertTrue(shape.fullCube());
            assertTrue(shape.occludesNeighbors());
            BlockVisuals.FaceSprites sprites = shape.boxes().get(0).sprites();
            if (axis == Axis.Y) {
                assertEquals(topId, sprites.up().id().toString());
                assertEquals(topId, sprites.down().id().toString());
                assertEquals(sideId, sprites.north().id().toString());
            } else if (axis == Axis.X) {
                assertEquals(topId, sprites.east().id().toString());
                assertEquals(topId, sprites.west().id().toString());
                assertEquals(sideId, sprites.up().id().toString());
            } else {
                assertEquals(topId, sprites.north().id().toString());
                assertEquals(topId, sprites.south().id().toString());
                assertEquals(sideId, sprites.up().id().toString());
            }
            assertEquals(6, faces(mesh(state).opaque()));
        }
    }

    private void iciclePartsTaperAndOrientAlongFacing() {
        BlockState base = icicle.defaultState()
                .with(BlockProperty.enumOf("part", IciclePart.class, IciclePart.BASE), IciclePart.BASE)
                .with(BlockProperty.enumOf("facing", Direction.class, Direction.DOWN), Direction.DOWN);
        VisualShape baseShape = visuals.shape(base);
        assertEquals(1, baseShape.boxes().size());
        assertBox(box(baseShape, 0), 0.30f, 0, 0.30f, 0.70f, 1, 0.70f);
        assertFalse(baseShape.fullCube());
        assertFalse(baseShape.occludesNeighbors());
        assertEquals(6, faces(mesh(base).opaque()));

        BlockState middle = icicle.defaultState()
                .with(BlockProperty.enumOf("part", IciclePart.class, IciclePart.BASE), IciclePart.MIDDLE)
                .with(BlockProperty.enumOf("facing", Direction.class, Direction.DOWN), Direction.DOWN);
        assertBox(box(visuals.shape(middle), 0), 0.36f, 0, 0.36f, 0.64f, 1, 0.64f);

        BlockState tip = icicle.defaultState()
                .with(BlockProperty.enumOf("part", IciclePart.class, IciclePart.BASE), IciclePart.TIP)
                .with(BlockProperty.enumOf("facing", Direction.class, Direction.DOWN), Direction.DOWN);
        VisualShape tipShape = visuals.shape(tip);
        assertEquals(2, tipShape.boxes().size());
        assertBox(box(tipShape, 0), 0.30f, 0.5f, 0.30f, 0.70f, 1, 0.70f);
        assertBox(box(tipShape, 1), 0.43f, 0, 0.43f, 0.57f, 0.5f, 0.57f);
        // 较窄的尖端段顶面隐藏在较宽的尖端段上。
        assertEquals(11, faces(mesh(tip).opaque()));

        BlockState east = base.with(
                BlockProperty.enumOf("facing", Direction.class, Direction.DOWN), Direction.EAST);
        assertBox(box(visuals.shape(east), 0), 0, 0.30f, 0.30f, 1, 0.70f, 0.70f);
        BlockState north = base.with(
                BlockProperty.enumOf("facing", Direction.class, Direction.DOWN), Direction.NORTH);
        assertBox(box(visuals.shape(north), 0), 0.30f, 0.30f, 0, 0.70f, 0.70f, 1);
    }

    private void crystalFacingProducesDirectionalCluster() {
        Map<Direction, VisualShape> shapes = new HashMap<>();
        for (Direction facing : new Direction[] {Direction.UP, Direction.EAST, Direction.NORTH, Direction.DOWN}) {
            BlockState state = crystal.defaultState().with(
                    BlockProperty.enumOf("facing", Direction.class, Direction.UP), facing);
            VisualShape shape = visuals.shape(state);
            assertEquals(3, shape.boxes().size());
            assertFalse(shape.fullCube());
            assertFalse(shape.occludesNeighbors());
            assertEquals(18, faces(mesh(state).opaque()));
            for (ShapeBox box : shape.boxes()) {
                assertTrue(box.box().minX() >= 0.0f && box.box().maxX() <= 1.0f);
                assertTrue(box.box().minY() >= 0.0f && box.box().maxY() <= 1.0f);
                assertTrue(box.box().minZ() >= 0.0f && box.box().maxZ() <= 1.0f);
            }
            shapes.put(facing, shape);
        }
        assertNotEquals(box(shapes.get(Direction.UP), 0), box(shapes.get(Direction.EAST), 0));
        assertNotEquals(box(shapes.get(Direction.NORTH), 0), box(shapes.get(Direction.EAST), 0));
        BlockBox upMain = box(shapes.get(Direction.UP), 0);
        assertEquals(0.30f, upMain.minY(), 1.0e-5f);
        BlockBox eastMain = box(shapes.get(Direction.EAST), 0);
        assertBox(eastMain, 0.30f, 0.38f, 0.38f, 0.95f, 0.62f, 0.62f);
    }

    private void brittleIceCrackStagesSwitchFaceSpritesAndTint() {
        ResourceLocation brittleId = ResourceLocation.of("test", "brittle_ice");
        String mainId = ProceduralAtlas.spriteId(brittleId).toString();
        BlockState crack0 = stateWith(brittle, "crack", 0);
        assertEquals(mainId, visuals.shape(crack0).boxes().get(0).sprites().up().id().toString());
        for (int stage = 1; stage <= 3; stage++) {
            BlockState state = stateWith(brittle, "crack", stage);
            VisualShape shape = visuals.shape(state);
            assertEquals(1, shape.boxes().size());
            assertTrue(shape.fullCube());
            assertTrue(shape.occludesNeighbors());
            String expected = ProceduralAtlas.variantSpriteId(brittleId, "crack" + stage).toString();
            assertEquals(expected, shape.boxes().get(0).sprites().up().id().toString());
            assertEquals(expected, shape.boxes().get(0).sprites().north().id().toString());
            assertEquals(6, faces(mesh(state).opaque()));
        }
    }

    private void faceCullingOnlyAgainstFullOpaqueCubes() {
        BlockState slabBottom = stateWith(slab, "type", SlabType.BOTTOM);
        // 完全不透明的石立方体旁边的板：立方体上的板面被隐藏并剔除，
        // 而部分石板旁边的石面仍然可见。
        ChunkMesh stoneAndSlab = mesh(slabBottom, stone.defaultState());
        assertEquals(5 + 6, faces(stoneAndSlab.opaque()));
        assertEquals(0, stoneAndSlab.translucent().indexCount());

        // 两个相邻的板不会互相剔除，因为它们都不是完全不透明的立方体。
        ChunkMesh twoSlabs = mesh(slabBottom, slabBottom);
        assertEquals(6 + 6, faces(twoSlabs.opaque()));

        // 另一个石立方体旁边的石立方体剔除两个共享面（总共 10 个暴露面）。
        ChunkMesh twoStones = mesh(stone.defaultState(), stone.defaultState());
        assertEquals(10, faces(twoStones.opaque()));
    }
}
