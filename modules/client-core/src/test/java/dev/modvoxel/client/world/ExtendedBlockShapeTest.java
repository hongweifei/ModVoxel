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
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ExtendedBlockShapeTest {

    private enum DoorHalf { LOWER, UPPER }
    private enum TrapHalf { TOP, BOTTOM }
    private enum Hinge { LEFT, RIGHT }
    private enum ButtonFace { FLOOR, CEILING, WALL }
    private enum BedPart { HEAD, FOOT }
    private enum TallHalf { LOWER, UPPER }
    private enum SlabType { BOTTOM, TOP, DOUBLE }

    private final Map<String, Block> blocks = new HashMap<>();
    private BlockVisuals visuals;

    @BeforeEach
    void setUp() {
        GameRegistry registry = new GameRegistry();
        register(registry, "air", new Block(BlockSettings.builder()
                .solid(false).fullCube(false).opaque(false).replaceable(true).breakable(false).build()));
        register(registry, "dirt", new Block(BlockSettings.builder().build()));
        register(registry, "oak_door", new Block(BlockSettings.builder().fullCube(false).opaque(false)
                .property(BlockProperty.enumOf("facing", Direction.class, Direction.NORTH))
                .property(BlockProperty.enumOf("half", DoorHalf.class, DoorHalf.LOWER))
                .property(BlockProperty.enumOf("hinge", Hinge.class, Hinge.LEFT))
                .property(BlockProperty.bool("open", false)).build()));
        register(registry, "simple_door", new Block(BlockSettings.builder().fullCube(false).opaque(false)
                .property(BlockProperty.enumOf("facing", Direction.class, Direction.NORTH))
                .property(BlockProperty.enumOf("half", DoorHalf.class, DoorHalf.LOWER))
                .property(BlockProperty.bool("open", false)).build()));
        register(registry, "oak_trapdoor", new Block(BlockSettings.builder().fullCube(false).opaque(false)
                .property(BlockProperty.enumOf("facing", Direction.class, Direction.NORTH))
                .property(BlockProperty.enumOf("half", TrapHalf.class, TrapHalf.BOTTOM))
                .property(BlockProperty.bool("open", false)).build()));
        register(registry, "oak_fence", new Block(BlockSettings.builder().fullCube(false).opaque(false)
                .property(BlockProperty.bool("north", false))
                .property(BlockProperty.bool("east", false))
                .property(BlockProperty.bool("south", false))
                .property(BlockProperty.bool("west", false)).build()));
        register(registry, "oak_fence_gate", new Block(BlockSettings.builder().fullCube(false).opaque(false)
                .property(BlockProperty.enumOf("facing", Direction.class, Direction.NORTH))
                .property(BlockProperty.bool("open", false))
                .property(BlockProperty.bool("in_wall", false)).build()));
        register(registry, "oak_sign", new Block(BlockSettings.builder().fullCube(false).opaque(false)
                .property(BlockProperty.integer("rotation", 0, 15, 0)).build()));
        register(registry, "oak_wall_sign", new Block(BlockSettings.builder().fullCube(false).opaque(false)
                .property(BlockProperty.enumOf("facing", Direction.class, Direction.NORTH))
                .property(BlockProperty.bool("attached", true)).build()));
        register(registry, "oak_hanging_sign", new Block(BlockSettings.builder().fullCube(false).opaque(false)
                .property(BlockProperty.integer("rotation", 0, 15, 0))
                .property(BlockProperty.bool("attached", false)).build()));
        register(registry, "wheat_crop", new Block(BlockSettings.builder().fullCube(false).opaque(false)
                .property(BlockProperty.integer("age", 0, 7, 0)).build()));
        register(registry, "rose_bush", new Block(BlockSettings.builder().fullCube(false).opaque(false)
                .property(BlockProperty.enumOf("half", TallHalf.class, TallHalf.LOWER)).build()));
        register(registry, "oak_sapling", plantBlock());
        register(registry, "red_mushroom", plantBlock());
        register(registry, "cactus", new Block(BlockSettings.builder().fullCube(false).opaque(false)
                .property(BlockProperty.integer("age", 0, 15, 0)).build()));
        register(registry, "sugar_cane", new Block(BlockSettings.builder().fullCube(false).opaque(false)
                .property(BlockProperty.integer("age", 0, 15, 0)).build()));
        register(registry, "bamboo", new Block(BlockSettings.builder().fullCube(false).opaque(false)
                .property(BlockProperty.integer("age", 0, 15, 0))
                .property(BlockProperty.bool("leaves", false)).build()));
        register(registry, "lily_pad", plantBlock());
        register(registry, "seagrass", plantBlock());
        register(registry, "kelp", new Block(BlockSettings.builder().fullCube(false).opaque(false)
                .property(BlockProperty.integer("age", 0, 15, 0)).build()));
        register(registry, "vines", new Block(BlockSettings.builder().fullCube(false).opaque(false)
                .property(BlockProperty.bool("up", false))
                .property(BlockProperty.bool("north", false))
                .property(BlockProperty.bool("east", false))
                .property(BlockProperty.bool("south", false))
                .property(BlockProperty.bool("west", false)).build()));
        register(registry, "moss_carpet", plantBlock());
        register(registry, "red_carpet", new Block(BlockSettings.builder().fullCube(false).opaque(false).build()));
        register(registry, "stone_pressure_plate", new Block(BlockSettings.builder().fullCube(false).opaque(false)
                .property(BlockProperty.bool("powered", false)).build()));
        register(registry, "stone_button", new Block(BlockSettings.builder().fullCube(false).opaque(false)
                .property(BlockProperty.enumOf("face", ButtonFace.class, ButtonFace.WALL))
                .property(BlockProperty.enumOf("facing", Direction.class, Direction.NORTH)).build()));
        register(registry, "snow", new Block(BlockSettings.builder().fullCube(false).opaque(false)
                .property(BlockProperty.integer("layers", 1, 8, 1)).build()));
        register(registry, "chain", new Block(BlockSettings.builder().fullCube(false).opaque(false)
                .property(BlockProperty.enumOf("axis", Axis.class, Axis.Y)).build()));
        register(registry, "lantern", new Block(BlockSettings.builder().fullCube(false).opaque(false)
                .lightEmission(12)
                .property(BlockProperty.bool("hanging", false)).build()));
        register(registry, "iron_bars", new Block(BlockSettings.builder().fullCube(false).opaque(false)
                .property(BlockProperty.bool("north", false))
                .property(BlockProperty.bool("east", false))
                .property(BlockProperty.bool("south", false))
                .property(BlockProperty.bool("west", false)).build()));
        register(registry, "glass_pane", new Block(BlockSettings.builder().fullCube(false).opaque(false)
                .property(BlockProperty.bool("north", false))
                .property(BlockProperty.bool("east", false))
                .property(BlockProperty.bool("south", false))
                .property(BlockProperty.bool("west", false)).build()));
        register(registry, "white_candle", new Block(BlockSettings.builder().fullCube(false).opaque(false)
                .lightEmission(6)
                .property(BlockProperty.integer("candles", 1, 4, 1))
                .property(BlockProperty.bool("lit", true)).build()));
        register(registry, "red_bed", new Block(BlockSettings.builder().fullCube(false).opaque(false)
                .property(BlockProperty.enumOf("facing", Direction.class, Direction.NORTH))
                .property(BlockProperty.enumOf("part", BedPart.class, BedPart.FOOT)).build()));
        register(registry, "trapped_chest", new Block(BlockSettings.builder().build()));
        register(registry, "barrel", new Block(BlockSettings.builder().build()));
        register(registry, "stonecutter", new Block(BlockSettings.builder().fullCube(false).build()));
        register(registry, "packed_ice_slab", new Block(BlockSettings.builder().fullCube(false)
                .property(BlockProperty.enumOf("type", SlabType.class, SlabType.BOTTOM)).build()));
        ProceduralAtlas atlas = ProceduralAtlas.generate(registry.registry(Registries.BLOCK));
        visuals = new BlockVisuals(registry.registry(Registries.BLOCK), atlas, ResourceLocation.of("test", "air"));
    }

    private static Block plantBlock() {
        return new Block(BlockSettings.builder().fullCube(false).opaque(false).build());
    }

    private void register(GameRegistry registry, String path, Block block) {
        blocks.put(path, block);
        registry.register(Registries.BLOCK, ResourceLocation.of("test", path), block);
    }

    private VisualShape shape(String path, Object... properties) {
        Block block = blocks.get(path);
        if (block == null) {
            throw new IllegalArgumentException("Unknown test block " + path);
        }
        for (BlockState state : block.states()) {
            boolean match = true;
            for (int index = 0; index < properties.length; index += 2) {
                String name = properties[index].toString();
                String expected = String.valueOf(properties[index + 1]);
                Object actual = state.values().get(name);
                if (actual == null || !String.valueOf(actual).equalsIgnoreCase(expected)) {
                    match = false;
                    break;
                }
            }
            if (match) {
                return visuals.shape(state);
            }
        }
        throw new IllegalArgumentException("No state matching " + java.util.Arrays.toString(properties) + " for " + path);
    }

    private static void assertBox(BlockBox box, float minX, float minY, float minZ,
            float maxX, float maxY, float maxZ) {
        assertEquals(minX, box.minX(), 1.0e-6f, "minX");
        assertEquals(minY, box.minY(), 1.0e-6f, "minY");
        assertEquals(minZ, box.minZ(), 1.0e-6f, "minZ");
        assertEquals(maxX, box.maxX(), 1.0e-6f, "maxX");
        assertEquals(maxY, box.maxY(), 1.0e-6f, "maxY");
        assertEquals(maxZ, box.maxZ(), 1.0e-6f, "maxZ");
    }

    private static BlockBox thinnest(VisualShape shape) {
        return shape.boxes().stream()
                .map(ShapeBox::box)
                .min(java.util.Comparator.comparingDouble(box ->
                        Math.min(box.maxX() - box.minX(), Math.min(box.maxY() - box.minY(), box.maxZ() - box.minZ()))))
                .orElseThrow();
    }

    @Test
    void doorsTrapdoorsFencesAndSignsRenderConnectedShapes() {
        doorsRotateSwingAndStackUpperLower();
        trapdoorsCloseHorizontallyAndOpenOnFacingSide();
        fencesAndGatesBuildPostsArmsAndRotateWhenOpen();
        signsRenderPostsBoardsAndWallOrHangingMounts();
    }

    @Test
    void cropsPlantsUtilityBlocksAndOpaqueNeighbourCulling() {
        cropsScaleWithAgeAndPlantsUseCrossOrSmallBoxes();
        utilityBlocksUseSensibleLayeredAndInsetBoxes();
        onlyFullOpaqueNeighboursCullDoorFacesAndSiblingOverlapsStayValid();
    }

    private void doorsRotateSwingAndStackUpperLower() {
        VisualShape closedNorth = shape("oak_door", "facing", "NORTH", "half", "LOWER",
                "hinge", "LEFT", "open", false);
        assertEquals(2, closedNorth.boxes().size());
        BlockBox northPanel = closedNorth.boxes().get(0).box();
        assertBox(northPanel, 0, 0, 0, 1, 1, 0.1875f);
        VisualShape closedNorthUpper = shape("oak_door", "facing", "NORTH", "half", "UPPER",
                "hinge", "LEFT", "open", false);
        assertEquals(closedNorth.boxes(), closedNorthUpper.boxes(), "upper/lower panels align when stacked");

        VisualShape openLeft = shape("oak_door", "facing", "NORTH", "hinge", "LEFT", "open", true);
        assertBox(openLeft.boxes().get(0).box(), 0, 0, 0, 0.1875f, 1, 1);
        VisualShape openRight = shape("oak_door", "facing", "NORTH", "hinge", "RIGHT", "open", true);
        assertBox(openRight.boxes().get(0).box(), 0.8125f, 0, 0, 1, 1, 1);
        assertNotEquals(openLeft.boxes().get(0).box(), openRight.boxes().get(0).box());

        assertBox(shape("oak_door", "facing", "SOUTH", "open", false).boxes().get(0).box(),
                0, 0, 0.8125f, 1, 1, 1);
        assertBox(shape("oak_door", "facing", "EAST", "open", false).boxes().get(0).box(),
                0.8125f, 0, 0, 1, 1, 1);
        assertBox(shape("oak_door", "facing", "WEST", "open", false).boxes().get(0).box(),
                0, 0, 0, 0.1875f, 1, 1);
        VisualShape simple = shape("simple_door", "facing", "NORTH", "open", false);
        assertEquals(2, simple.boxes().size(), "missing hinge property falls back safely");
        for (ShapeBox box : simple.boxes()) {
            assertTrue(box.box().minX() >= 0.0f && box.box().maxX() <= 1.0f);
        }
    }

    private void trapdoorsCloseHorizontallyAndOpenOnFacingSide() {
        VisualShape bottom = shape("oak_trapdoor", "half", "BOTTOM", "open", false);
        assertEquals(1, bottom.boxes().size());
        assertBox(bottom.boxes().get(0).box(), 0, 0, 0, 1, 0.1875f, 1);
        VisualShape top = shape("oak_trapdoor", "half", "TOP", "open", false);
        assertBox(top.boxes().get(0).box(), 0, 0.8125f, 0, 1, 1, 1);
        assertBox(shape("oak_trapdoor", "facing", "NORTH", "open", true).boxes().get(0).box(),
                0, 0, 0, 1, 1, 0.1875f);
        assertBox(shape("oak_trapdoor", "facing", "SOUTH", "open", true).boxes().get(0).box(),
                0, 0, 0.8125f, 1, 1, 1);
        assertBox(shape("oak_trapdoor", "facing", "WEST", "open", true).boxes().get(0).box(),
                0, 0, 0, 0.1875f, 1, 1);
        assertBox(shape("oak_trapdoor", "facing", "EAST", "open", true).boxes().get(0).box(),
                0.8125f, 0, 0, 1, 1, 1);
    }

    private void fencesAndGatesBuildPostsArmsAndRotateWhenOpen() {
        VisualShape isolated = shape("oak_fence");
        assertEquals(1, isolated.boxes().size());
        assertBox(isolated.boxes().get(0).box(), 0.375f, 0, 0.375f, 0.625f, 1, 0.625f);
        VisualShape connected = shape("oak_fence", "north", true, "east", true);
        assertEquals(3, connected.boxes().size());
        assertBox(connected.boxes().get(1).box(), 0.4375f, 0.3125f, 0, 0.5625f, 0.8125f, 0.375f);
        assertBox(connected.boxes().get(2).box(), 0.625f, 0.3125f, 0.4375f, 1, 0.8125f, 0.5625f);

        VisualShape closed = shape("oak_fence_gate", "facing", "NORTH", "open", false, "in_wall", false);
        assertEquals(4, closed.boxes().size());
        assertBox(closed.boxes().get(0).box(), 0, 0, 0.375f, 0.1875f, 1, 0.625f);
        assertBox(closed.boxes().get(2).box(), 0.1875f, 0.3125f, 0.4375f, 0.8125f, 0.4375f, 0.5625f);
        VisualShape open = shape("oak_fence_gate", "facing", "NORTH", "open", true, "in_wall", false);
        assertEquals(4, open.boxes().size());
        assertBox(open.boxes().get(0).box(), 0.375f, 0, 0, 0.625f, 1, 0.1875f);
        VisualShape low = shape("oak_fence_gate", "facing", "NORTH", "in_wall", true);
        assertEquals(0.875f, low.boxes().get(0).box().maxY(), 1.0e-6f);
    }

    private void signsRenderPostsBoardsAndWallOrHangingMounts() {
        VisualShape standing = shape("oak_sign", "rotation", 0);
        assertEquals(2, standing.boxes().size());
        assertBox(standing.boxes().get(0).box(), 0.4375f, 0, 0.4375f, 0.5625f, 0.5f, 0.5625f);
        assertBox(standing.boxes().get(1).box(), 0.125f, 0.5f, 0.4375f, 0.875f, 0.875f, 0.5625f);
        VisualShape rotated = shape("oak_sign", "rotation", 4);
        assertBox(rotated.boxes().get(1).box(), 0.4375f, 0.5f, 0.125f, 0.5625f, 0.875f, 0.875f);

        VisualShape wall = shape("oak_wall_sign", "facing", "NORTH", "attached", true);
        assertEquals(1, wall.boxes().size());
        assertBox(wall.boxes().get(0).box(), 0.125f, 0.25f, 0, 0.875f, 0.75f, 0.125f);
        assertBox(shape("oak_wall_sign", "facing", "EAST").boxes().get(0).box(),
                0.875f, 0.25f, 0.125f, 1, 0.75f, 0.875f);

        VisualShape hanging = shape("oak_hanging_sign", "rotation", 0);
        assertEquals(3, hanging.boxes().size());
        assertBox(hanging.boxes().get(0).box(), 0.0625f, 0.3125f, 0.4375f, 0.9375f, 0.6875f, 0.5625f);
        assertEquals(1.0f, hanging.boxes().get(1).box().maxY(), 1.0e-6f);
        assertEquals(3, shape("oak_hanging_sign", "rotation", 4).boxes().size());
    }

    private void cropsScaleWithAgeAndPlantsUseCrossOrSmallBoxes() {
        VisualShape young = shape("wheat_crop", "age", 0);
        VisualShape mature = shape("wheat_crop", "age", 7);
        assertEquals(2, young.boxes().size());
        assertEquals(2, mature.boxes().size());
        assertEquals(0.2f, young.boxes().get(0).box().maxY(), 1.0e-6f);
        assertEquals(0.9f, mature.boxes().get(0).box().maxY(), 1.0e-6f);
        assertTrue(mature.boxes().get(0).box().maxY() > young.boxes().get(0).box().maxY());

        VisualShape tallLower = shape("rose_bush", "half", "LOWER");
        VisualShape tallUpper = shape("rose_bush", "half", "UPPER");
        assertEquals(2, tallLower.boxes().size());
        assertEquals(2, tallUpper.boxes().size());
        assertEquals(0.95f, tallLower.boxes().get(0).box().maxY(), 1.0e-6f);

        VisualShape sapling = shape("oak_sapling");
        assertEquals(2, sapling.boxes().size());
        assertEquals(0.55f, sapling.boxes().get(0).box().maxY(), 1.0e-6f);
        VisualShape mushroom = shape("red_mushroom");
        assertEquals(1, mushroom.boxes().size());
        assertBox(mushroom.boxes().get(0).box(), 0.3125f, 0, 0.3125f, 0.6875f, 0.625f, 0.6875f);

        VisualShape cactus = shape("cactus", "age", 0);
        assertEquals(1, cactus.boxes().size());
        assertBox(cactus.boxes().get(0).box(), 0.125f, 0, 0.125f, 0.875f, 0.65f, 0.875f);
        assertEquals(1.0f, shape("cactus", "age", 15).boxes().get(0).box().maxY(), 1.0e-6f);
        VisualShape cane = shape("sugar_cane", "age", 15);
        assertEquals(1, cane.boxes().size());
        assertBox(cane.boxes().get(0).box(), 0.375f, 0, 0.375f, 0.625f, 1, 0.625f);

        assertEquals(1, shape("bamboo", "leaves", false).boxes().size());
        assertEquals(3, shape("bamboo", "leaves", true).boxes().size());

        assertBox(shape("lily_pad").boxes().get(0).box(), 0.0625f, 0, 0.0625f, 0.9375f, 0.0625f, 0.9375f);
        assertEquals(2, shape("seagrass").boxes().size());
        VisualShape kelpYoung = shape("kelp", "age", 0);
        assertEquals(2, kelpYoung.boxes().size());
        assertEquals(0.45f, kelpYoung.boxes().get(0).box().maxY(), 1.0e-6f);
        assertEquals(1.0f, shape("kelp", "age", 15).boxes().get(0).box().maxY(), 1.0e-6f);

        VisualShape vines = shape("vines", "north", true, "east", true);
        assertEquals(2, vines.boxes().size());
        assertBox(vines.boxes().get(0).box(), 0, 0, 0, 1, 1, 0.0625f);
        assertBox(vines.boxes().get(1).box(), 0.9375f, 0, 0, 1, 1, 1);
        assertEquals(1, shape("vines", "up", true).boxes().size());
        assertBox(shape("moss_carpet").boxes().get(0).box(), 0, 0, 0, 1, 0.0625f, 1);
    }

    private void utilityBlocksUseSensibleLayeredAndInsetBoxes() {
        assertBox(shape("red_carpet").boxes().get(0).box(), 0, 0, 0, 1, 0.0625f, 1);
        assertBox(shape("stone_pressure_plate", "powered", false).boxes().get(0).box(),
                0.0625f, 0, 0.0625f, 0.9375f, 0.0625f, 0.9375f);
        assertBox(shape("stone_pressure_plate", "powered", true).boxes().get(0).box(),
                0.0625f, 0, 0.0625f, 0.9375f, 0.03125f, 0.9375f);

        assertBox(shape("stone_button", "face", "FLOOR").boxes().get(0).box(),
                0.3125f, 0, 0.375f, 0.6875f, 0.125f, 0.625f);
        assertBox(shape("stone_button", "face", "CEILING").boxes().get(0).box(),
                0.3125f, 0.875f, 0.375f, 0.6875f, 1, 0.625f);
        assertBox(shape("stone_button", "face", "WALL", "facing", "EAST").boxes().get(0).box(),
                0.875f, 0.375f, 0.3125f, 1, 0.625f, 0.6875f);

        assertEquals(0.375f, shape("snow", "layers", 3).boxes().get(0).box().maxY(), 1.0e-6f);
        assertBox(shape("snow", "layers", 8).boxes().get(0).box(), 0, 0, 0, 1, 1, 1);

        assertBox(shape("chain", "axis", "X").boxes().get(0).box(), 0, 0.4375f, 0.4375f, 1, 0.5625f, 0.5625f);
        assertBox(shape("chain", "axis", "Y").boxes().get(0).box(), 0.4375f, 0, 0.4375f, 0.5625f, 1, 0.5625f);
        assertBox(shape("chain", "axis", "Z").boxes().get(0).box(), 0.4375f, 0.4375f, 0, 0.5625f, 0.5625f, 1);

        assertEquals(3, shape("lantern", "hanging", false).boxes().size());
        assertEquals(3, shape("lantern", "hanging", true).boxes().size());
        assertEquals(1.0f, shape("lantern", "hanging", true).boxes().get(2).box().maxY(), 1.0e-6f);

        VisualShape bars = shape("iron_bars", "north", true, "east", true);
        assertEquals(2, bars.boxes().size());
        assertEquals(1, shape("glass_pane").boxes().size());
        assertEquals(2, shape("glass_pane", "north", true, "east", true).boxes().size());

        VisualShape threeCandles = shape("white_candle", "candles", 3, "lit", true);
        assertEquals(3, threeCandles.boxes().size());
        assertEquals(6.0f / 15.0f, threeCandles.emission(), 1.0e-6f);
        assertEquals(0.0f, shape("white_candle", "candles", 1, "lit", false).emission(), 1.0e-6f);
        assertEquals(4, shape("white_candle", "candles", 4).boxes().size());

        VisualShape foot = shape("red_bed", "part", "FOOT", "facing", "NORTH");
        VisualShape head = shape("red_bed", "part", "HEAD", "facing", "NORTH");
        assertEquals(1, foot.boxes().size());
        assertEquals(2, head.boxes().size());
        assertBox(head.boxes().get(1).box(), 0.125f, 0.5f, 0, 0.875f, 0.625f, 0.25f);

        VisualShape chest = shape("trapped_chest");
        assertEquals(1, chest.boxes().size());
        assertBox(chest.boxes().get(0).box(), 0.0625f, 0, 0.0625f, 0.9375f, 0.875f, 0.9375f);
        assertBox(shape("barrel").boxes().get(0).box(), 0.0625f, 0, 0.0625f, 0.9375f, 1, 0.9375f);
        assertEquals(2, shape("stonecutter").boxes().size());
        assertBox(shape("dirt").boxes().get(0).box(), 0, 0, 0, 1, 1, 1);
    }

    private void onlyFullOpaqueNeighboursCullDoorFacesAndSiblingOverlapsStayValid() {
        BlockState doorState = state("oak_door", "facing", "NORTH", "hinge", "LEFT", "open", false);
        BlockState stone = blocks.get("dirt").defaultState();
        BlockState slab = state("packed_ice_slab", "type", "TOP");

        // 没有邻居的情况下，门板（6 个面）和把手（5 个暴露面；其北面
        // 被面板覆盖）暴露 11 个面。
        ChunkMesh open = mesh(null, doorState);
        assertEquals(11, open.opaque().vertexCount() / 4, "door panel and handle expose 11 faces");

        // 门以北的完全不透明的邻居仅剔除面板的北面；污垢
        // 邻居本身贡献了它的 6 个面。
        ChunkMesh withStone = mesh(stone, doorState);
        assertEquals(10 + 6, withStone.opaque().vertexCount() / 4);

        // 非完整板邻居不会剔除门面（仅完全不透明的立方体遮挡）；
        // 板本身有 6 个面。
        ChunkMesh withSlab = mesh(slab, doorState);
        assertEquals(11 + 6, withSlab.opaque().vertexCount() / 4);

        // 其他形状在单位单元内保持自己的盒子有效。
        VisualShape fence = shape("oak_fence", "north", true, "east", true, "south", true, "west", true);
        assertEquals(5, fence.boxes().size());
        for (ShapeBox box : fence.boxes()) {
            assertTrue(box.box().minX() >= 0 && box.box().maxX() <= 1);
            assertTrue(box.box().minY() >= 0 && box.box().maxY() <= 1);
            assertTrue(box.box().minZ() >= 0 && box.box().maxZ() <= 1);
        }
    }

    private BlockState state(String path, Object... properties) {
        Block block = blocks.get(path);
        for (BlockState state : block.states()) {
            boolean match = true;
            for (int index = 0; index < properties.length; index += 2) {
                Object actual = state.values().get(properties[index].toString());
                if (actual == null || !String.valueOf(actual).equalsIgnoreCase(String.valueOf(properties[index + 1]))) {
                    match = false;
                    break;
                }
            }
            if (match) {
                return state;
            }
        }
        throw new IllegalArgumentException("No state " + path);
    }

    /** 构建一个 3x3x3 网格，门位于（1,1,1），可选的北邻居位于（1,1,0）。 */
    private ChunkMesh mesh(BlockState northNeighbour, BlockState center) {
        BlockState air = blocks.get("air").defaultState();
        BlockState[][][] grid = new BlockState[3][3][3];
        for (int x = 0; x < 3; x++) {
            for (int y = 0; y < 3; y++) {
                for (int z = 0; z < 3; z++) {
                    grid[x][y][z] = air;
                }
            }
        }
        grid[1][1][1] = center;
        if (northNeighbour != null) {
            grid[1][1][0] = northNeighbour;
        }
        VoxelMesher.BlockSource source = (x, y, z) -> {
            if (x < 0 || y < 0 || z < 0 || x >= 3 || y >= 3 || z >= 3) {
                return null;
            }
            return grid[x][y][z];
        };
        return VoxelMesher.meshColumn(0, 0, 0, 3, source, visuals::shape);
    }
}
