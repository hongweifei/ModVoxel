package dev.modvoxel.mods.biomes;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.content.DimensionSettings;
import dev.modvoxel.api.content.EntityType;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.engine.entity.Entity;
import dev.modvoxel.engine.math.DeterministicRandom;
import dev.modvoxel.engine.math.FractalNoise2D;
import dev.modvoxel.engine.math.ValueNoise2D;
import dev.modvoxel.engine.world.ChunkColumn;
import dev.modvoxel.engine.world.World;
import dev.modvoxel.engine.worldgen.DimensionTerrainGenerator;
import dev.modvoxel.engine.worldgen.WorldGenContext;
import dev.modvoxel.mods.kit.ContentIds;

/**
 * 末地专用地形生成器：围绕 (0,0) 的末地石主岛、虚空隔离带、噪声外岛、黑曜石柱环、
 * 返回传送门平台、末影水晶实体与紫颂植物。外岛之外的列保持虚空，结构放置通过
 * {@link #surfaceY(World, int, int)} 返回 {@link Integer#MIN_VALUE} 自动避让。
 */
public final class EndTerrainGenerator implements DimensionTerrainGenerator {

    private static final int MAIN_BASE = 128;
    private static final long EDGE_SEED = 0x454E4445444745L;
    private static final long OUTER_SEED = 0x454E444F555445L;
    private static final long DETAIL_SEED = 0x454E4444455441L;
    private static final int PILLAR_COUNT = 8;
    private static final double PILLAR_RADIUS = 27.0;
    private static final ResourceLocation END_CRYSTAL_ID = ResourceLocation.of("modvoxel.base", "end_crystal");

    private static final class NoiseCache {
        long seed;
        ValueNoise2D edge;
        FractalNoise2D outer;
        FractalNoise2D detail;
    }

    private static final ThreadLocal<NoiseCache> CACHE = ThreadLocal.withInitial(NoiseCache::new);

    private static NoiseCache noises(World world) {
        NoiseCache cache = CACHE.get();
        long seed = world.seed();
        if (cache.seed != seed || cache.edge == null) {
            cache.seed = seed;
            cache.edge = new ValueNoise2D(seed ^ EDGE_SEED);
            cache.outer = new FractalNoise2D(new ValueNoise2D(seed ^ OUTER_SEED),
                    3, 1.0 / 105.0, 2.0, 0.55);
            cache.detail = new FractalNoise2D(new ValueNoise2D(seed ^ DETAIL_SEED),
                    2, 1.0 / 31.0, 2.0, 0.5);
        }
        return cache;
    }

    /** 将上下界打包为 long；无岛返回 {@link Long#MIN_VALUE}。 */
    private static long bounds(World world, int x, int z) {
        NoiseCache noise = noises(world);
        double radius = Math.hypot(x, z);
        double edge = 98.0 + 14.0 * noise.edge.sample(x / 58.0, z / 58.0);
        if (radius <= edge) {
            double dome = (radius * radius) / (edge * edge);
            double detail = noise.detail.sample(x / 2.0, z / 2.0);
            int top = (int) Math.round(64.0 - dome * 10.0 + detail * 3.0);
            top = Math.max(46, Math.min(68, top));
            int thickness = 32 + (int) Math.round((1.0 - dome) * 6.0 + Math.abs(detail) * 3.0);
            int bottom = Math.max(4, top - thickness);
            return pack(top, bottom);
        }
        if (radius < 142.0) {
            return Long.MIN_VALUE;
        }
        double outer = noise.outer.sample(x, z);
        double detail = noise.detail.sample(x, z);
        double density = outer * 0.78 + detail * 0.22;
        if (density <= 0.035) {
            return Long.MIN_VALUE;
        }
        int top = (int) Math.round(58.0 + density * 20.0 + detail * 3.0);
        top = Math.max(42, Math.min(92, top));
        int thickness = 16 + (int) Math.round((density - 0.035) * 22.0);
        int bottom = Math.max(6, top - thickness);
        return pack(top, bottom);
    }

    private static long pack(int top, int bottom) {
        return ((long) top << 32) | (bottom & 0xFFFFFFFFL);
    }

    private static int topOf(long packed) {
        return (int) (packed >> 32);
    }

    private static int bottomOf(long packed) {
        return (int) packed;
    }

    @Override
    public int surfaceY(World world, int worldX, int worldZ) {
        long packed = bounds(world, worldX, worldZ);
        return packed == Long.MIN_VALUE ? Integer.MIN_VALUE : topOf(packed);
    }

    @Override
    public void generateTerrain(WorldGenContext context) {
        World world = context.world();
        ChunkColumn chunk = context.chunk();
        DimensionSettings dimension = world.dimension().settings();
        Registry<Block> blocks = world.registries().registry(Registries.BLOCK);
        BlockState endStone = blocks.getOrThrow(dimension.baseBlock()).defaultState();
        int minimumY = dimension.minY();
        int height = chunk.height();
        int originX = chunk.chunkX() * 16;
        int originZ = chunk.chunkZ() * 16;
        for (int localX = 0; localX < 16; localX++) {
            int worldX = originX + localX;
            for (int localZ = 0; localZ < 16; localZ++) {
                int worldZ = originZ + localZ;
                long packed = bounds(world, worldX, worldZ);
                if (packed == Long.MIN_VALUE) {
                    continue;
                }
                int top = topOf(packed);
                int bottom = bottomOf(packed);
                int topLocal = Math.min(height - 1, top - minimumY);
                int bottomLocal = Math.max(0, bottom - minimumY);
                for (int localY = bottomLocal; localY <= topLocal; localY++) {
                    chunk.setBlock(localX, localY, localZ, endStone);
                }
            }
        }
    }

    @Override
    public void generateSurface(WorldGenContext context) {
        // 末地石整体颜色由单一基底构成，表面细节在装饰阶段按地标和紫颂植物生成。
    }

    @Override
    public void generateDecoration(WorldGenContext context) {
        World world = context.world();
        ChunkColumn chunk = context.chunk();
        Registry<Block> blocks = world.registries().registry(Registries.BLOCK);
        DimensionSettings dimension = world.dimension().settings();
        BlockState endStone = blocks.getOrThrow(dimension.baseBlock()).defaultState();
        BlockState endStoneBricks = state(world, "end_stone_bricks", endStone);
        BlockState bedrock = state(world, "bedrock", endStone);
        BlockState obsidian = state(world, "obsidian", endStone);
        BlockState endPortal = state(world, "end_portal", obsidian);
        BlockState endPortalFrame = state(world, "end_portal_frame", endStoneBricks);
        BlockState endRod = state(world, "end_rod", endStone);
        BlockState dragonEgg = state(world, "dragon_egg", endStone);
        BlockState ironBars = state(world, "iron_bars", obsidian);
        BlockState chorusPlant = state(world, "chorus_plant", endStone);
        BlockState chorusFlower = state(world, "chorus_flower", chorusPlant);
        BlockState empty = world.emptyState();
        int minimumY = dimension.minY();
        int height = chunk.height();
        int originX = chunk.chunkX() * 16;
        int originZ = chunk.chunkZ() * 16;

        placeReturnPortal(world, chunk, minimumY, endStoneBricks, bedrock, endPortal,
                endPortalFrame, endRod, dragonEgg);
        placePillars(world, chunk, minimumY, obsidian, ironBars, endRod);
        placeChorus(world, chunk, minimumY, height, chorusPlant, chorusFlower, empty);
    }

    private void placeReturnPortal(
            World world,
            ChunkColumn chunk,
            int minimumY,
            BlockState endStoneBricks,
            BlockState bedrock,
            BlockState endPortal,
            BlockState endPortalFrame,
            BlockState endRod,
            BlockState dragonEgg) {
        long origin = bounds(world, 0, 0);
        if (origin == Long.MIN_VALUE) {
            return;
        }
        int platformY = topOf(origin) + 1;
        for (int x = -2; x <= 2; x++) {
            for (int z = -2; z <= 2; z++) {
                setIfInChunk(chunk, world, x, platformY, z, bedrock);
            }
        }
        setIfInChunk(chunk, world, 0, platformY + 1, 0, endPortal);
        for (int[] offset : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
            setIfInChunk(chunk, world, offset[0], platformY + 1, offset[1], endPortalFrame);
        }
        for (int[] offset : new int[][] {{2, 2}, {2, -2}, {-2, 2}, {-2, -2}}) {
            setIfInChunk(chunk, world, offset[0], platformY + 1, offset[1], endRod);
        }
        setIfInChunk(chunk, world, 0, platformY + 2, 0, dragonEgg);
        // 平台下方补一层末地石砖，避免跨区块边缘出现悬空边框。
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                setIfInChunk(chunk, world, x, platformY - 1, z, endStoneBricks);
            }
        }
    }

    private void placePillars(
            World world,
            ChunkColumn chunk,
            int minimumY,
            BlockState obsidian,
            BlockState ironBars,
            BlockState endRod) {
        long base = bounds(world, 0, 0);
        if (base == Long.MIN_VALUE) {
            return;
        }
        for (int index = 0; index < PILLAR_COUNT; index++) {
            double angle = 2.0 * Math.PI * index / PILLAR_COUNT + 0.12;
            int centerX = (int) Math.round(Math.cos(angle) * PILLAR_RADIUS);
            int centerZ = (int) Math.round(Math.sin(angle) * PILLAR_RADIUS);
            long packed = bounds(world, centerX, centerZ);
            if (packed == Long.MIN_VALUE) {
                continue;
            }
            int ground = topOf(packed);
            int pillarHeight = 10 + (index % 4) * 2;
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (Math.abs(dx) == 1 && Math.abs(dz) == 1) {
                        continue;
                    }
                    setIfInChunk(chunk, world, centerX + dx, ground + 1, centerZ + dz, obsidian);
                }
            }
            for (int dy = 2; dy <= pillarHeight; dy++) {
                setIfInChunk(chunk, world, centerX, ground + dy, centerZ, obsidian);
            }
            for (int[] offset : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                setIfInChunk(chunk, world, centerX + offset[0], ground + pillarHeight, centerZ + offset[1], ironBars);
                setIfInChunk(chunk, world, centerX + offset[0], ground + pillarHeight + 1,
                        centerZ + offset[1], ironBars);
            }
            setIfInChunk(chunk, world, centerX, ground + pillarHeight + 1, centerZ, endRod);
            if (Math.floorDiv(centerX, 16) == chunk.chunkX() && Math.floorDiv(centerZ, 16) == chunk.chunkZ()) {
                EntityType crystalType = world.registries().registry(Registries.ENTITY_TYPE)
                        .get(END_CRYSTAL_ID).orElse(null);
                if (crystalType != null) {
                    boolean exists = world.entities().stream().anyMatch(entity ->
                            entity.type() == crystalType
                                    && entity.position().distanceTo(new Vec3(centerX + 0.5,
                                    ground + pillarHeight + 2.0, centerZ + 0.5)) < 0.5);
                    if (!exists) {
                        Entity crystal = new Entity(world.allocateEntityId(), crystalType,
                                new Vec3(centerX + 0.5, ground + pillarHeight + 2.0, centerZ + 0.5));
                        world.addEntity(crystal);
                    }
                }
            }
        }
    }

    private void placeChorus(
            World world,
            ChunkColumn chunk,
            int minimumY,
            int height,
            BlockState chorusPlant,
            BlockState chorusFlower,
            BlockState empty) {
        int originX = chunk.chunkX() * 16;
        int originZ = chunk.chunkZ() * 16;
        for (int localX = 0; localX < 16; localX++) {
            int worldX = originX + localX;
            for (int localZ = 0; localZ < 16; localZ++) {
                int worldZ = originZ + localZ;
                long packed = bounds(world, worldX, worldZ);
                if (packed == Long.MIN_VALUE) {
                    continue;
                }
                double radius = Math.hypot(worldX, worldZ);
                if (radius < 70.0) {
                    continue;
                }
                long hash = DeterministicRandom.mix(world.seed()
                        ^ ((long) worldX * 0x9E3779B97F4A7C15L)
                        ^ ((long) worldZ * 0xC2B2AE3D27D4EB4FL)
                        ^ 0xC4A0A5EEDL);
                int roll = (int) Math.floorMod(hash, radius > 140.0 ? 70L : 125L);
                if (roll != 0) {
                    continue;
                }
                int top = topOf(packed);
                int localTop = top - minimumY;
                if (localTop < 0 || localTop + 2 >= height) {
                    continue;
                }
                int plantHeight = 3 + (int) ((hash >>> 16) & 3L);
                if (localTop + plantHeight + 2 >= height) {
                    plantHeight = Math.max(2, height - localTop - 3);
                }
                if (!chunk.getBlock(localX, localTop + 1, localZ).equals(empty)) {
                    continue;
                }
                for (int offset = 1; offset <= plantHeight; offset++) {
                    chunk.setBlock(localX, localTop + offset, localZ, chorusPlant);
                }
                int flowerY = localTop + plantHeight + 1;
                if (flowerY < height) {
                    chunk.setBlock(localX, flowerY, localZ, chorusFlower);
                }
                if (plantHeight >= 3) {
                    int branchY = localTop + plantHeight - 1;
                    int[][] branches = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
                    int chosen = (int) ((hash >>> 20) & 3L);
                    int branchX = localX + branches[chosen][0];
                    int branchZ = localZ + branches[chosen][1];
                    if (branchX >= 0 && branchX < 16 && branchZ >= 0 && branchZ < 16
                            && branchY + 1 < height
                            && chunk.getBlock(branchX, branchY, branchZ).equals(empty)) {
                        chunk.setBlock(branchX, branchY, branchZ, chorusPlant);
                        chunk.setBlock(branchX, branchY + 1, branchZ, chorusFlower);
                    }
                }
            }
        }
    }

    private static void setIfInChunk(
            ChunkColumn chunk, World world, int worldX, int worldY, int worldZ, BlockState state) {
        if (Math.floorDiv(worldX, 16) != chunk.chunkX() || Math.floorDiv(worldZ, 16) != chunk.chunkZ()) {
            return;
        }
        int localY = worldY - world.dimension().settings().minY();
        if (localY < 0 || localY >= chunk.height()) {
            return;
        }
        chunk.setBlock(Math.floorMod(worldX, 16), localY, Math.floorMod(worldZ, 16), state);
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
