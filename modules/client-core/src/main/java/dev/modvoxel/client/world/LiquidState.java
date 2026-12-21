package dev.modvoxel.client.world;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.content.Fluid;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.client.scene.LiquidViewState;
import dev.modvoxel.engine.world.ChunkColumn;
import dev.modvoxel.engine.world.World;

import java.util.Objects;
import java.util.Optional;

/**
 * 从 {@link dev.modvoxel.api.content.BlockSettings#liquid()} 和可选的状态属性 {@code level}（整数 {@code 1..8}，默认 {@code 8}）和 {@code falling}（布尔值，默认 {@code false}）派生的通用液体元数据。没有引用具体的方块 id。
 */
public final class LiquidState {

    /** 方块单元内的最大液面高度。 */
    public static final float FULL_HEIGHT = 0.875f;

    private LiquidState() {
    }

    public static boolean isLiquid(BlockState state) {
        return state != null && state.block().settings().liquid();
    }

    /** 来自规范 {@code level} 属性的 {@code [1, 8]} 中的流动级别。 */
    public static int level(BlockState state) {
        return level(state, "level");
    }

    /** 来自流体声明的属性名称的 {@code [1, 8]} 中的流动级别。 */
    public static int level(BlockState state, String propertyName) {
        if (state == null) {
            return 8;
        }
        Object value = state.values().get(Objects.requireNonNull(propertyName, "propertyName"));
        if (value instanceof Number number) {
            int level = number.intValue();
            return Math.max(1, Math.min(8, level));
        }
        return 8;
    }

    /** 当状态声明脱离规范的 {@code falling} 属性时为真。 */
    public static boolean falling(BlockState state) {
        return falling(state, "falling");
    }

    /** 当状态使用流体声明的属性名称声明掉落时为 true。 */
    public static boolean falling(BlockState state, String propertyName) {
        if (state == null) {
            return false;
        }
        Object value = state.values().get(Objects.requireNonNull(propertyName, "propertyName"));
        if (value instanceof Boolean bool) {
            return bool;
        }
        return value != null && "true".equalsIgnoreCase(value.toString());
    }

    /**
     * 使用规范 {@code level}/{@code falling} 属性的方块单元内的表面高度：源/满级 8 且下降柱达到 {@link #FULL_HEIGHT}；流动水平 {@code n} 达到 {@code FULL_HEIGHT * n / 8}。
     */
    public static float surfaceHeight(BlockState state) {
        return surfaceHeight(state, "level", "falling");
    }

    /** 使用流体声明的水平/下降属性名称的表面高度。 */
    public static float surfaceHeight(BlockState state, String levelProperty, String fallingProperty) {
        if (!isLiquid(state)) {
            return 0.0f;
        }
        if (falling(state, fallingProperty)) {
            return FULL_HEIGHT;
        }
        return FULL_HEIGHT * (level(state, levelProperty) / 8.0f);
    }

    /**
     * 用于对液体单元的侧壁进行网格划分的高度。正上方具有相同液体的液体单元是一个连续柱的一部分：其壁延伸到整个方块高度，因此堆叠表面高度（0.875）单元之间不存在 0.125
     * 宽的间隙；只有列的顶部单元保持表面高度。如果没有上面的相同液体方块，则等于 {@link #surfaceHeight(BlockState)}。
     */
    public static float effectiveSurfaceHeight(BlockState state, BlockState above) {
        return effectiveSurfaceHeight(state, above, "level", "falling");
    }

    /** 使用流体声明的水平/下降属性名称的有效列高。 */
    public static float effectiveSurfaceHeight(
            BlockState state, BlockState above, String levelProperty, String fallingProperty) {
        if (!isLiquid(state)) {
            return 0.0f;
        }
        return sameLiquid(state, above) ? 1.0f : surfaceHeight(state, levelProperty, fallingProperty);
    }

    /** 当两种状态属于同一种液体方块时为真。 */
    public static boolean sameLiquid(BlockState first, BlockState second) {
        return isLiquid(first) && isLiquid(second) && first.block() == second.block();
    }

    /**
     * 使用眼睛下方加载的区块解析相机眼睛处的活动液体视图。读取 {@code synchronized(world)} 下的区块而不触发世界生成。当眼睛不在其有效表面下方的液体内时返回 {@link LiquidViewState#NONE}（堆叠柱将下部单元格延伸至完整高度）。
     */
    public static LiquidViewState viewAt(World world, BlockVisuals visuals, Vec3 eye) {
        java.util.Objects.requireNonNull(world, "world");
        java.util.Objects.requireNonNull(visuals, "visuals");
        java.util.Objects.requireNonNull(eye, "eye");
        int x = (int) Math.floor(eye.x());
        int y = (int) Math.floor(eye.y());
        int z = (int) Math.floor(eye.z());
        synchronized (world) {
            if (!world.containsY(y)) {
                return LiquidViewState.NONE;
            }
            int chunkX = Math.floorDiv(x, 16);
            int chunkZ = Math.floorDiv(z, 16);
            Optional<ChunkColumn> loaded = world.getLoadedChunk(chunkX, chunkZ);
            if (loaded.isEmpty()) {
                return LiquidViewState.NONE;
            }
            int localX = Math.floorMod(x, 16);
            int localZ = Math.floorMod(z, 16);
            int localY = y - world.minY();
            BlockState state = loaded.get().getBlock(localX, localY, localZ);
            if (!isLiquid(state)) {
                return LiquidViewState.NONE;
            }
            BlockState above = world.containsY(y + 1) && localY + 1 < world.height()
                    ? loaded.get().getBlock(localX, localY + 1, localZ)
                    : null;
            ResourceLocation blockId = visuals.shape(state).blockId();
            Fluid fluid = LiquidAppearance.findFluid(world.registries().registry(Registries.FLUID), blockId);
            String levelProperty = fluid == null ? "level" : fluid.settings().levelPropertyName();
            String fallingProperty = fluid == null ? "falling" : fluid.settings().fallingPropertyName();
            float surfaceHeight = effectiveSurfaceHeight(state, above, levelProperty, fallingProperty);
            float depth = (y + surfaceHeight) - (float) eye.y();
            if (depth <= 1.0e-4f) {
                return LiquidViewState.NONE;
            }
            LiquidAppearance appearance = LiquidAppearance.forBlock(state.block(), fluid, blockId);
            float strength = Math.min(1.0f, depth / LiquidViewState.SURFACE_BLEND_DEPTH);
            return LiquidViewState.submerged(appearance, strength);
        }
    }
}
