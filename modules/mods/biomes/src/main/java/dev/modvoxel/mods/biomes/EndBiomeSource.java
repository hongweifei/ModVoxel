package dev.modvoxel.mods.biomes;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Biome;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.engine.world.World;
import dev.modvoxel.engine.worldgen.BiomeSource;
import dev.modvoxel.mods.kit.ContentIds;

/** 末地主岛与外围岛屿群系的确定性空间分布。 */
final class EndBiomeSource implements BiomeSource {

    private static final ResourceLocation THE_END = id("the_end");
    private static final ResourceLocation HIGHLANDS = id("end_highlands");
    private static final ResourceLocation MIDLANDS = id("end_midlands");
    private static final ResourceLocation BARRENS = id("end_barrens");
    private static final ResourceLocation SMALL_ISLANDS = id("small_end_islands");

    private static ResourceLocation id(String path) {
        return ResourceLocation.of(ContentIds.BIOMES, path);
    }

    @Override
    public Biome biomeAt(World world, int worldX, int worldZ) {
        double radius = Math.hypot(worldX, worldZ);
        if (radius <= 118.0) {
            return resolve(world, THE_END);
        }
        long seed = world.seed();
        double large = valueNoise(seed ^ 0x5EED_0E9D_1A2BL, worldX / 112.0, worldZ / 112.0);
        double small = valueNoise(seed ^ 0x3B9A_C8F1_22L, worldX / 43.0, worldZ / 43.0);
        ResourceLocation chosen;
        if (large > 0.28) {
            chosen = HIGHLANDS;
        } else if (large > 0.05) {
            chosen = MIDLANDS;
        } else if (small > 0.22) {
            chosen = SMALL_ISLANDS;
        } else {
            chosen = BARRENS;
        }
        return resolve(world, chosen);
    }

    private static Biome resolve(World world, ResourceLocation id) {
        return world.registries().registry(Registries.BIOME).get(id).orElseGet(world::defaultBiome);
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
