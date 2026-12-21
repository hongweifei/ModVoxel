package dev.modvoxel.client.target;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Biome;
import dev.modvoxel.api.content.BiomeSettings;
import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.BlockProperty;
import dev.modvoxel.api.content.BlockSettings;
import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.content.Dimension;
import dev.modvoxel.api.content.DimensionSettings;
import dev.modvoxel.api.content.Item;
import dev.modvoxel.api.content.ItemSettings;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.content.ToolClass;
import dev.modvoxel.api.content.ToolSpec;
import dev.modvoxel.api.event.SimpleEventBus;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.api.registry.GameRegistry;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.client.target.BlockBreakProgress.Status;
import dev.modvoxel.client.world.BlockVisuals;
import dev.modvoxel.client.world.ProceduralAtlas;
import dev.modvoxel.engine.world.World;
import dev.modvoxel.engine.world.WorldSettings;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TargetingTest {

    private static final ResourceLocation DIMENSION_ID = ResourceLocation.of("test", "target_dim");

    private GameRegistry registry;
    private Block air;
    private Block stone;
    private Block liquid;
    private Block barrier;
    private Block soft;
    private Block required;
    private Block stateful;
    private Item pickaxe;
    private Item axe;
    private World world;

    private enum SlabType {
        BOTTOM, TOP
    }

    @BeforeEach
    void setUp() {
        registry = new GameRegistry();
        SimpleEventBus events = new SimpleEventBus();
        air = new Block(BlockSettings.builder()
                .solid(false).fullCube(false).opaque(false).replaceable(true).breakable(false).build());
        stone = new Block(BlockSettings.builder().hardness(1.5f).build());
        liquid = new Block(BlockSettings.builder()
                .solid(false).fullCube(false).opaque(false).liquid(true).breakable(false).build());
        barrier = new Block(BlockSettings.builder().breakable(false).build());
        soft = new Block(BlockSettings.builder().hardness(0.0f).build());
        required = new Block(BlockSettings.builder().hardness(1.5f).requiredTool(ToolClass.PICKAXE).build());
        stateful = new Block(BlockSettings.builder().hardness(1.0f)
                .property(BlockProperty.bool("lit")).build());
        pickaxe = new Item(ItemSettings.builder().maxStackSize(1).maxDamage(10)
                .tool(new ToolSpec(ToolClass.PICKAXE, 4.0f)).build());
        axe = new Item(ItemSettings.builder().maxStackSize(1).maxDamage(10)
                .tool(new ToolSpec(ToolClass.AXE, 3.0f)).build());
        registerBlock("air", air);
        registerBlock("stone", stone);
        registerBlock("water", liquid);
        registerBlock("barrier", barrier);
        registerBlock("soft", soft);
        registerBlock("ore", required);
        registerBlock("stateful", stateful);
        registry.register(Registries.ITEM, ResourceLocation.of("test", "pickaxe"), pickaxe);
        registry.register(Registries.ITEM, ResourceLocation.of("test", "axe"), axe);
        registry.register(Registries.BIOME, ResourceLocation.of("test", "biome"),
                new Biome(BiomeSettings.builder()
                        .surfaceBlock(ResourceLocation.of("test", "stone"))
                        .subsurfaceBlock(ResourceLocation.of("test", "stone")).build()));
        registry.register(Registries.DIMENSION, DIMENSION_ID,
                new Dimension(DimensionSettings.builder()
                        .emptyBlock(ResourceLocation.of("test", "air"))
                        .baseBlock(ResourceLocation.of("test", "stone"))
                        .fluidBlock(ResourceLocation.of("test", "water"))
                        .defaultBiome(ResourceLocation.of("test", "biome"))
                        .minY(0).height(32).seaLevel(0).build()));
        registry.freeze();
        world = new World(new WorldSettings(DIMENSION_ID, 7L), registry, events,
                (generatedWorld, chunk) -> {
                });
    }

    private void registerBlock(String path, Block block) {
        registry.register(Registries.BLOCK, ResourceLocation.of("test", path), block);
    }

    @Test
    void raycastBreakDurationAndSelectionBoundsFollowBlockRules() {
        raycastFindsFirstTargetableBlockAndSkipsLiquidAndBarriers();
        breakDurationRespectsHardnessMinimumAndTools();
        selectionBoundsUseShapedVisualEnvelope();
    }

    @Test
    void raycastPassesThroughWaterToSupportBelowAndExposesLiquidPlacementCell() {
        world.setBlockState(1, 1, 2, liquid.defaultState());
        world.setBlockState(1, 0, 2, stone.defaultState());

        Targeting.RayHit hit = Targeting.raycast(
                world, new Vec3(1.5, 2.5, 2.5), new Vec3(0.0, -1.0, 0.0), 5.0f);

        assertEquals(new BlockPos(1, 0, 2), hit.block());
        assertEquals(new BlockPos(1, 1, 2), hit.adjacent());
        assertEquals(stone.defaultState(), hit.state());
    }

    @Test
    void progressCompletesResetsAndTracksHeldToolSpeed() {
        progressCompletesOnceAndResetsOnReleaseOrTargetChange();
        progressTracksHeldToolSpeedAndCountsCompletionOnce();
    }

    private void raycastFindsFirstTargetableBlockAndSkipsLiquidAndBarriers() {
        world.setBlockState(1, 1, 2, liquid.defaultState());
        world.setBlockState(2, 1, 2, stone.defaultState());
        world.setBlockState(4, 1, 2, barrier.defaultState());

        Targeting.RayHit hit = Targeting.raycast(
                world, new Vec3(0.5, 1.5, 2.5), new Vec3(1.0, 0.0, 0.0), 6.0f);
        assertEquals(new BlockPos(2, 1, 2), hit.block());
        assertEquals(new BlockPos(1, 1, 2), hit.adjacent());
        assertEquals(stone.defaultState(), hit.state());

        world.setBlockState(2, 1, 2, air.defaultState());
        Targeting.RayHit behindBarrier = Targeting.raycast(
                world, new Vec3(0.5, 1.5, 2.5), new Vec3(1.0, 0.0, 0.0), 6.0f);
        assertNull(behindBarrier, "barrier is non-breakable and non-replaceable");
        assertNull(Targeting.raycast(world, new Vec3(0.5, 1.5, 2.5), new Vec3(0.0, 1.0, 0.0), 3.0f));

        assertThrows(IllegalArgumentException.class,
                () -> Targeting.raycast(world, Vec3.ZERO, Vec3.ZERO, 3.0f));
        assertThrows(IllegalArgumentException.class,
                () -> Targeting.raycast(world, Vec3.ZERO, new Vec3(1, 0, 0), 0.0f));
    }

    private void breakDurationRespectsHardnessMinimumAndTools() {
        assertEquals(0.05f, Targeting.breakDurationSeconds(soft.defaultState(), ItemStack.EMPTY), 1.0e-6f);
        assertEquals(0.05f, Targeting.breakDurationSeconds(soft.defaultState(),
                ItemStack.of(pickaxe, 1)), 1.0e-6f);
        assertTrue(Float.isInfinite(
                Targeting.breakDurationSeconds(barrier.defaultState(), ItemStack.EMPTY)));

        assertEquals(2.25f, Targeting.breakDurationSeconds(stone.defaultState(), ItemStack.EMPTY), 1.0e-5f);
        assertEquals(0.5625f, Targeting.breakDurationSeconds(
                stone.defaultState(), ItemStack.of(pickaxe, 1)), 1.0e-5f);
        assertEquals(0.75f, Targeting.breakDurationSeconds(
                stone.defaultState(), ItemStack.of(axe, 1)), 1.0e-5f);

        assertEquals(7.875f, Targeting.breakDurationSeconds(
                required.defaultState(), ItemStack.EMPTY), 1.0e-5f);
        assertEquals(7.875f, Targeting.breakDurationSeconds(
                required.defaultState(), ItemStack.of(axe, 1)), 1.0e-5f);
        assertEquals(0.5625f, Targeting.breakDurationSeconds(
                required.defaultState(), ItemStack.of(pickaxe, 1)), 1.0e-5f);
    }

    private void progressCompletesOnceAndResetsOnReleaseOrTargetChange() {
        BlockBreakProgress progress = new BlockBreakProgress();
        Targeting.RayHit softHit = new Targeting.RayHit(new BlockPos(1, 1, 1), new BlockPos(0, 1, 1),
                soft.defaultState());
        assertEquals(Status.PROGRESSING, progress.update(0.04f, softHit, ItemStack.EMPTY));
        assertTrue(progress.isBreaking());
        assertEquals(0.8f, progress.progress(), 1.0e-4f);
        assertEquals(3, progress.crackStage());
        assertEquals(Status.COMPLETED, progress.update(0.02f, softHit, ItemStack.EMPTY));
        assertTrue(progress.isCompleted());
        assertEquals(1.0f, progress.progress(), 1.0e-6f);
        assertEquals(Status.IDLE, progress.update(0.1f, softHit, ItemStack.EMPTY));
        assertEquals(Status.IDLE, progress.update(0.1f, softHit, ItemStack.EMPTY));
        progress.reset();
        assertFalse(progress.isBreaking());
        assertFalse(progress.isCompleted());
        assertEquals(0.0f, progress.progress(), 1.0e-9f);

        BlockState dark = stateful.defaultState();
        BlockState lit = stateful.states().stream()
                .filter(state -> Boolean.TRUE.equals(state.values().get("lit"))).findFirst().orElseThrow();
        Targeting.RayHit first = new Targeting.RayHit(new BlockPos(1, 1, 1), new BlockPos(0, 1, 1), dark);
        Targeting.RayHit second = new Targeting.RayHit(new BlockPos(2, 1, 1), new BlockPos(0, 1, 1), dark);
        Targeting.RayHit sameBlockNewState = new Targeting.RayHit(new BlockPos(1, 1, 1), new BlockPos(0, 1, 1), lit);
        assertEquals(Status.PROGRESSING, progress.update(0.75f, first, ItemStack.EMPTY));
        assertEquals(0.5f, progress.progress(), 1.0e-5f);
        assertEquals(2, progress.crackStage());
        assertEquals(Status.PROGRESSING, progress.update(0.1f, second, ItemStack.EMPTY));
        assertEquals(0.1f / 1.5f, progress.progress(), 1.0e-4f);
        assertTrue(progress.targetPosition().equals(second.block()));
        progress.update(0.4f, sameBlockNewState, ItemStack.EMPTY);
        assertEquals(0.4f / 1.5f, progress.progress(), 1.0e-4f);
        assertEquals(Status.IDLE, progress.update(0.1f, null, ItemStack.EMPTY));
        assertEquals(0.0f, progress.progress(), 1.0e-9f);
        assertNull(progress.targetPosition());

        Targeting.RayHit nonBreakable = new Targeting.RayHit(
                new BlockPos(1, 1, 1), new BlockPos(0, 1, 1), barrier.defaultState());
        assertEquals(Status.IDLE, progress.update(1.0f, nonBreakable, ItemStack.EMPTY));
        assertThrows(IllegalArgumentException.class,
                () -> progress.update(-1.0f, softHit, ItemStack.EMPTY));
    }

    private void progressTracksHeldToolSpeedAndCountsCompletionOnce() {
        BlockBreakProgress progress = new BlockBreakProgress();
        Targeting.RayHit hit = new Targeting.RayHit(
                new BlockPos(1, 1, 1), new BlockPos(0, 1, 1), stone.defaultState());
        ItemStack pick = ItemStack.of(pickaxe, 1);
        int completions = 0;
        // 使用 4x 镐总共 1.0 秒足以获得 1.5 硬度（0.5625 秒），但空手则不够（2.25 秒）。
        for (int frame = 0; frame < 60; frame++) {
            Status status = progress.update(1.0f / 60.0f, hit, pick);
            if (status == Status.COMPLETED) {
                completions++;
            }
        }
        assertEquals(1, completions);
        assertEquals(1.0f, progress.progress(), 1.0e-6f);
        assertEquals(3, progress.crackStage());

        progress.reset();
        Targeting.RayHit requiredHit = new Targeting.RayHit(
                new BlockPos(1, 1, 1), new BlockPos(0, 1, 1), required.defaultState());
        assertEquals(Status.PROGRESSING, progress.update(1.0f, requiredHit, ItemStack.EMPTY));
        assertEquals(1.0f / 7.875f, progress.progress(), 1.0e-4f);
        progress.reset();
        assertEquals(Status.PROGRESSING, progress.update(0.25f, requiredHit, ItemStack.of(pickaxe, 1)));
        assertEquals(0.25f / 0.5625f, progress.progress(), 1.0e-4f);
        assertEquals(Status.PROGRESSING, progress.update(0.25f, requiredHit, ItemStack.of(pickaxe, 1)));
        assertEquals(Status.COMPLETED, progress.update(0.25f, requiredHit, ItemStack.of(pickaxe, 1)));
    }

    private void selectionBoundsUseShapedVisualEnvelope() {
        Block slab = new Block(BlockSettings.builder().fullCube(false).opaque(false)
                .property(BlockProperty.enumOf("type", SlabType.class, SlabType.BOTTOM)).build());
        GameRegistry shapeRegistry = new GameRegistry();
        shapeRegistry.register(Registries.BLOCK, ResourceLocation.of("test", "air"), air);
        shapeRegistry.register(Registries.BLOCK, ResourceLocation.of("test", "slab"), slab);
        ProceduralAtlas atlas = ProceduralAtlas.generate(shapeRegistry.registry(Registries.BLOCK));
        BlockVisuals visuals = new BlockVisuals(
                shapeRegistry.registry(Registries.BLOCK), atlas, ResourceLocation.of("test", "air"));
        BlockState top = slab.states().stream()
                .filter(state -> SlabType.TOP.equals(state.values().get("type"))).findFirst().orElseThrow();
        BlockVisuals.BlockBox bounds = Targeting.selectionBounds(visuals, top);
        assertEquals(0.5f, bounds.minY(), 1.0e-6f);
        assertEquals(1.0f, bounds.maxY(), 1.0e-6f);
        assertEquals(0.0f, bounds.minX(), 1.0e-6f);
        assertEquals(1.0f, bounds.maxX(), 1.0e-6f);
    }
}
