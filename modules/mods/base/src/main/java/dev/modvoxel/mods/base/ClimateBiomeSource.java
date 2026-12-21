package dev.modvoxel.mods.base;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Biome;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.api.registry.RegistryAccess;
import dev.modvoxel.engine.math.DeterministicRandom;
import dev.modvoxel.engine.world.World;
import dev.modvoxel.engine.worldgen.BiomeSource;
import dev.modvoxel.mods.kit.ContentIds;

/**
 * 起始维度的确定性多噪声生物群系源。温度、湿度和大陆性场是从世界种子和柱坐标导出的平滑值噪声函数，因此选择与区块请求顺序无关。源在官方路径主世界生物群系中进行选择，同时保留基地模组注册的自定义 {@code cold_peaks} 和 {@code ice_caves}生物群系。
 *
 * <p>生物群系标识符是预先计算的常量，解析的 {@link Biome} 实例按注册表进行缓存。在每个工作线程上，最后一个 16x16 区块选择的生物群系会被缓存，因此共享一个区块的表面、装饰和特征阶段不会重复气候噪声或注册表查找。缓存由注册表、种子和区块坐标键入，并且不会更改选择结果。</p>
 */
public final class ClimateBiomeSource implements BiomeSource {

    public static final ResourceLocation PLAINS = ResourceLocation.of(ContentIds.BASE, "plains");
    public static final ResourceLocation FOREST = ResourceLocation.of(ContentIds.BASE, "forest");
    public static final ResourceLocation TAIGA = ResourceLocation.of(ContentIds.BASE, "taiga");
    public static final ResourceLocation COLD_PEAKS = ResourceLocation.of(ContentIds.DEEP_FREEZE, "cold_peaks");
    public static final ResourceLocation ICE_CAVES = ResourceLocation.of(ContentIds.DEEP_FREEZE, "ice_caves");

    private static final long TEMPERATURE_SEED = 0x54E3A17B2C4D6E8FL;
    private static final long HUMIDITY_SEED = 0xA9C3D5E71F4B2C60L;
    private static final long CONTINENTAL_SEED = 0x3C6EF372FE94F82BL;

    private final ThreadLocal<ChunkBiomeCache> chunkCache = ThreadLocal.withInitial(ChunkBiomeCache::new);
    private volatile BiomeTable biomeTable;

    public ClimateBiomeSource() {
    }

    /** 世界列的确定性温度为 {@code [-1, 1]}。 */
    public static double temperature(long worldSeed, int worldX, int worldZ) {
        double large = valueNoise(worldSeed ^ TEMPERATURE_SEED, worldX / 100.0, worldZ / 100.0);
        double detail = valueNoise(worldSeed ^ TEMPERATURE_SEED ^ 0x1F123BB5L, worldX / 32.0, worldZ / 32.0);
        return (large * 2.0 - 1.0) * 0.6 + (detail * 2.0 - 1.0) * 0.4;
    }

    /** 世界色谱柱的确定湿度为 {@code [0, 1]}。 */
    public static double humidity(long worldSeed, int worldX, int worldZ) {
        double large = valueNoise(worldSeed ^ HUMIDITY_SEED, worldX / 120.0, worldZ / 120.0);
        double detail = valueNoise(worldSeed ^ HUMIDITY_SEED ^ 0x6C8E9CF5L, worldX / 36.0, worldZ / 36.0);
        double combined = large * 0.6 + detail * 0.4;
        double contrasted = (combined - 0.5) * 2.0 + 0.5;
        return Math.max(0.0, Math.min(1.0, contrasted));
    }

    /** 世界列的 {@code [-1, 1]} 中的确定性大陆性场。 */
    public static double continentalness(long worldSeed, int worldX, int worldZ) {
        double large = valueNoise(worldSeed ^ CONTINENTAL_SEED, worldX / 180.0, worldZ / 180.0);
        double detail = valueNoise(worldSeed ^ CONTINENTAL_SEED ^ 0x517CC1B7L, worldX / 60.0, worldZ / 60.0);
        return (large * 2.0 - 1.0) * 0.65 + (detail * 2.0 - 1.0) * 0.35;
    }

    /** 返回为给定世界列选择的预先计算的标识符。 */
    public static ResourceLocation biomeIdAt(long worldSeed, int worldX, int worldZ) {
        return biomeKindAt(worldSeed, worldX, worldZ).id;
    }

    @Override
    public Biome biomeAt(World world, int worldX, int worldZ) {
        BiomeTable table = biomeTable;
        RegistryAccess registries = world.registries();
        if (table == null || table.registries != registries) {
            table = biomeTableFor(registries);
        }
        long seed = world.seed();
        int chunkX = worldX >> 4;
        int chunkZ = worldZ >> 4;
        ChunkBiomeCache cache = chunkCache.get();
        if (cache.table != table || cache.seed != seed || cache.chunkX != chunkX || cache.chunkZ != chunkZ) {
            cache.fill(table, seed, chunkX, chunkZ);
        }
        return cache.biomes[((worldX & 15) << 4) | (worldZ & 15)];
    }

    private BiomeTable biomeTableFor(RegistryAccess registries) {
        BiomeTable table = biomeTable;
        if (table != null && table.registries == registries) {
            return table;
        }
        synchronized (this) {
            table = biomeTable;
            if (table == null || table.registries != registries) {
                table = new BiomeTable(registries);
                biomeTable = table;
            }
            return table;
        }
    }

    private static BiomeKind biomeKindAt(long worldSeed, int worldX, int worldZ) {
        double temp = temperature(worldSeed, worldX, worldZ);
        double humidity = humidity(worldSeed, worldX, worldZ);
        double continent = continentalness(worldSeed, worldX, worldZ);
        if (temp < -0.75) {
            if (continent > 0.25) {
                return BiomeKind.FROZEN_PEAKS;
            }
            if (continent > -0.10) {
                return BiomeKind.JAGGED_PEAKS;
            }
            return BiomeKind.SNOWY_SLOPES;
        }
        if (temp < -0.35) {
            if (continent > 0.45) {
                return BiomeKind.SNOWY_TAIGA;
            }
            if (continent > 0.15) {
                return BiomeKind.SNOWY_PLAINS;
            }
            if (continent < -0.45) {
                return BiomeKind.FROZEN_OCEAN;
            }
            if (humidity > 0.68) {
                return BiomeKind.GROVE;
            }
            if (humidity > 0.42) {
                return BiomeKind.SNOWY_BEACH;
            }
            return BiomeKind.ICE_SPIKES;
        }
        if (temp < -0.12) {
            if (humidity > 0.78) {
                return BiomeKind.OLD_GROWTH_PINE_TAIGA;
            }
            if (humidity > 0.55) {
                return BiomeKind.TAIGA;
            }
            if (continent > 0.35) {
                return BiomeKind.COLD_PEAKS;
            }
            if (continent < -0.35) {
                return BiomeKind.SNOWY_PLAINS;
            }
            return BiomeKind.TAIGA;
        }
        if (temp < 0.15) {
            if (humidity > 0.78) {
                return BiomeKind.BIRCH_FOREST;
            }
            if (humidity > 0.58) {
                return BiomeKind.PALE_GARDEN;
            }
            if (humidity > 0.42) {
                return BiomeKind.FOREST;
            }
            if (continent > 0.35) {
                return BiomeKind.WINDSWEPT_HILLS;
            }
            if (continent < -0.35) {
                return BiomeKind.RIVER;
            }
            return BiomeKind.MEADOW;
        }
        if (temp < 0.55) {
            if (humidity > 0.85) {
                return BiomeKind.SWAMP;
            }
            if (humidity > 0.7) {
                return BiomeKind.DARK_FOREST;
            }
            if (humidity > 0.55) {
                return BiomeKind.FLOWER_FOREST;
            }
            if (continent > 0.4) {
                return BiomeKind.STONY_SHORE;
            }
            if (continent < -0.4) {
                return BiomeKind.RIVER;
            }
            return BiomeKind.PLAINS;
        }
        if (temp < 0.72) {
            if (humidity > 0.85) {
                return BiomeKind.MANGROVE_SWAMP;
            }
            if (humidity > 0.7) {
                return BiomeKind.JUNGLE;
            }
            if (humidity > 0.52) {
                return BiomeKind.CHERRY_GROVE;
            }
            if (continent > 0.45) {
                return BiomeKind.STONY_SHORE;
            }
            if (continent < -0.45) {
                return BiomeKind.BEACH;
            }
            return BiomeKind.SAVANNA;
        }
        if (humidity < 0.22) {
            return continent > 0.35 ? BiomeKind.BADLANDS : BiomeKind.DESERT;
        }
        if (humidity < 0.48) {
            return continent > 0.35 ? BiomeKind.SAVANNA_PLATEAU : BiomeKind.DESERT;
        }
        if (humidity > 0.88) {
            return continent < -0.2 ? BiomeKind.WARM_OCEAN : BiomeKind.BAMBOO_JUNGLE;
        }
        if (humidity > 0.68) {
            return BiomeKind.SPARSE_JUNGLE;
        }
        if (continent > 0.4) {
            return BiomeKind.SAVANNA;
        }
        if (continent < -0.4) {
            return BiomeKind.OCEAN;
        }
        return BiomeKind.DESERT;
    }

    private static double valueNoise(long seed, double x, double z) {
        int cellX = (int) Math.floor(x);
        int cellZ = (int) Math.floor(z);
        double fractionX = x - cellX;
        double fractionZ = z - cellZ;
        double smoothX = fractionX * fractionX * (3.0 - 2.0 * fractionX);
        double smoothZ = fractionZ * fractionZ * (3.0 - 2.0 * fractionZ);
        double value00 = hash(seed, cellX, cellZ);
        double value10 = hash(seed, cellX + 1, cellZ);
        double value01 = hash(seed, cellX, cellZ + 1);
        double value11 = hash(seed, cellX + 1, cellZ + 1);
        double lower = value00 + (value10 - value00) * smoothX;
        double upper = value01 + (value11 - value01) * smoothX;
        return lower + (upper - lower) * smoothZ;
    }

    private static double hash(long seed, int cellX, int cellZ) {
        long mixed = DeterministicRandom.mix(
                seed
                        ^ ((long) cellX * 0x9E3779B97F4A7C15L)
                        ^ ((long) cellZ * 0xC2B2AE3D27D4EB4FL));
        return (mixed >>> 11) * 0x1.0p-53;
    }

    private enum BiomeKind {
        FROZEN_PEAKS(ContentIds.WORLDGEN, "frozen_peaks"),
        JAGGED_PEAKS(ContentIds.WORLDGEN, "jagged_peaks"),
        SNOWY_SLOPES(ContentIds.WORLDGEN, "snowy_slopes"),
        SNOWY_TAIGA(ContentIds.WORLDGEN, "snowy_taiga"),
        SNOWY_PLAINS(ContentIds.WORLDGEN, "snowy_plains"),
        FROZEN_OCEAN(ContentIds.WORLDGEN, "frozen_ocean"),
        GROVE(ContentIds.WORLDGEN, "grove"),
        SNOWY_BEACH(ContentIds.WORLDGEN, "snowy_beach"),
        ICE_SPIKES(ContentIds.WORLDGEN, "ice_spikes"),
        OLD_GROWTH_PINE_TAIGA(ContentIds.WORLDGEN, "old_growth_pine_taiga"),
        TAIGA(ContentIds.BASE, "taiga"),
        COLD_PEAKS(ContentIds.DEEP_FREEZE, "cold_peaks"),
        BIRCH_FOREST(ContentIds.WORLDGEN, "birch_forest"),
        PALE_GARDEN(ContentIds.WORLDGEN, "pale_garden"),
        FOREST(ContentIds.BASE, "forest"),
        WINDSWEPT_HILLS(ContentIds.WORLDGEN, "windswept_hills"),
        RIVER(ContentIds.WORLDGEN, "river"),
        MEADOW(ContentIds.BASE, "meadow"),
        SWAMP(ContentIds.WORLDGEN, "swamp"),
        DARK_FOREST(ContentIds.WORLDGEN, "dark_forest"),
        FLOWER_FOREST(ContentIds.WORLDGEN, "flower_forest"),
        STONY_SHORE(ContentIds.WORLDGEN, "stony_shore"),
        PLAINS(ContentIds.BASE, "plains"),
        MANGROVE_SWAMP(ContentIds.WORLDGEN, "mangrove_swamp"),
        JUNGLE(ContentIds.WORLDGEN, "jungle"),
        CHERRY_GROVE(ContentIds.WORLDGEN, "cherry_grove"),
        BEACH(ContentIds.WORLDGEN, "beach"),
        SAVANNA(ContentIds.WORLDGEN, "savanna"),
        BADLANDS(ContentIds.WORLDGEN, "badlands"),
        DESERT(ContentIds.WORLDGEN, "desert"),
        SAVANNA_PLATEAU(ContentIds.WORLDGEN, "savanna_plateau"),
        WARM_OCEAN(ContentIds.WORLDGEN, "warm_ocean"),
        BAMBOO_JUNGLE(ContentIds.WORLDGEN, "bamboo_jungle"),
        SPARSE_JUNGLE(ContentIds.WORLDGEN, "sparse_jungle"),
        OCEAN(ContentIds.WORLDGEN, "ocean");

        private static final BiomeKind[] VALUES = values();

        private final ResourceLocation id;

        BiomeKind(String namespace, String path) {
            this.id = ResourceLocation.of(namespace, path);
        }
    }

    private static final class BiomeTable {
        private final RegistryAccess registries;
        private final Registry<Biome> registry;
        private final Biome[] biomes = new Biome[BiomeKind.VALUES.length];

        private BiomeTable(RegistryAccess registries) {
            this.registries = registries;
            this.registry = registries.registry(Registries.BIOME);
        }

        private Biome biome(BiomeKind kind) {
            int index = kind.ordinal();
            Biome value = biomes[index];
            if (value == null) {
                value = registry.getOrThrow(kind.id);
                biomes[index] = value;
            }
            return value;
        }
    }

    private static final class ChunkBiomeCache {
        private BiomeTable table;
        private long seed;
        private int chunkX = Integer.MIN_VALUE;
        private int chunkZ = Integer.MIN_VALUE;
        private final Biome[] biomes = new Biome[256];

        private void fill(BiomeTable table, long seed, int chunkX, int chunkZ) {
            int originX = chunkX << 4;
            int originZ = chunkZ << 4;
            int index = 0;
            for (int localX = 0; localX < 16; localX++) {
                int worldX = originX + localX;
                for (int localZ = 0; localZ < 16; localZ++) {
                    biomes[index++] = table.biome(biomeKindAt(seed, worldX, originZ + localZ));
                }
            }
            this.table = table;
            this.seed = seed;
            this.chunkX = chunkX;
            this.chunkZ = chunkZ;
        }
    }
}
