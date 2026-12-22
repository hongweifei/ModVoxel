package dev.modvoxel.engine.worldgen;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Biome;
import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.content.DimensionSettings;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.engine.math.DeterministicRandom;
import dev.modvoxel.engine.world.ChunkColumn;
import dev.modvoxel.engine.world.World;

import java.util.List;
import java.util.Objects;

/**
 * 确定性的基础自然特征生成器：洞穴口袋、峡谷、湖泊、河流、植被和冰刺。
 *
 * <p>生成器完全由世界种子、方块坐标和冻结注册表驱动，不依赖其他区块是否加载。它只写入当前
 * {@link ChunkColumn}，因此可用于 {@code ChunkGeneratedEvent} 监听器或自定义生成阶段。</p>
 */
public final class NaturalFeatureGenerator {

    /** 自然特征配置；空白列表表示关闭对应特征。 */
    public record Config(
            List<ResourceLocation> dimensions,
            boolean caves,
            boolean canyons,
            boolean lakes,
            boolean rivers,
            List<ResourceLocation> floraBiomes,
            List<ResourceLocation> plants,
            List<ResourceLocation> iceSpikeBiomes,
            ResourceLocation iceBlock,
            ResourceLocation packedIceBlock) {

        public Config {
            dimensions = dimensions == null ? List.of() : List.copyOf(dimensions);
            floraBiomes = floraBiomes == null ? List.of() : List.copyOf(floraBiomes);
            plants = plants == null ? List.of() : List.copyOf(plants);
            iceSpikeBiomes = iceSpikeBiomes == null ? List.of() : List.copyOf(iceSpikeBiomes);
        }

        public boolean appliesTo(ResourceLocation dimensionId) {
            return dimensions.isEmpty() || dimensions.contains(dimensionId);
        }
    }

    private static final int CAVE_POCKETS = 3;
    private static final int LAKE_CELL_CHUNKS = 8;

    private NaturalFeatureGenerator() {
    }

    public static void generate(World world, ChunkColumn chunk, Config config) {
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(chunk, "chunk");
        Objects.requireNonNull(config, "config");
        if (!config.appliesTo(world.settings().dimensionId())) {
            return;
        }
        DimensionSettings dimension = world.dimension().settings();
        Registry<Block> blocks = world.registries().registry(Registries.BLOCK);
        TerrainShape shape = TerrainShape.forWorld(world);
        BlockState base = blocks.getOrThrow(dimension.baseBlock()).defaultState();
        BlockState fluid = dimension.fluidBlock() == null
                ? null
                : blocks.getOrThrow(dimension.fluidBlock()).defaultState();
        if (config.caves()) {
            generateCaves(world, chunk, dimension, shape);
        }
        if (config.canyons()) {
            generateCanyons(world, chunk, dimension, shape);
        }
        if (config.lakes() && fluid != null) {
            generateLakes(world, chunk, dimension, shape, blocks, fluid);
        }
        if (config.rivers() && fluid != null) {
            generateRivers(world, chunk, dimension, shape, blocks, fluid);
        }
        if (!config.floraBiomes().isEmpty() && !config.plants().isEmpty()) {
            generateFlora(world, chunk, dimension, shape, blocks, config, fluid);
        }
        if (!config.iceSpikeBiomes().isEmpty()
                && config.iceBlock() != null
                && config.packedIceBlock() != null) {
            generateIceSpikes(world, chunk, dimension, shape, blocks, config, fluid);
        }
    }

    private static void generateCaves(
            World world,
            ChunkColumn chunk,
            DimensionSettings dimension,
            TerrainShape shape) {
        int minimumY = dimension.minY();
        int surfaceTop = shape.surfaceY(chunk.chunkX() * 16 + 8, chunk.chunkZ() * 16 + 8);
        int depthTop = surfaceTop - 6;
        if (depthTop <= minimumY + 4) {
            return;
        }
        BlockState empty = world.emptyState();
        long seed = DeterministicRandom.mix(
                world.seed()
                        ^ ((long) chunk.chunkX() << 32)
                        ^ (chunk.chunkZ() & 0xFFFFFFFFL)
                        ^ 0xCAFEBABE12345678L);
        DeterministicRandom random = new DeterministicRandom(seed);
        for (int pocket = 0; pocket < CAVE_POCKETS; pocket++) {
            int radius = 2 + random.nextInt(3);
            int centerX = random.nextInt(16);
            int centerZ = random.nextInt(16);
            int centerWorldY = Math.max(minimumY + radius + 2,
                    Math.min(depthTop - radius, dimension.seaLevel() - 30 - random.nextInt(14)));
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dy = -radius; dy <= radius; dy++) {
                    for (int dz = -radius; dz <= radius; dz++) {
                        if (dx * dx + dy * dy + dz * dz > radius * radius) {
                            continue;
                        }
                        int localX = centerX + dx;
                        int localZ = centerZ + dz;
                        int worldY = centerWorldY + dy;
                        if (localX < 0 || localX >= 16 || localZ < 0 || localZ >= 16) {
                            continue;
                        }
                        if (worldY < minimumY + 2 || worldY > depthTop) {
                            continue;
                        }
                        int localY = worldY - minimumY;
                        if (localY < 0 || localY >= chunk.height()) {
                            continue;
                        }
                        BlockState existing = chunk.getBlock(localX, localY, localZ);
                        if (existing.equals(empty) || existing.block().settings().liquid()) {
                            continue;
                        }
                        if (existing.block().settings().solid()) {
                            chunk.setBlock(localX, localY, localZ, empty);
                        }
                    }
                }
            }
        }
    }

    private static void generateCanyons(
            World world,
            ChunkColumn chunk,
            DimensionSettings dimension,
            TerrainShape shape) {
        int minimumY = dimension.minY();
        int originX = chunk.chunkX() * 16;
        int originZ = chunk.chunkZ() * 16;
        double phase = (Math.floorMod(world.seed(), 100_003L)) * 0.0001;
        for (int localX = 0; localX < 16; localX++) {
            int worldX = originX + localX;
            for (int localZ = 0; localZ < 16; localZ++) {
                int worldZ = originZ + localZ;
                if (world.biomeAt(worldX, worldZ).settings().temperature() <= 0.15) {
                    continue;
                }
                double path = Math.sin((worldX + 38.0 * Math.sin(worldZ * 0.011 + phase)) / 42.0);
                double cross = Math.cos(worldZ * 0.007 + phase);
                if (Math.abs(path) > 0.035 + 0.015 * Math.abs(cross)) {
                    continue;
                }
                int topWorldY = shape.surfaceY(worldX, worldZ);
                int bottom = Math.max(minimumY + 2, topWorldY - 18);
                int start = Math.min(chunk.height() + minimumY - 2, topWorldY - 1);
                for (int worldY = start; worldY >= bottom; worldY--) {
                    int localY = worldY - minimumY;
                    if (localY <= 0 || localY >= chunk.height()) {
                        continue;
                    }
                    BlockState existing = chunk.getBlock(localX, localY, localZ);
                    if (existing.block().settings().liquid() || existing.equals(world.emptyState())) {
                        continue;
                    }
                    chunk.setBlock(localX, localY, localZ, world.emptyState());
                }
            }
        }
    }

    private static void generateLakes(
            World world,
            ChunkColumn chunk,
            DimensionSettings dimension,
            TerrainShape shape,
            Registry<Block> blocks,
            BlockState fluid) {
        int originX = chunk.chunkX() * 16;
        int originZ = chunk.chunkZ() * 16;
        int minimumY = dimension.minY();
        int cellSize = LAKE_CELL_CHUNKS * 16;
        int minCellX = Math.floorDiv(originX - 12, cellSize);
        int maxCellX = Math.floorDiv(originX + 27, cellSize);
        int minCellZ = Math.floorDiv(originZ - 12, cellSize);
        int maxCellZ = Math.floorDiv(originZ + 27, cellSize);
        for (int cellX = minCellX; cellX <= maxCellX; cellX++) {
            for (int cellZ = minCellZ; cellZ <= maxCellZ; cellZ++) {
                long hash = DeterministicRandom.mix(
                        world.seed()
                                ^ ((long) cellX * 0x9E3779B97F4A7C15L)
                                ^ ((long) cellZ * 0xC2B2AE3D27D4EB4FL)
                                ^ 0x1A4E5F6D7C8B9A01L);
                DeterministicRandom random = new DeterministicRandom(hash);
                int radius = 4 + random.nextInt(4);
                int centerX = cellX * cellSize + 12 + random.nextInt(cellSize - 24);
                int centerZ = cellZ * cellSize + 12 + random.nextInt(cellSize - 24);
                int lakeSurface = dimension.seaLevel();
                int minX = Math.max(originX, centerX - radius);
                int maxX = Math.min(originX + 15, centerX + radius);
                int minZ = Math.max(originZ, centerZ - radius);
                int maxZ = Math.min(originZ + 15, centerZ + radius);
                if (minX > maxX || minZ > maxZ) {
                    continue;
                }
                for (int worldX = minX; worldX <= maxX; worldX++) {
                    for (int worldZ = minZ; worldZ <= maxZ; worldZ++) {
                        int dx = worldX - centerX;
                        int dz = worldZ - centerZ;
                        if (dx * dx + dz * dz > radius * radius) {
                            continue;
                        }
                        int localX = worldX - originX;
                        int localZ = worldZ - originZ;
                        int topY = shape.surfaceY(worldX, worldZ);
                        if (topY <= lakeSurface + 1) {
                            continue;
                        }
                        int floorY = Math.max(minimumY + 2,
                                lakeSurface - 3 - (radius - Math.min(radius, (int) Math.sqrt(dx * dx + dz * dz))));
                        Biome biome = world.biomeAt(worldX, worldZ);
                        BlockState surface = blocks.get(biome.settings().surfaceBlock())
                                .map(Block::defaultState).orElse(world.emptyState());
                        replaceWaterColumn(chunk, world, minimumY, localX, localZ, topY, floorY, lakeSurface,
                                surface, fluid);
                    }
                }
            }
        }
    }

    private static void generateRivers(
            World world,
            ChunkColumn chunk,
            DimensionSettings dimension,
            TerrainShape shape,
            Registry<Block> blocks,
            BlockState fluid) {
        int originX = chunk.chunkX() * 16;
        int originZ = chunk.chunkZ() * 16;
        int minimumY = dimension.minY();
        double phase = (Math.floorMod(world.seed(), 100_003L)) * 0.0001;
        for (int localX = 0; localX < 16; localX++) {
            int worldX = originX + localX;
            for (int localZ = 0; localZ < 16; localZ++) {
                int worldZ = originZ + localZ;
                double center = 120.0 * Math.sin(worldZ * 0.008 + phase)
                        + 28.0 * Math.sin(worldZ * 0.021 + phase * 2.3);
                double distance = Math.abs(worldX - center);
                if (distance > 3.4) {
                    continue;
                }
                int topY = shape.surfaceY(worldX, worldZ);
                int riverSurface = dimension.seaLevel();
                if (topY <= riverSurface + 1) {
                    continue;
                }
                int floorY = Math.max(minimumY + 2, riverSurface - 3);
                Biome biome = world.biomeAt(worldX, worldZ);
                BlockState surface = blocks.get(biome.settings().surfaceBlock())
                        .map(Block::defaultState).orElse(world.emptyState());
                replaceWaterColumn(chunk, world, minimumY, localX, localZ, topY, floorY, riverSurface,
                        surface, fluid);
            }
        }
    }

    private static void replaceWaterColumn(
            ChunkColumn chunk,
            World world,
            int minimumY,
            int localX,
            int localZ,
            int topY,
            int floorY,
            int waterSurfaceY,
            BlockState floorState,
            BlockState fluid) {
        int clearTop = Math.min(world.maxYExclusive() - 1, topY + 10);
        for (int worldY = clearTop; worldY > waterSurfaceY; worldY--) {
            int localY = worldY - minimumY;
            if (localY >= 0 && localY < chunk.height()) {
                chunk.setBlock(localX, localY, localZ, world.emptyState());
            }
        }
        int floorLocalY = floorY - minimumY;
        if (floorLocalY < 1 || floorLocalY >= chunk.height()) {
            return;
        }
        chunk.setBlock(localX, floorLocalY, localZ, floorState);
        for (int worldY = Math.min(waterSurfaceY, chunk.height() + minimumY - 1);
             worldY > floorY;
             worldY--) {
            int localY = worldY - minimumY;
            if (localY >= 0 && localY < chunk.height()) {
                chunk.setBlock(localX, localY, localZ, fluid);
            }
        }
    }

    private static void generateFlora(
            World world,
            ChunkColumn chunk,
            DimensionSettings dimension,
            TerrainShape shape,
            Registry<Block> blocks,
            Config config,
            BlockState fluid) {
        int minimumY = dimension.minY();
        int originX = chunk.chunkX() * 16;
        int originZ = chunk.chunkZ() * 16;
        for (int localX = 0; localX < 16; localX++) {
            int worldX = originX + localX;
            for (int localZ = 0; localZ < 16; localZ++) {
                int worldZ = originZ + localZ;
                Biome biome = world.biomeAt(worldX, worldZ);
                ResourceLocation biomeId = world.registries().registry(Registries.BIOME)
                        .keyOf(biome).map(key -> key.location()).orElse(null);
                if (biomeId == null || !config.floraBiomes().contains(biomeId)) {
                    continue;
                }
                long seed = DeterministicRandom.mix(
                        world.seed()
                                ^ ((long) worldX * 0x9E3779B97F4A7C15L)
                                ^ ((long) worldZ * 0xC2B2AE3D27D4EB4FL)
                                ^ 0xF10A4A5EEDL);
                DeterministicRandom random = new DeterministicRandom(seed);
                if (random.nextInt(8) != 0) {
                    continue;
                }
                int topY = findTopSolid(chunk, world, minimumY, localX, localZ, shape.surfaceY(worldX, worldZ));
                if (topY < minimumY + 1 || topY + 1 >= world.maxYExclusive()) {
                    continue;
                }
                int topLocalY = topY - minimumY;
                if (topLocalY < 0 || topLocalY >= chunk.height() - 1) {
                    continue;
                }
                BlockState below = chunk.getBlock(localX, topLocalY, localZ);
                BlockState above = chunk.getBlock(localX, topLocalY + 1, localZ);
                Block groundBlock = blocks.get(biome.settings().surfaceBlock()).orElse(null);
                if (groundBlock == null || below.block() != groundBlock
                        || !below.block().settings().solid() || below.block().settings().liquid()
                        || !above.block().settings().replaceable()) {
                    continue;
                }
                ResourceLocation plantId = config.plants().get(random.nextInt(config.plants().size()));
                Block plant = blocks.get(plantId).orElse(null);
                if (plant == null) {
                    continue;
                }
                chunk.setBlock(localX, topLocalY + 1, localZ, plant.defaultState());
            }
        }
    }

    private static int findTopSolid(
            ChunkColumn chunk, World world, int minimumY, int localX, int localZ, int expectedTop) {
        // 从地形表面向下寻找地面，避免把树冠/树叶当作可种植表面。
        int start = Math.min(chunk.height() - 1, Math.max(0, expectedTop - minimumY));
        for (int localY = start; localY >= 0; localY--) {
            BlockState state = chunk.getBlock(localX, localY, localZ);
            if (!state.equals(world.emptyState()) && !state.block().settings().liquid()
                    && state.block().settings().solid()) {
                return localY + minimumY;
            }
        }
        return Integer.MIN_VALUE;
    }

    private static void generateIceSpikes(
            World world,
            ChunkColumn chunk,
            DimensionSettings dimension,
            TerrainShape shape,
            Registry<Block> blocks,
            Config config,
            BlockState fluid) {
        int minimumY = dimension.minY();
        int originX = chunk.chunkX() * 16;
        int originZ = chunk.chunkZ() * 16;
        Block ice = blocks.get(config.iceBlock()).orElse(null);
        Block packedIce = blocks.get(config.packedIceBlock()).orElse(null);
        if (ice == null || packedIce == null) {
            return;
        }
        for (int localX = 0; localX < 16; localX++) {
            int worldX = originX + localX;
            for (int localZ = 0; localZ < 16; localZ++) {
                int worldZ = originZ + localZ;
                Biome biome = world.biomeAt(worldX, worldZ);
                ResourceLocation biomeId = world.registries().registry(Registries.BIOME)
                        .keyOf(biome).map(key -> key.location()).orElse(null);
                if (biomeId == null || !config.iceSpikeBiomes().contains(biomeId)) {
                    continue;
                }
                long seed = DeterministicRandom.mix(
                        world.seed()
                                ^ ((long) worldX * 0x94D049BB133111EBL)
                                ^ ((long) worldZ * 0xBF58476D1CE4E5B9L)
                                ^ 0x1CE5F1CE5L);
                DeterministicRandom random = new DeterministicRandom(seed);
                if (random.nextInt(48) != 0) {
                    continue;
                }
                int topY = findTopSolid(chunk, world, minimumY, localX, localZ, shape.surfaceY(worldX, worldZ));
                if (topY < minimumY + 2 || topY + 12 >= world.maxYExclusive()) {
                    continue;
                }
                int localY = topY - minimumY;
                if (localY < 0 || localY >= chunk.height()) {
                    continue;
                }
                int height = 4 + random.nextInt(6);
                for (int offset = 1; offset <= height && localY + offset < chunk.height(); offset++) {
                    chunk.setBlock(localX, localY + offset, localZ,
                            offset == height ? ice.defaultState() : packedIce.defaultState());
                }
            }
        }
    }
}
