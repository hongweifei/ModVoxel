package dev.modvoxel.mods.biomes;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.content.DimensionSettings;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.engine.math.DeterministicRandom;
import dev.modvoxel.engine.math.FractalNoise2D;
import dev.modvoxel.engine.math.ValueNoise2D;
import dev.modvoxel.engine.world.ChunkColumn;
import dev.modvoxel.engine.world.World;
import dev.modvoxel.engine.worldgen.DimensionTerrainGenerator;
import dev.modvoxel.engine.worldgen.WorldGenContext;
import dev.modvoxel.mods.kit.ContentIds;

/**
 * 下界专用地形生成器：具有岩层地板、封闭岩顶与熔岩海的下界洞穴空间，按群系铺设
 * 下界岩、灵魂沙/灵魂土、玄武岩、黑石、绯红/诡异菌岩与矿石，并点缀萤石、菌菇树、
 * 菌索、下界疣、灵魂火和玄武岩柱。完全由世界种子与列坐标决定，不读取相邻区块。
 */
public final class NetherTerrainGenerator implements DimensionTerrainGenerator {

    private static final int FLOOR_MIN = 24;
    private static final int FLOOR_MAX = 60;
    private static final int CEILING_MIN = 94;
    private static final int CEILING_MAX = 138;

    private static final long FLOOR_SEED = 0x4E4554484552464CL;
    private static final long CEILING_SEED = 0x4E4554484552434CL;
    private static final long DETAIL_SEED = 0x4E45544845524454L;

    private static final class NoiseCache {
        long seed;
        FractalNoise2D floor;
        FractalNoise2D ceiling;
        FractalNoise2D detail;
    }

    private static final ThreadLocal<NoiseCache> CACHE = ThreadLocal.withInitial(NoiseCache::new);

    private static NoiseCache noises(World world) {
        NoiseCache cache = CACHE.get();
        long seed = world.seed();
        if (cache.seed != seed || cache.floor == null) {
            cache.seed = seed;
            cache.floor = new FractalNoise2D(new ValueNoise2D(seed ^ FLOOR_SEED),
                    3, 1.0 / 46.0, 2.0, 0.5);
            cache.ceiling = new FractalNoise2D(new ValueNoise2D(seed ^ CEILING_SEED),
                    2, 1.0 / 64.0, 2.0, 0.5);
            cache.detail = new FractalNoise2D(new ValueNoise2D(seed ^ DETAIL_SEED),
                    2, 1.0 / 17.0, 2.0, 0.5);
        }
        return cache;
    }

    private static int floorY(World world, int x, int z) {
        NoiseCache noise = noises(world);
        double coarse = noise.floor.sample(x, z);
        double detail = noise.detail.sample(x, z);
        int value = (int) Math.round(38.0 + coarse * 12.0 + detail * 4.0);
        // 每个区块保留一个确定性的低洼熔岩池，保证下界熔岩海在任意区域都可见。
        int chunkX = Math.floorDiv(x, 16);
        int chunkZ = Math.floorDiv(z, 16);
        long basin = DeterministicRandom.mix(world.seed()
                ^ ((long) chunkX * 0x9E3779B97F4A7C15L)
                ^ ((long) chunkZ * 0xC2B2AE3D27D4EB4FL)
                ^ 0xBA51A9E5EEDL);
        int basinX = 4 + (int) (basin & 7L);
        int basinZ = 4 + (int) ((basin >>> 8) & 7L);
        double distance = Math.hypot(Math.floorMod(x, 16) - basinX, Math.floorMod(z, 16) - basinZ);
        if (distance <= 4.0) {
            value -= (int) Math.ceil((1.0 - distance / 4.0) * 15.0);
        }
        return Math.max(FLOOR_MIN, Math.min(FLOOR_MAX, value));
    }

    private static int ceilingY(World world, int x, int z) {
        NoiseCache noise = noises(world);
        double coarse = noise.ceiling.sample(x, z);
        double detail = noise.detail.sample(x * 1.7 + 11.0, z * 1.7 - 7.0);
        int value = (int) Math.round(116.0 + coarse * 11.0 + detail * 3.0);
        int clamped = Math.max(CEILING_MIN, Math.min(CEILING_MAX, value));
        int floor = floorY(world, x, z);
        return Math.max(clamped, Math.min(CEILING_MAX + 8, floor + 24));
    }

    @Override
    public int surfaceY(World world, int worldX, int worldZ) {
        return floorY(world, worldX, worldZ);
    }

    @Override
    public void generateTerrain(WorldGenContext context) {
        World world = context.world();
        ChunkColumn chunk = context.chunk();
        DimensionSettings dimension = world.dimension().settings();
        Registry<Block> blocks = world.registries().registry(Registries.BLOCK);
        BlockState base = blocks.getOrThrow(dimension.baseBlock()).defaultState();
        BlockState empty = world.emptyState();
        BlockState fluid = dimension.fluidBlock() == null
                ? empty : blocks.getOrThrow(dimension.fluidBlock()).defaultState();
        BlockState bedrock = state(world, "bedrock", base);
        int minimumY = dimension.minY();
        int height = chunk.height();
        int originX = chunk.chunkX() * 16;
        int originZ = chunk.chunkZ() * 16;
        int lavaTop = dimension.seaLevel();

        for (int localX = 0; localX < 16; localX++) {
            int worldX = originX + localX;
            for (int localZ = 0; localZ < 16; localZ++) {
                int worldZ = originZ + localZ;
                int floor = floorY(world, worldX, worldZ);
                int ceiling = ceilingY(world, worldX, worldZ);
                int floorLocal = Math.max(0, Math.min(height - 1, floor - minimumY));
                int ceilingLocal = Math.max(floorLocal + 1, Math.min(height - 1, ceiling - minimumY));
                for (int localY = 0; localY <= floorLocal; localY++) {
                    chunk.setBlock(localX, localY, localZ, base);
                }
                for (int localY = ceilingLocal; localY < height; localY++) {
                    chunk.setBlock(localX, localY, localZ, base);
                }
                if (floor < lavaTop) {
                    for (int localY = floorLocal + 1; localY <= lavaTop - minimumY && localY < ceilingLocal; localY++) {
                        chunk.setBlock(localX, localY, localZ, fluid);
                    }
                }
                if (!bedrock.equals(base)) {
                    chunk.setBlock(localX, height - 1, localZ, bedrock);
                    chunk.setBlock(localX, 0, localZ, bedrock);
                }
            }
        }
    }

    @Override
    public void generateSurface(WorldGenContext context) {
        World world = context.world();
        ChunkColumn chunk = context.chunk();
        DimensionSettings dimension = world.dimension().settings();
        Registry<Block> blocks = world.registries().registry(Registries.BLOCK);
        int minimumY = dimension.minY();
        int height = chunk.height();
        BlockState netherrack = blocks.getOrThrow(dimension.baseBlock()).defaultState();
        BlockState soulSand = state(world, "soul_sand", netherrack);
        BlockState soulSoil = state(world, "soul_soil", netherrack);
        BlockState basalt = state(world, "basalt", netherrack);
        BlockState polishedBasalt = state(world, "polished_basalt", basalt);
        BlockState smoothBasalt = state(world, "smooth_basalt", basalt);
        BlockState blackstone = state(world, "blackstone", netherrack);
        BlockState polishedBlackstone = state(world, "polished_blackstone", blackstone);
        BlockState magma = state(world, "magma_block", netherrack);
        BlockState glowstone = state(world, "glowstone", netherrack);
        BlockState quartzOre = state(world, "nether_quartz_ore", netherrack);
        BlockState goldOre = state(world, "nether_gold_ore", netherrack);
        BlockState ancientDebris = state(world, "ancient_debris", netherrack);
        BlockState crimsonNylium = state(world, "crimson_nylium", netherrack);
        BlockState warpedNylium = state(world, "warped_nylium", netherrack);
        int originX = chunk.chunkX() * 16;
        int originZ = chunk.chunkZ() * 16;

        for (int localX = 0; localX < 16; localX++) {
            int worldX = originX + localX;
            for (int localZ = 0; localZ < 16; localZ++) {
                int worldZ = originZ + localZ;
                int floor = floorY(world, worldX, worldZ);
                int floorLocal = floor - minimumY;
                String biome = biomePath(world, worldX, worldZ);
                long columnHash = columnHash(world, worldX, worldZ, 0x51F15EEDL);
                topLayer(chunk, world, blocks, dimension, biome, floorLocal, height, localX, localZ,
                        netherrack, soulSand, soulSoil, basalt, blackstone, polishedBlackstone,
                        smoothBasalt, magma, crimsonNylium, warpedNylium, columnHash);
                // 矿脉：石英、下界金矿与远古残骸只替换实体下界岩/黑石。
                int bottom = Math.max(minimumY + 1, floor - 36);
                for (int worldY = bottom; worldY <= floor - 2; worldY++) {
                    int localY = worldY - minimumY;
                    if (localY < 0 || localY >= height) {
                        continue;
                    }
                    long h = DeterministicRandom.mix(
                            world.seed()
                                    ^ ((long) worldX * 0x9E3779B97F4A7C15L)
                                    ^ ((long) worldY * 0xC2B2AE3D27D4EB4FL)
                                    ^ ((long) worldZ * 0x165667B19E3779F9L)
                                    ^ 0x0A11CE5EEDL);
                    int roll = (int) (h & 0xFFFFL);
                    BlockState existing = chunk.getBlock(localX, localY, localZ);
                    if (!existing.equals(netherrack) && !existing.equals(blackstone)
                            && !existing.equals(basalt)) {
                        continue;
                    }
                    if (roll < 150) {
                        chunk.setBlock(localX, localY, localZ, quartzOre);
                    } else if (roll < 230) {
                        chunk.setBlock(localX, localY, localZ, goldOre);
                    } else if (roll < 260 && worldY >= 6 && worldY <= 28) {
                        chunk.setBlock(localX, localY, localZ, ancientDebris);
                    } else if (roll > 64500 && biome.equals("basalt_deltas")) {
                        chunk.setBlock(localX, localY, localZ, glowstone);
                    }
                }
            }
        }
    }

    private static void topLayer(
            ChunkColumn chunk,
            World world,
            Registry<Block> blocks,
            DimensionSettings dimension,
            String biome,
            int floorLocal,
            int height,
            int localX,
            int localZ,
            BlockState netherrack,
            BlockState soulSand,
            BlockState soulSoil,
            BlockState basalt,
            BlockState blackstone,
            BlockState polishedBlackstone,
            BlockState smoothBasalt,
            BlockState magma,
            BlockState crimsonNylium,
            BlockState warpedNylium,
            long columnHash) {
        BlockState top;
        BlockState sub;
        int depth;
        switch (biome) {
            case "soul_sand_valley" -> {
                top = soulSand;
                sub = soulSoil;
                depth = 3;
            }
            case "basalt_deltas" -> {
                int variant = (int) Math.floorMod(columnHash, 7L);
                top = variant == 0 ? blackstone : variant == 1 ? polishedBlackstone
                        : variant == 2 ? smoothBasalt : basalt;
                sub = variant == 0 ? blackstone : basalt;
                depth = variant == 0 ? 4 : 3;
            }
            case "crimson_forest" -> {
                top = crimsonNylium;
                sub = netherrack;
                depth = 2;
            }
            case "warped_forest" -> {
                top = warpedNylium;
                sub = netherrack;
                depth = 2;
            }
            default -> {
                top = netherrack;
                sub = netherrack;
                depth = 1;
            }
        }
        if (biome.equals("basalt_deltas") && Math.floorMod(columnHash, 29L) == 0L) {
            top = magma;
        }
        for (int offset = 0; offset < depth; offset++) {
            int localY = floorLocal - offset;
            if (localY < 0 || localY >= height) {
                break;
            }
            chunk.setBlock(localX, localY, localZ, offset == 0 ? top : sub);
        }
    }

    @Override
    public void generateDecoration(WorldGenContext context) {
        World world = context.world();
        ChunkColumn chunk = context.chunk();
        DimensionSettings dimension = world.dimension().settings();
        Registry<Block> blocks = world.registries().registry(Registries.BLOCK);
        BlockState netherrack = blocks.getOrThrow(dimension.baseBlock()).defaultState();
        BlockState empty = world.emptyState();
        BlockState glowstone = state(world, "glowstone", netherrack);
        BlockState shroomlight = state(world, "shroomlight", glowstone);
        BlockState soulSand = state(world, "soul_sand", netherrack);
        BlockState soulSoil = state(world, "soul_soil", netherrack);
        BlockState soulFire = state(world, "soul_fire", glowstone);
        BlockState netherWart = state(world, "nether_wart", netherrack);
        BlockState crimsonStem = state(world, "crimson_stem", netherrack);
        BlockState warpedStem = state(world, "warped_stem", netherrack);
        BlockState crimsonWart = state(world, "nether_wart_block", netherrack);
        BlockState warpedWart = state(world, "warped_wart_block", crimsonWart);
        BlockState crimsonFungus = state(world, "crimson_fungus", netherrack);
        BlockState warpedFungus = state(world, "warped_fungus", netherrack);
        BlockState crimsonRoots = state(world, "crimson_roots", netherrack);
        BlockState warpedRoots = state(world, "warped_roots", netherrack);
        BlockState basalt = state(world, "basalt", netherrack);
        BlockState blackstone = state(world, "blackstone", netherrack);
        BlockState netherSprouts = state(world, "nether_sprouts", netherrack);
        int minimumY = dimension.minY();
        int height = chunk.height();
        int originX = chunk.chunkX() * 16;
        int originZ = chunk.chunkZ() * 16;

        DeterministicRandom random = new DeterministicRandom(DeterministicRandom.mix(
                world.seed() ^ ((long) chunk.chunkX() << 32) ^ (chunk.chunkZ() & 0xFFFFFFFFL)
                        ^ 0x6C1E5A7E5EEDL));
        // 天花板下方的萤石簇。
        int clusters = 3 + random.nextInt(4);
        for (int cluster = 0; cluster < clusters; cluster++) {
            int localX = random.nextInt(16);
            int localZ = random.nextInt(16);
            int worldX = originX + localX;
            int worldZ = originZ + localZ;
            int ceiling = ceilingY(world, worldX, worldZ);
            int localCeiling = ceiling - minimumY;
            if (localCeiling <= 1 || localCeiling >= height) {
                continue;
            }
            int radius = random.nextBoolean() ? 1 : 2;
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    if (dx * dx + dz * dz > radius * radius + 1) {
                        continue;
                    }
                    int x = localX + dx;
                    int z = localZ + dz;
                    if (x < 0 || x >= 16 || z < 0 || z >= 16) {
                        continue;
                    }
                    int y = localCeiling - 1 - (random.nextInt(2));
                    if (y < 1 || y >= height) {
                        continue;
                    }
                    if (chunk.getBlock(x, y, z).equals(empty)) {
                        chunk.setBlock(x, y, z, glowstone);
                    }
                }
            }
        }

        // 按列生成群系植物、菌菇树与玄武岩柱。
        for (int localX = 0; localX < 16; localX++) {
            int worldX = originX + localX;
            for (int localZ = 0; localZ < 16; localZ++) {
                int worldZ = originZ + localZ;
                int floor = floorY(world, worldX, worldZ);
                int ceiling = ceilingY(world, worldX, worldZ);
                int floorLocal = floor - minimumY;
                if (floorLocal < 0 || floorLocal + 1 >= height) {
                    continue;
                }
                int aboveLocal = floorLocal + 1;
                if (!chunk.getBlock(localX, aboveLocal, localZ).equals(empty)) {
                    continue;
                }
                String biome = biomePath(world, worldX, worldZ);
                long hash = columnHash(world, worldX, worldZ, 0xD3C0A7E5EEDL);
                int roll = (int) Math.floorMod(hash, 100L);
                switch (biome) {
                    case "crimson_forest" -> {
                        if (roll < 4 && localX >= 3 && localX <= 12 && localZ >= 3 && localZ <= 12) {
                            buildFungus(world, chunk, minimumY, height, localX, localZ,
                                    floorLocal, ceiling, hash, crimsonStem, crimsonWart, shroomlight);
                        } else if (roll < 22) {
                            chunk.setBlock(localX, aboveLocal, localZ,
                                    (hash & 1L) == 0L ? crimsonFungus : crimsonRoots);
                        }
                    }
                    case "warped_forest" -> {
                        if (roll < 4 && localX >= 3 && localX <= 12 && localZ >= 3 && localZ <= 12) {
                            buildFungus(world, chunk, minimumY, height, localX, localZ,
                                    floorLocal, ceiling, hash, warpedStem, warpedWart, shroomlight);
                        } else if (roll < 22) {
                            chunk.setBlock(localX, aboveLocal, localZ,
                                    (hash & 1L) == 0L ? warpedFungus : warpedRoots);
                        }
                    }
                    case "soul_sand_valley" -> {
                        if (roll < 10 && chunk.getBlock(localX, floorLocal, localZ).equals(soulSand)) {
                            chunk.setBlock(localX, aboveLocal, localZ, netherWart);
                        } else if (roll < 16) {
                            chunk.setBlock(localX, aboveLocal, localZ, soulFire);
                        } else if (roll < 21) {
                            chunk.setBlock(localX, aboveLocal, localZ, soulSoil);
                        }
                    }
                    case "basalt_deltas" -> {
                        if (roll < 6) {
                            int pillar = 2 + (int) ((hash >>> 8) & 3L);
                            for (int offset = 0; offset < pillar && aboveLocal + offset < height; offset++) {
                                int y = aboveLocal + offset;
                                if (!chunk.getBlock(localX, y, localZ).equals(empty)) {
                                    break;
                                }
                                chunk.setBlock(localX, y, localZ, offset == 0 ? blackstone : basalt);
                            }
                        }
                    }
                    default -> {
                        if (roll < 5) {
                            chunk.setBlock(localX, aboveLocal, localZ, netherSprouts);
                        }
                    }
                }
            }
        }
    }

    private void buildFungus(
            World world,
            ChunkColumn chunk,
            int minimumY,
            int height,
            int localX,
            int localZ,
            int floorLocal,
            int ceiling,
            long hash,
            BlockState stem,
            BlockState wart,
            BlockState shroomlight) {
        int stemHeight = 4 + (int) ((hash >>> 12) & 3L);
        if (floorLocal + stemHeight + 4 >= height || minimumY + floorLocal + stemHeight + 4 >= ceiling) {
            return;
        }
        int top = floorLocal + stemHeight;
        for (int offset = 1; offset <= stemHeight; offset++) {
            chunk.setBlock(localX, floorLocal + offset, localZ, stem);
        }
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                int x = localX + dx;
                int z = localZ + dz;
                if (x < 0 || x >= 16 || z < 0 || z >= 16) {
                    continue;
                }
                boolean brim = Math.abs(dx) == 2 || Math.abs(dz) == 2;
                if (brim && (Math.abs(dx) == 2 && Math.abs(dz) == 2)) {
                    continue;
                }
                if (!brim) {
                    chunk.setBlock(x, top, z, wart);
                }
                chunk.setBlock(x, top + 1, z, brim && ((dx + dz + (int) hash) & 1L) != 0L ? wart : wart);
                if (!brim) {
                    chunk.setBlock(x, top + 2, z, wart);
                }
            }
        }
        chunk.setBlock(localX, top + 1, localZ, shroomlight);
    }

    private static String biomePath(World world, int x, int z) {
        return world.registries().registry(Registries.BIOME).keyOf(world.biomeAt(x, z))
                .map(key -> key.location().path()).orElse("nether_wastes");
    }

    private static long columnHash(World world, int x, int z, long salt) {
        return DeterministicRandom.mix(world.seed()
                ^ ((long) x * 0x9E3779B97F4A7C15L)
                ^ ((long) z * 0xC2B2AE3D27D4EB4FL)
                ^ salt);
    }

    private static BlockState state(World world, String path, BlockState fallback) {
        ResourceLocation id = ContentIds.locateBlock(world.registries(), path);
        if (id == null) {
            return fallback;
        }
        Block block = world.registries().registry(Registries.BLOCK).get(id).orElse(null);
        return block == null ? fallback : block.defaultState();
    }
}
