package dev.modvoxel.mods.base;

import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.Dimension;
import dev.modvoxel.api.content.DimensionSettings;
import dev.modvoxel.api.content.Fluid;
import dev.modvoxel.api.content.FluidSettings;
import dev.modvoxel.api.mod.ModContext;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.RegistryAccess;
import dev.modvoxel.api.registry.RegistryKey;
import dev.modvoxel.engine.fluid.FluidSimulation;
import dev.modvoxel.engine.worldgen.BiomeSource;

/** 水/熔岩流体定义，流体模拟/交互，入门生物群系来源和尺寸。 */
final class BaseFluidContent {

    private static final String NS = BaseMod.NAMESPACE;

    private BaseFluidContent() {
    }

    static void register(ModContext context) {
        RegistryAccess registries = context.registries();
        Block waterBlock = registries.registry(Registries.BLOCK).getOrThrow(id("water"));
        Block lavaBlock = registries.registry(Registries.BLOCK).getOrThrow(id("lava"));

        Fluid waterFluid = new Fluid(id("water"), FluidSettings.builder()
                .flowDistance(7).tickDelay(5).lightEmission(0)
                .fogColor(0x1F4F9A).fogDensity(0.15).tint(0x3F76E4).translucent(true)
                .density(1.0).viscosity(1.0).drag(0.8).buoyancy(0.01).gravityFactor(0.25)
                .swimSpeed(0.55).swimUpAcceleration(0.12).swimDownAcceleration(0.08)
                .damagePerSecond(0.0).damageIntervalTicks(20)
                .drowns(true).airDrainPerTick(1).extinguishesFire(true).ignites(false)
                .infiniteSource(true).pushesEntities(true)
                .levelPropertyName(BaseMod.WATER_LEVEL_PROPERTY)
                .fallingPropertyName(BaseMod.WATER_FALLING_PROPERTY)
                .sourceLevel(8).build());
        Fluid lavaFluid = new Fluid(id("lava"), FluidSettings.builder()
                .flowDistance(3).tickDelay(30).lightEmission(15)
                .fogColor(0xD45A12).fogDensity(0.55).tint(0xD45A12).translucent(false)
                .density(2.5).viscosity(3.0).drag(0.5).buoyancy(0.002).gravityFactor(0.5)
                .swimSpeed(0.25).swimUpAcceleration(0.02).swimDownAcceleration(0.02)
                .damagePerSecond(4.0).damageIntervalTicks(20)
                .drowns(false).airDrainPerTick(0).extinguishesFire(false).ignites(true)
                .infiniteSource(false).pushesEntities(false)
                .levelPropertyName(BaseMod.LAVA_LEVEL_PROPERTY)
                .fallingPropertyName(BaseMod.LAVA_FALLING_PROPERTY)
                .sourceLevel(8).build());
        RegistryKey<Fluid> waterFluidKey = registries.register(Registries.FLUID, id("water"), waterFluid);
        RegistryKey<Fluid> lavaFluidKey = registries.register(Registries.FLUID, id("lava"), lavaFluid);
        registries.tags().bind(BaseMod.WATER_FLUID_TAG, waterFluidKey);
        registries.tags().bind(BaseMod.LAVA_FLUID_TAG, lavaFluidKey);
        FluidSimulation.register(context, waterBlock, waterFluid);
        FluidSimulation.register(context, lavaBlock, lavaFluid);
        FluidInteractions.registerEvents(context, waterBlock, lavaBlock,
                registries.registry(Registries.BLOCK).getOrThrow(id("stone")),
                registries.registry(Registries.BLOCK).getOrThrow(id("cobblestone")),
                registries.registry(Registries.BLOCK).getOrThrow(id("obsidian")));
        registries.register(BiomeSource.REGISTRY_TYPE, id("starter"), new ClimateBiomeSource());
        registries.register(Registries.DIMENSION, id("starter"), new Dimension(DimensionSettings.builder()
                .emptyBlock(id("air"))
                .baseBlock(id("stone"))
                .fluidBlock(id("water"))
                .defaultBiome(id("meadow"))
                .minY(-64)
                .height(384)
                .seaLevel(62)
                .build()));
    }

    private static dev.modvoxel.api.ResourceLocation id(String path) {
        return dev.modvoxel.api.ResourceLocation.of(NS, path);
    }
}
