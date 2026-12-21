package dev.modvoxel.client.world;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.content.Fluid;
import dev.modvoxel.api.content.FluidSettings;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.client.scene.LiquidViewState;
import dev.modvoxel.engine.fluid.FluidState;
import dev.modvoxel.engine.world.ChunkColumn;
import dev.modvoxel.engine.world.World;

import java.util.Objects;
import java.util.Optional;

/**
 * 从 {@link dev.modvoxel.api.content.BlockSettings#liquid()} 和可选的状态属性 {@code level}（整数 {@code 1..8}，默认 {@code 8}）和 {@code falling}（布尔值，默认 {@code false}）派生的通用液体元数据。没有引用具体的方块 id。
 */
public final class LiquidState {

    /** 下落液柱占满方块单元时的表面高度。 */
    public static final float FULL_HEIGHT = 1.0f;

    /** 未声明 {@link FluidSettings#sourceLevel()} 时的默认源级别。 */
    private static final int DEFAULT_SOURCE_LEVEL = 8;

    private LiquidState() {
    }

    public static boolean isLiquid(BlockState state) {
        return state != null && state.block().settings().liquid();
    }

    /**
     * 以 engine 的 {@link FluidState} 为准计算方块单元的视觉/碰撞表面高度；下落柱占满单元，水平流动按
     * {@code level / (sourceLevel + 1)} 递减。未注册流体的液体回退到默认源级别与 {@code level}/{@code falling} 属性。
     */
    public static float surfaceHeight(BlockState state, Fluid fluid) {
        if (!isLiquid(state)) {
            return 0.0f;
        }
        if (fluid == null) {
            return surfaceHeight(state);
        }
        FluidSettings settings = fluid.settings();
        return surfaceHeight(state, settings.sourceLevel(),
                settings.levelPropertyName(), settings.fallingPropertyName());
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
     * 使用规范 {@code level}/{@code falling} 属性的方块单元表面高度：下落柱达到 {@link #FULL_HEIGHT}，水平流动为
     * {@code min(1, level / (sourceLevel + 1))}，与 engine {@link FluidState} 的视觉/碰撞高度一致。
     */
    public static float surfaceHeight(BlockState state) {
        return surfaceHeight(state, DEFAULT_SOURCE_LEVEL, "level", "falling");
    }

    /** 使用流体声明的水平/下降属性名称与默认源级别的表面高度。 */
    public static float surfaceHeight(BlockState state, String levelProperty, String fallingProperty) {
        return surfaceHeight(state, DEFAULT_SOURCE_LEVEL, levelProperty, fallingProperty);
    }

    /** 使用流体声明的源级别、水平/下降属性名称的表面高度。 */
    public static float surfaceHeight(
            BlockState state, int sourceLevel, String levelProperty, String fallingProperty) {
        if (!isLiquid(state)) {
            return 0.0f;
        }
        Objects.requireNonNull(levelProperty, "levelProperty");
        Objects.requireNonNull(fallingProperty, "fallingProperty");
        if (sourceLevel < 1) {
            throw new IllegalArgumentException("sourceLevel must be positive, got " + sourceLevel);
        }
        if (falling(state, fallingProperty)) {
            return FULL_HEIGHT;
        }
        int level = fluidLevel(state, levelProperty, sourceLevel);
        return (float) Math.min(1.0, level / (double) (sourceLevel + 1));
    }

    /** 从 engine {@link FluidState} 读取已解析的液体表面高度。 */
    public static float surfaceHeight(FluidState fluidState) {
        return fluidState == null || !isLiquid(fluidState.blockState())
                ? 0.0f : (float) fluidState.surfaceHeight();
    }

    /** 使用流体声明的属性名称读取下落状态；未注册流体使用规范属性。 */
    public static boolean falling(BlockState state, Fluid fluid) {
        if (state == null) {
            return false;
        }
        String fallingProperty = fluid == null ? "falling" : fluid.settings().fallingPropertyName();
        return falling(state, fallingProperty);
    }

    /** 使用流体声明的属性名称与源级别读取流体级别。 */
    public static int fluidLevel(BlockState state, Fluid fluid) {
        FluidSettings settings = fluid == null ? null : fluid.settings();
        int sourceLevel = settings == null ? DEFAULT_SOURCE_LEVEL : settings.sourceLevel();
        String levelProperty = settings == null ? "level" : settings.levelPropertyName();
        return fluidLevel(state, levelProperty, sourceLevel);
    }

    /** 从声明属性读取流体级别，缺少对应整数属性时回退到流体源级别。 */
    public static int fluidLevel(BlockState state, String propertyName, int fallback) {
        Objects.requireNonNull(propertyName, "propertyName");
        if (state == null) {
            return Math.max(1, fallback);
        }
        Object value = state.values().get(propertyName);
        if (value instanceof Number number) {
            return Math.max(1, number.intValue());
        }
        return Math.max(1, fallback);
    }

    /**
     * 用于对液体单元的侧壁进行网格划分的高度。正上方具有相同液体的液体单元是一个连续柱的一部分：其壁延伸到整个方块高度，因此堆叠单元之间不存在垂直间隙；
     * 只有列的顶部单元保持表面高度。如果没有上面的相同液体方块，则等于 {@link #surfaceHeight(BlockState)}。
     */
    public static float effectiveSurfaceHeight(BlockState state, BlockState above) {
        return effectiveSurfaceHeight(state, above, DEFAULT_SOURCE_LEVEL, "level", "falling");
    }

    /** 使用流体声明的水平/下降属性名称的有效列高。 */
    public static float effectiveSurfaceHeight(
            BlockState state, BlockState above, String levelProperty, String fallingProperty) {
        return effectiveSurfaceHeight(state, above, DEFAULT_SOURCE_LEVEL, levelProperty, fallingProperty);
    }

    /** 使用流体声明的源级别与水平/下降属性名称的有效列高。 */
    public static float effectiveSurfaceHeight(
            BlockState state, BlockState above, int sourceLevel,
            String levelProperty, String fallingProperty) {
        if (!isLiquid(state)) {
            return 0.0f;
        }
        return sameLiquid(state, above) ? 1.0f : surfaceHeight(state, sourceLevel, levelProperty, fallingProperty);
    }

    /** 使用 engine {@link FluidState} 的有效列高；同种液体上方仍有液体时延伸至完整方块高度。 */
    public static float effectiveSurfaceHeight(FluidState fluidState, BlockState above) {
        if (fluidState == null || !isLiquid(fluidState.blockState())) {
            return 0.0f;
        }
        return sameLiquid(fluidState.blockState(), above) ? 1.0f : (float) fluidState.surfaceHeight();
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
            float surfaceHeight = surfaceHeightFor(world, state, above, fluid);
            float depth = (y + surfaceHeight) - (float) eye.y();
            if (depth <= 1.0e-4f) {
                return LiquidViewState.NONE;
            }
            LiquidAppearance appearance = LiquidAppearance.forBlock(state.block(), fluid, blockId);
            float strength = Math.min(1.0f, depth / LiquidViewState.SURFACE_BLEND_DEPTH);
            return LiquidViewState.submerged(appearance, strength);
        }
    }

    /**
     * 探测眼睛附近液面的有符号偏移：正值为表面以下深度，负值为表面以上距离。
     * 仅用于水面附近的滞回过渡；附近没有液体或区块未加载时返回 {@link Float#NaN}。
     */
    public static float surfaceOffsetNear(World world, BlockVisuals visuals, Vec3 eye, float aboveMargin) {
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(visuals, "visuals");
        Objects.requireNonNull(eye, "eye");
        if (!Float.isFinite(aboveMargin) || aboveMargin <= 0.0f) {
            return Float.NaN;
        }
        int x = (int) Math.floor(eye.x());
        int z = (int) Math.floor(eye.z());
        int topY = (int) Math.floor(eye.y());
        int bottomY = (int) Math.floor(eye.y() - aboveMargin);
        synchronized (world) {
            int chunkX = Math.floorDiv(x, 16);
            int chunkZ = Math.floorDiv(z, 16);
            Optional<ChunkColumn> loaded = world.getLoadedChunk(chunkX, chunkZ);
            if (loaded.isEmpty()) {
                return Float.NaN;
            }
            int localX = Math.floorMod(x, 16);
            int localZ = Math.floorMod(z, 16);
            for (int y = topY; y >= bottomY; y--) {
                if (!world.containsY(y)) {
                    continue;
                }
                int localY = y - world.minY();
                if (localY < 0 || localY >= world.height()) {
                    continue;
                }
                BlockState state = loaded.get().getBlock(localX, localY, localZ);
                if (!isLiquid(state)) {
                    continue;
                }
                BlockState above = world.containsY(y + 1) && localY + 1 < world.height()
                        ? loaded.get().getBlock(localX, localY + 1, localZ)
                        : null;
                ResourceLocation blockId = visuals.shape(state).blockId();
                Fluid fluid = LiquidAppearance.findFluid(world.registries().registry(Registries.FLUID), blockId);
                float surfaceHeight = surfaceHeightFor(world, state, above, fluid);
                return (y + surfaceHeight) - (float) eye.y();
            }
        }
        return Float.NaN;
    }

    private static float surfaceHeightFor(World world, BlockState state, BlockState above, Fluid fluid) {
        FluidState fluidState = world.fluidStateOrNull(state);
        if (fluidState != null) {
            return effectiveSurfaceHeight(fluidState, above);
        }
        String levelProperty = fluid == null ? "level" : fluid.settings().levelPropertyName();
        String fallingProperty = fluid == null ? "falling" : fluid.settings().fallingPropertyName();
        int sourceLevel = fluid == null ? DEFAULT_SOURCE_LEVEL : fluid.settings().sourceLevel();
        return effectiveSurfaceHeight(state, above, sourceLevel, levelProperty, fallingProperty);
    }
}
