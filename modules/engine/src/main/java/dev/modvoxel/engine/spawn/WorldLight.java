package dev.modvoxel.engine.spawn;

import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.engine.world.World;

import java.util.Objects;

/**
 * 内容无关的确定性世界光照近似：天空光由时间刻与遮挡列决定，方块光由附近的自发光方块决定。
 * 所有查询只读取已加载区块，永不会生成区块。
 */
public final class WorldLight {

    public static final int DAY_LENGTH_TICKS = 24_000;
    public static final int MAX_LIGHT = 15;
    private static final int MAX_SKY_SCAN = 64;
    private static final int BLOCK_LIGHT_RADIUS = 2;

    private WorldLight() {
    }

    /** 当前全局白昼强度，范围 {@code [0, 15]}，正午为 15、午夜为 0。 */
    public static int daylightLevel(World world) {
        Objects.requireNonNull(world, "world");
        long phase = Math.floorMod(world.timeOfDay(), DAY_LENGTH_TICKS);
        double factor = Math.max(0.0,
                Math.sin(2.0 * Math.PI * phase / (double) DAY_LENGTH_TICKS));
        return Math.max(0, Math.min(MAX_LIGHT, (int) Math.round(MAX_LIGHT * factor)));
    }

    /** 位置处的天空光；被不透明方块遮挡时为 0。 */
    public static int skyLight(World world, int x, int y, int z) {
        Objects.requireNonNull(world, "world");
        if (!world.containsY(y) || !world.isChunkLoaded(x >> 4, z >> 4)) {
            return 0;
        }
        int limit = Math.min(world.maxYExclusive() - 1, y + MAX_SKY_SCAN);
        for (int scanY = limit; scanY > y; scanY--) {
            BlockState state = world.getLoadedBlockStateOrNull(x, scanY, z);
            if (state == null) {
                return 0;
            }
            if (state.block().settings().opaque()) {
                return 0;
            }
        }
        return daylightLevel(world);
    }

    /** 附近自发光方块贡献的方块光。 */
    public static int blockLight(World world, int x, int y, int z) {
        Objects.requireNonNull(world, "world");
        int best = 0;
        for (int dy = -BLOCK_LIGHT_RADIUS; dy <= BLOCK_LIGHT_RADIUS; dy++) {
            int sampleY = y + dy;
            if (!world.containsY(sampleY)) {
                continue;
            }
            for (int dx = -BLOCK_LIGHT_RADIUS; dx <= BLOCK_LIGHT_RADIUS; dx++) {
                for (int dz = -BLOCK_LIGHT_RADIUS; dz <= BLOCK_LIGHT_RADIUS; dz++) {
                    int distance = Math.abs(dx) + Math.abs(dy) + Math.abs(dz);
                    if (distance > BLOCK_LIGHT_RADIUS) {
                        continue;
                    }
                    BlockState state = world.getLoadedBlockStateOrNull(x + dx, sampleY, z + dz);
                    if (state == null) {
                        continue;
                    }
                    int emission = state.block().settings().lightEmission();
                    int light = emission - distance;
                    if (light > best) {
                        best = light;
                    }
                }
            }
        }
        return Math.max(0, Math.min(MAX_LIGHT, best));
    }

    /** 位置处的综合光照（天空光与方块光最大值）。 */
    public static int lightAt(World world, int x, int y, int z) {
        return Math.max(skyLight(world, x, y, z), blockLight(world, x, y, z));
    }
}
