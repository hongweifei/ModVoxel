package dev.modvoxel.engine.worldgen;

import dev.modvoxel.api.content.DimensionSettings;
import dev.modvoxel.engine.math.FractalNoise2D;
import dev.modvoxel.engine.math.ValueNoise2D;
import dev.modvoxel.engine.world.World;

import java.util.Arrays;

/**
 * 确定性地形高度函数由默认生成阶段共享，因此地形、表面和装饰都与每列的地面高度一致。
 */
final class TerrainShape {

    private static final double FREQUENCY = 1.0 / 96.0;
    private static final int OCTAVES = 4;
    private static final double AMPLITUDE = 18.0;
    private static final int BASE_ABOVE_SEA = 4;

    private final DimensionSettings dimension;
    private final FractalNoise2D noise;
    private final int minimumY;
    private final int maximumY;
    private int cachedChunkX = Integer.MIN_VALUE;
    private int cachedChunkZ = Integer.MIN_VALUE;
    private final int[] cachedHeights = new int[256];
    private final boolean[] cachedValid = new boolean[256];

    private static final ThreadLocal<ShapeCache> CACHE = ThreadLocal.withInitial(ShapeCache::new);

    private static final class ShapeCache {
        private boolean valid;
        private long seed;
        private int minY;
        private int maxYExclusive;
        private int seaLevel;
        private TerrainShape shape;
    }

    static TerrainShape forWorld(World world) {
        DimensionSettings dimension = world.dimension().settings();
        ShapeCache cache = CACHE.get();
        if (cache.valid
                && cache.seed == world.seed()
                && cache.minY == dimension.minY()
                && cache.maxYExclusive == dimension.maxYExclusive()
                && cache.seaLevel == dimension.seaLevel()) {
            return cache.shape;
        }
        TerrainShape shape = new TerrainShape(world.seed(), dimension);
        cache.valid = true;
        cache.seed = world.seed();
        cache.minY = dimension.minY();
        cache.maxYExclusive = dimension.maxYExclusive();
        cache.seaLevel = dimension.seaLevel();
        cache.shape = shape;
        return shape;
    }

    TerrainShape(long seed, DimensionSettings dimension) {
        this.dimension = dimension;
        this.noise = new FractalNoise2D(
                new ValueNoise2D(seed ^ 0x5DEECE66DL),
                OCTAVES,
                FREQUENCY,
                2.0,
                0.5);
        this.minimumY = dimension.minY() + 1;
        this.maximumY = dimension.maxYExclusive() - 1;
    }

    /** 列中最高的实体世界 Y，严格夹紧在尺寸内。 */
    int surfaceY(int worldX, int worldZ) {
        int chunkX = worldX >> 4;
        int chunkZ = worldZ >> 4;
        if (chunkX != cachedChunkX || chunkZ != cachedChunkZ) {
            cachedChunkX = chunkX;
            cachedChunkZ = chunkZ;
            Arrays.fill(cachedValid, false);
        }
        int index = ((worldX & 15) << 4) | (worldZ & 15);
        if (cachedValid[index]) {
            return cachedHeights[index];
        }
        double sample = noise.sample(worldX + 0.5, worldZ + 0.5);
        long raised = Math.round(sample * AMPLITUDE) + dimension.seaLevel() + BASE_ABOVE_SEA;
        int clamped = (int) Math.max(minimumY, Math.min(maximumY, raised));
        cachedHeights[index] = clamped;
        cachedValid[index] = true;
        return clamped;
    }
}
