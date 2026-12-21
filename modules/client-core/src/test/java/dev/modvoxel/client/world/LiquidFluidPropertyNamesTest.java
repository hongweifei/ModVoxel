package dev.modvoxel.client.world;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Biome;
import dev.modvoxel.api.content.BiomeSettings;
import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.BlockProperty;
import dev.modvoxel.api.content.BlockSettings;
import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.content.Dimension;
import dev.modvoxel.api.content.DimensionSettings;
import dev.modvoxel.api.content.Fluid;
import dev.modvoxel.api.content.FluidSettings;
import dev.modvoxel.api.event.SimpleEventBus;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.api.registry.GameRegistry;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.client.scene.LiquidViewState;
import dev.modvoxel.engine.world.World;
import dev.modvoxel.engine.world.WorldSettings;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** FluidSettings 可以重命名水平/下降属性；渲染必须遵循相同的名称。 */
class LiquidFluidPropertyNamesTest {

    @Test
    void fluidDeclaredLevelAndFallingPropertyNamesDriveShapesTableAndView() {
        GameRegistry registry = new GameRegistry();
        BlockProperty<Integer> level = BlockProperty.integer("fluid_level", 1, 8, 8);
        BlockProperty<Boolean> falling = BlockProperty.bool("fluid_falling", false);
        ResourceLocation airId = ResourceLocation.of("test", "air");
        ResourceLocation stoneId = ResourceLocation.of("test", "stone");
        ResourceLocation gooId = ResourceLocation.of("test", "goo");
        ResourceLocation biomeId = ResourceLocation.of("test", "biome");
        ResourceLocation dimensionId = ResourceLocation.of("test", "starter");

        Block air = new Block(BlockSettings.builder()
                .solid(false).fullCube(false).opaque(false).replaceable(true).breakable(false).build());
        Block stone = new Block(BlockSettings.builder().build());
        Block goo = new Block(BlockSettings.builder()
                .solid(false).fullCube(false).opaque(false).liquid(true).breakable(false)
                .property(level).property(falling).build());
        registry.register(Registries.BLOCK, airId, air);
        registry.register(Registries.BLOCK, stoneId, stone);
        registry.register(Registries.BLOCK, gooId, goo);
        Fluid fluid = new Fluid(gooId, FluidSettings.builder()
                .fogColor(0x223344).fogDensity(0.3).tint(0x33AA55).translucent(true)
                .lightEmission(0)
                .levelPropertyName("fluid_level").fallingPropertyName("fluid_falling")
                .sourceLevel(8).build());
        registry.register(Registries.FLUID, gooId, fluid);
        registry.register(Registries.BIOME, biomeId, new Biome(BiomeSettings.builder()
                .surfaceBlock(stoneId).subsurfaceBlock(stoneId).build()));
        registry.register(Registries.DIMENSION, dimensionId, new Dimension(DimensionSettings.builder()
                .emptyBlock(airId).baseBlock(stoneId).fluidBlock(gooId)
                .defaultBiome(biomeId).minY(0).height(32).seaLevel(0).build()));
        registry.freeze();

        BlockState fallingState = goo.defaultState();
        BlockState level4 = null;
        for (BlockState candidate : goo.states()) {
            if (LiquidState.level(candidate, "fluid_level") == 4
                    && !LiquidState.falling(candidate, "fluid_falling")) {
                level4 = candidate;
            }
            if (LiquidState.falling(candidate, "fluid_falling")) {
                fallingState = candidate;
            }
        }
        assertTrue(level4 != null, "expected a level-4 non-falling state");
        assertEquals(4.0f / 9.0f, LiquidState.surfaceHeight(level4, "fluid_level", "fluid_falling"), 1.0e-6f);
        assertEquals(1.0f, LiquidState.surfaceHeight(fallingState, "fluid_level", "fluid_falling"), 1.0e-6f);

        World world = new World(new WorldSettings(dimensionId, 42L), registry, new SimpleEventBus(),
                (unusedWorld, chunk) -> {
                });
        world.setBlockState(5, 10, 5, level4);

        ProceduralAtlas atlas = ProceduralAtlas.generate(
                registry.registry(Registries.BLOCK), registry.registry(Registries.FLUID),
                registry.registry(Registries.ENTITY_TYPE), registry.registry(Registries.ITEM));
        BlockVisuals visuals = new BlockVisuals(registry.registry(Registries.BLOCK),
                registry.registry(Registries.FLUID), atlas, airId);
        assertEquals(4.0f / 9.0f, visuals.shape(level4).boxes().get(0).box().maxY(), 1.0e-6f,
                "liquid visual box height follows the fluid's level property");
        assertEquals(1.0f, visuals.shape(fallingState).boxes().get(0).box().maxY(), 1.0e-6f,
                "falling liquid visual box fills the cell height");

        ChunkVisualTable table = new ChunkVisualTable(registry.registry(Registries.BLOCK),
                registry.registry(Registries.FLUID), visuals, atlas);
        ChunkVisualTable.Entry entry = table.entry(table.idOf(level4));
        assertEquals(4, entry.liquidLevel);
        assertEquals(4.0f / 9.0f, entry.liquidHeight, 1.0e-6f);
        ChunkVisualTable.Entry fallingEntry = table.entry(table.idOf(fallingState));
        assertTrue(fallingEntry.falling);
        assertEquals(1.0f, fallingEntry.liquidHeight, 1.0e-6f);
        assertEquals((float) world.fluidAt(5, 10, 5).orElseThrow().surfaceHeight(),
                entry.liquidHeight, 1.0e-6f,
                "mesh-visible liquid height must match the engine FluidState surface height");

        LiquidViewState inside = LiquidState.viewAt(world, visuals, new Vec3(5.5, 10.20, 5.5));
        assertTrue(inside.submerged());
        assertEquals(gooId, inside.liquidId());
        assertEquals(LiquidAppearance.Kind.CUSTOM, inside.appearance().kind());
        assertFalse(LiquidState.viewAt(world, visuals, new Vec3(5.5, 10.46, 5.5)).submerged(),
                "eye above the level-4 surface (10.4444) must not be submerged by a default-height assumption");
    }

    @Test
    void customSourceLevelDrivesShapeTableAndViewHeights() {
        GameRegistry registry = new GameRegistry();
        BlockProperty<Integer> level = BlockProperty.integer("level", 1, 4, 4);
        BlockProperty<Boolean> falling = BlockProperty.bool("falling", false);
        ResourceLocation airId = ResourceLocation.of("test", "air");
        ResourceLocation stoneId = ResourceLocation.of("test", "stone");
        ResourceLocation waterId = ResourceLocation.of("test", "shallow_water");
        ResourceLocation biomeId = ResourceLocation.of("test", "biome");
        ResourceLocation dimensionId = ResourceLocation.of("test", "starter");
        Block air = new Block(BlockSettings.builder()
                .solid(false).fullCube(false).opaque(false).replaceable(true).breakable(false).build());
        Block stone = new Block(BlockSettings.builder().build());
        Block water = new Block(BlockSettings.builder()
                .solid(false).fullCube(false).opaque(false).liquid(true).breakable(false)
                .property(level).property(falling).build());
        registry.register(Registries.BLOCK, airId, air);
        registry.register(Registries.BLOCK, stoneId, stone);
        registry.register(Registries.BLOCK, waterId, water);
        Fluid fluid = new Fluid(waterId, FluidSettings.builder()
                .fogColor(0x224466).fogDensity(0.2).tint(0x3366AA).translucent(true)
                .sourceLevel(4).build());
        registry.register(Registries.FLUID, waterId, fluid);
        registry.register(Registries.BIOME, biomeId, new Biome(BiomeSettings.builder()
                .surfaceBlock(stoneId).subsurfaceBlock(stoneId).build()));
        registry.register(Registries.DIMENSION, dimensionId, new Dimension(DimensionSettings.builder()
                .emptyBlock(airId).baseBlock(stoneId).fluidBlock(waterId)
                .defaultBiome(biomeId).minY(0).height(32).seaLevel(0).build()));
        registry.freeze();

        BlockState level2 = water.defaultState()
                .with(level, 2).with(falling, false);
        World world = new World(new WorldSettings(dimensionId, 42L), registry, new SimpleEventBus(),
                (unusedWorld, chunk) -> {
                });
        world.setBlockState(5, 10, 5, level2);
        assertEquals(2.0 / 5.0, world.fluidAt(5, 10, 5).orElseThrow().surfaceHeight(), 1.0e-9,
                "engine surface height uses level / (sourceLevel + 1)");

        ProceduralAtlas atlas = ProceduralAtlas.generate(
                registry.registry(Registries.BLOCK), registry.registry(Registries.FLUID),
                registry.registry(Registries.ENTITY_TYPE), registry.registry(Registries.ITEM));
        BlockVisuals visuals = new BlockVisuals(registry.registry(Registries.BLOCK),
                registry.registry(Registries.FLUID), atlas, airId);
        assertEquals(2.0f / 5.0f, visuals.shape(level2).boxes().get(0).box().maxY(), 1.0e-6f);
        ChunkVisualTable resolved = new ChunkVisualTable(
                registry.registry(Registries.BLOCK), registry.registry(Registries.FLUID),
                visuals, atlas, world::fluidStateOrNull);
        ChunkVisualTable.Entry entry = resolved.entry(resolved.idOf(level2));
        assertEquals(2, entry.liquidLevel);
        assertEquals(2.0f / 5.0f, entry.liquidHeight, 1.0e-6f);
        assertTrue(LiquidState.viewAt(world, visuals, new Vec3(5.5, 10.35, 5.5)).submerged());
        assertFalse(LiquidState.viewAt(world, visuals, new Vec3(5.5, 10.45, 5.5)).submerged());
    }
}
