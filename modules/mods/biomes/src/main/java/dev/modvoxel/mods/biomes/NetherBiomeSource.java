package dev.modvoxel.mods.biomes;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Biome;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.engine.world.World;
import dev.modvoxel.engine.worldgen.BiomeSource;
import dev.modvoxel.mods.kit.ContentIds;

/** 下界荒地/灵魂沙峡谷/玄武岩三角洲/绯红森林/诡异森林的确定性空间分布。 */
final class NetherBiomeSource implements BiomeSource {

    private static final ResourceLocation WASTES = id("nether_wastes");
    private static final ResourceLocation SOUL_VALLEY = id("soul_sand_valley");
    private static final ResourceLocation BASALT_DELTAS = id("basalt_deltas");
    private static final ResourceLocation CRIMSON = id("crimson_forest");
    private static final ResourceLocation WARPED = id("warped_forest");

    private static ResourceLocation id(String path) {
        return ResourceLocation.of(ContentIds.BIOMES, path);
    }

    @Override
    public Biome biomeAt(World world, int worldX, int worldZ) {
        long seed = world.seed();
        double region = valueNoise(seed ^ 0x6A0B1E5A9L, worldX / 96.0, worldZ / 96.0);
        double detail = valueNoise(seed ^ 0x1B873593A2L, worldX / 37.0, worldZ / 37.0);
        ResourceLocation chosen;
        if (region > 0.34) {
            chosen = SOUL_VALLEY;
        } else if (region < -0.34) {
            chosen = BASALT_DELTAS;
        } else if (detail > 0.30) {
            chosen = CRIMSON;
        } else if (detail < -0.30) {
            chosen = WARPED;
        } else {
            chosen = WASTES;
        }
        return world.registries().registry(Registries.BIOME).get(chosen).orElseGet(world::defaultBiome);
    }

    private static double valueNoise(long seed, double x, double z) {
        int cellX = (int) Math.floor(x);
        int cellZ = (int) Math.floor(z);
        double fx = x - cellX;
        double fz = z - cellZ;
        double u = fx * fx * (3.0 - 2.0 * fx);
        double v = fz * fz * (3.0 - 2.0 * fz);
        double a = hash(seed, cellX, cellZ);
        double b = hash(seed, cellX + 1, cellZ);
        double c = hash(seed, cellX, cellZ + 1);
        double d = hash(seed, cellX + 1, cellZ + 1);
        double top = a + (b - a) * u;
        double bottom = c + (d - c) * u;
        return (top + (bottom - top) * v) * 2.0 - 1.0;
    }

    private static double hash(long seed, int x, int z) {
        long mixed = dev.modvoxel.engine.math.DeterministicRandom.mix(
                seed ^ ((long) x * 0x9E3779B97F4A7C15L) ^ ((long) z * 0xC2B2AE3D27D4EB4FL));
        return (mixed >>> 11) * 0x1.0p-53;
    }
}
