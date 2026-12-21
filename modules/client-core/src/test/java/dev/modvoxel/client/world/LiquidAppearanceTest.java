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
import dev.modvoxel.client.scene.EnvironmentState;
import dev.modvoxel.client.scene.LiquidViewState;
import dev.modvoxel.client.scene.UnderwaterState;
import dev.modvoxel.engine.world.World;
import dev.modvoxel.engine.world.WorldSettings;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 通用熔岩/模组-流体剖面、主动液体视图检测和每流体水下状态。 */
class LiquidAppearanceTest {

    private static final ResourceLocation WATER_ID = ResourceLocation.of("test", "water");
    private static final ResourceLocation LAVA_ID = ResourceLocation.of("test", "lava");
    private static final ResourceLocation ACID_ID = ResourceLocation.of("test", "acid");
    private static final ResourceLocation DIMENSION_ID = ResourceLocation.of("test", "starter");

    private World world;
    private BlockVisuals visuals;
    private LiquidAppearance waterAppearance;
    private LiquidAppearance lavaAppearance;
    private LiquidAppearance acidAppearance;

    @BeforeEach
    void setUp() {
        GameRegistry registry = new GameRegistry();
        BlockProperty<Integer> level = BlockProperty.integer("level", 1, 8, 8);
        BlockProperty<Boolean> falling = BlockProperty.bool("falling", false);
        Block air = new Block(BlockSettings.builder()
                .solid(false).fullCube(false).opaque(false).replaceable(true).breakable(false).build());
        Block stone = new Block(BlockSettings.builder().build());
        Block water = new Block(BlockSettings.builder()
                .solid(false).fullCube(false).opaque(false).liquid(true).breakable(false)
                .property(level).property(falling).build());
        Block lava = new Block(BlockSettings.builder()
                .solid(false).fullCube(false).opaque(false).liquid(true).breakable(false)
                .lightEmission(15).property(level).property(falling).build());
        Block acid = new Block(BlockSettings.builder()
                .solid(false).fullCube(false).opaque(false).liquid(true).breakable(false)
                .property(level).property(falling).build());
        registry.register(Registries.BLOCK, ResourceLocation.of("test", "air"), air);
        registry.register(Registries.BLOCK, ResourceLocation.of("test", "stone"), stone);
        registry.register(Registries.BLOCK, WATER_ID, water);
        registry.register(Registries.BLOCK, LAVA_ID, lava);
        registry.register(Registries.BLOCK, ACID_ID, acid);

        Fluid waterFluid = new Fluid(WATER_ID, FluidSettings.builder()
                .fogColor(0x1F4F9A).fogDensity(0.15).tint(0x3F76E4).translucent(true)
                .lightEmission(0).build());
        Fluid lavaFluid = new Fluid(LAVA_ID, FluidSettings.builder()
                .fogColor(0xD45A12).fogDensity(0.55).tint(0xD45A12).translucent(false)
                .lightEmission(15).build());
        Fluid acidFluid = new Fluid(ACID_ID, FluidSettings.builder()
                .fogColor(0x223311).fogDensity(0.25).tint(0x44DD22).translucent(true)
                .lightEmission(0).build());
        registry.register(Registries.FLUID, WATER_ID, waterFluid);
        registry.register(Registries.FLUID, LAVA_ID, lavaFluid);
        registry.register(Registries.FLUID, ACID_ID, acidFluid);

        ResourceLocation biomeId = ResourceLocation.of("test", "biome");
        ResourceLocation stoneId = ResourceLocation.of("test", "stone");
        registry.register(Registries.BIOME, biomeId, new Biome(BiomeSettings.builder()
                .surfaceBlock(stoneId).subsurfaceBlock(stoneId).build()));
        registry.register(Registries.DIMENSION, DIMENSION_ID, new Dimension(DimensionSettings.builder()
                .emptyBlock(ResourceLocation.of("test", "air"))
                .baseBlock(stoneId)
                .fluidBlock(WATER_ID)
                .defaultBiome(biomeId)
                .minY(0).height(32).seaLevel(0).build()));
        registry.freeze();

        world = new World(new WorldSettings(DIMENSION_ID, 42L), registry, new SimpleEventBus(),
                (unusedWorld, chunk) -> {
                });
        BlockState waterState = water.defaultState();
        BlockState lavaState = lava.defaultState();
        BlockState acidState = acid.defaultState();
        world.setBlockState(5, 10, 5, waterState);
        world.setBlockState(7, 10, 7, lavaState);
        world.setBlockState(9, 10, 9, acidState);

        ProceduralAtlas atlas = ProceduralAtlas.generate(
                registry.registry(Registries.BLOCK), registry.registry(Registries.FLUID),
                registry.registry(Registries.ENTITY_TYPE), registry.registry(Registries.ITEM));
        visuals = new BlockVisuals(registry.registry(Registries.BLOCK),
                registry.registry(Registries.FLUID), atlas, ResourceLocation.of("test", "air"));
        waterAppearance = LiquidState.viewAt(world, visuals, new Vec3(5.5, 10.62, 5.5)).appearance();
        lavaAppearance = LiquidState.viewAt(world, visuals, new Vec3(7.5, 10.62, 7.5)).appearance();
        acidAppearance = LiquidState.viewAt(world, visuals, new Vec3(9.5, 10.62, 9.5)).appearance();
    }

    @Test
    void fluidMetadataDrivesAppearanceActiveViewUnderwaterStateAndTintResolution() {
        fluidMetadataDrivesPaletteOpacityAndFogWhileKeepingMaterialKinds();
        activeLiquidViewDetectsFluidAtEyeAndSmoothSubmersionDepth();
        underwaterStateUsesPerFluidFogTintAndSmoothStrength();
        fluidTintAndLightEmissionCanBeResolvedFromRegisteredFluids();
    }

    private void fluidMetadataDrivesPaletteOpacityAndFogWhileKeepingMaterialKinds() {
        assertEquals(LiquidAppearance.Kind.WATER, waterAppearance.kind());
        assertEquals(0.62f, waterAppearance.alpha(), 1.0e-6f);
        assertFalse(waterAppearance.opaque());
        assertEquals(0.0f, waterAppearance.emission(), 1.0e-6f);
        assertEquals(LiquidAppearance.Kind.LAVA, lavaAppearance.kind());
        assertEquals(1.0f, lavaAppearance.alpha(), 1.0e-6f);
        assertTrue(lavaAppearance.opaque());
        assertEquals(1.0f, lavaAppearance.emission(), 1.0e-6f);
        assertEquals(255, lavaAppearance.textureAlpha());
        assertEquals(LiquidAppearance.Kind.CUSTOM, acidAppearance.kind());
        assertEquals(ACID_ID, acidAppearance.groupId());
        assertEquals(0x44DD22, acidAppearance.midColor(), "custom fluid palette follows FluidSettings.tint");
        assertFalse(acidAppearance.opaque());
        assertEquals(0.0f, acidAppearance.emission(), 1.0e-6f);
        // FluidSettings.fogDensity 越高，雾气范围越浓，色调越浓。
        assertTrue(lavaAppearance.fogEndFraction() < waterAppearance.fogEndFraction());
        assertTrue(lavaAppearance.tintAlpha() > waterAppearance.tintAlpha());
        assertTrue(lavaAppearance.fogRed() > lavaAppearance.fogBlue() * 3.0f);
        assertTrue(waterAppearance.fogBlue() > waterAppearance.fogRed() * 2.0f);
    }

    private void activeLiquidViewDetectsFluidAtEyeAndSmoothSubmersionDepth() {
        LiquidViewState water = LiquidState.viewAt(world, visuals, new Vec3(5.5, 10.62, 5.5));
        assertTrue(water.submerged());
        assertEquals(WATER_ID, water.liquidId());
        assertEquals(LiquidAppearance.Kind.WATER, water.appearance().kind());
        assertEquals(1.0f, water.strength(), 1.0e-6f);

        LiquidViewState lava = LiquidState.viewAt(world, visuals, new Vec3(7.5, 10.62, 7.5));
        assertTrue(lava.submerged());
        assertEquals(LAVA_ID, lava.liquidId());
        assertEquals(LiquidAppearance.Kind.LAVA, lava.appearance().kind());
        assertEquals(1.0f, lava.strength(), 1.0e-6f);

        // 表面位于 y = 10 + 8/9。Eye 位于表面下方时按距离给出部分平滑强度。
        float surfaceY = 10.0f + 8.0f / 9.0f;
        LiquidViewState partial = LiquidState.viewAt(world, visuals, new Vec3(5.5, 10.82, 5.5));
        assertTrue(partial.submerged());
        assertEquals((surfaceY - 10.82f) / LiquidViewState.SURFACE_BLEND_DEPTH,
                partial.strength(), 1.0e-4f);
        LiquidViewState above = LiquidState.viewAt(world, visuals, new Vec3(5.5, 10.90, 5.5));
        assertTrue(!above.submerged());
        assertEquals(LiquidViewState.NONE, above);
        assertEquals(LiquidViewState.NONE, LiquidState.viewAt(world, visuals, new Vec3(1.5, 10.5, 1.5)));
    }

    private void underwaterStateUsesPerFluidFogTintAndSmoothStrength() {
        UnderwaterState water = UnderwaterState.of(EnvironmentState.DAY,
                LiquidViewState.submerged(waterAppearance));
        UnderwaterState lava = UnderwaterState.of(EnvironmentState.DAY,
                LiquidViewState.submerged(lavaAppearance));
        assertTrue(water.underwater() && water.hideSky());
        assertTrue(lava.underwater() && lava.hideSky());
        assertTrue(water.fogColor().blue() > water.fogColor().red() * 2.0f);
        assertTrue(lava.fogColor().red() > lava.fogColor().blue() * 2.0f);
        assertTrue(lava.fogEndFraction() < water.fogEndFraction(), "lava fog is denser");
        assertTrue(lava.tintAlpha() > water.tintAlpha());
        assertTrue(lava.hudTintColor().red() > lava.hudTintColor().blue() * 2.0f,
                "HUD tint derives from active fluid, not hardcoded water blue");
        assertTrue(water.hudTintColor().blue() > water.hudTintColor().red() * 2.0f);
        assertTrue(lava.hudEdgeColor().red() < lava.hudTintColor().red());
        UnderwaterState nightLava = UnderwaterState.of(EnvironmentState.NIGHT,
                LiquidViewState.submerged(lavaAppearance));
        assertTrue(nightLava.fogColor().red() > 0.3f, "hot liquid fog stays bright at night");

        UnderwaterState half = UnderwaterState.of(EnvironmentState.DAY,
                LiquidViewState.submerged(waterAppearance, 0.5f));
        assertEquals(0.5f, half.strength(), 1.0e-6f);
        assertTrue(half.fogEndFraction() > water.fogEndFraction());
        assertTrue(half.fogEndFraction() < UnderwaterState.NONE.fogEndFraction());
        assertEquals(water.tintAlpha() * 0.5f, half.tintAlpha(), 1.0e-6f);
        assertTrue(half.ambientScale() < 1.0f && half.ambientScale() > water.ambientScale());
        assertEquals(LiquidViewState.NONE, LiquidViewState.submerged(waterAppearance, 0.0f));
        assertThrows(IllegalArgumentException.class,
                () -> new LiquidViewState(false, null, null, 0.2f));
        assertThrows(IllegalArgumentException.class,
                () -> new LiquidViewState(true, WATER_ID, waterAppearance, 2.0f));
    }

    private void fluidTintAndLightEmissionCanBeResolvedFromRegisteredFluids() {
        gameRegistryCheck();
        GameRegistry registry = new GameRegistry();
        Block block = new Block(BlockSettings.builder()
                .solid(false).fullCube(false).opaque(false).liquid(true).build());
        ResourceLocation hotId = ResourceLocation.of("test", "molten_goo");
        registry.register(Registries.BLOCK, hotId, block);
        Fluid fluid = new Fluid(hotId, FluidSettings.builder()
                .fogColor(0xAA3300).fogDensity(0.8).tint(0xCC5500)
                .translucent(false).lightEmission(12).build());
        registry.register(Registries.FLUID, hotId, fluid);
        LiquidAppearance resolved = LiquidAppearance.forBlock(
                block, LiquidAppearance.findFluid(registry.registry(Registries.FLUID), hotId), hotId);
        assertTrue(resolved.hot());
        assertEquals(LiquidAppearance.Kind.LAVA, resolved.kind());
        assertTrue(resolved.opaque());
        assertEquals(1.0f, resolved.alpha(), 1.0e-6f);
        assertEquals(1.0f, resolved.emission(), 1.0e-6f, "hot lava stays fullbright");
        assertNull(LiquidAppearance.findFluid(registry.registry(Registries.FLUID), WATER_ID));
    }

    private static void gameRegistryCheck() {
        assertNull(LiquidAppearance.findFluid(null, WATER_ID));
        assertEquals(LiquidAppearance.Kind.CUSTOM, LiquidAppearance.forBlockId(ACID_ID).kind());
        assertEquals(LiquidAppearance.Kind.LAVA, LiquidAppearance.forBlockId(LAVA_ID).kind());
        assertEquals(1.0f, LiquidAppearance.forBlockId(LAVA_ID).emission(), 1.0e-6f);
    }
}
