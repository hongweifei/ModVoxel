package dev.modvoxel.engine.world;

import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.BlockProperty;
import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.content.Fluid;
import dev.modvoxel.api.content.FluidSettings;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.api.registry.RegistryAccess;
import dev.modvoxel.engine.fluid.FluidState;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 已验证方块-to-流体绑定，并且对于 {@link World}，每状态 {@link FluidState} 缓存是不可变的。
 *
 * <p>发动机内部。注册表查找图在构造后是不可变的；对于查询流体元数据的快照/工作线程来说，每个状态缓存是并发且安全的。只有液体方块绑定到已注册的 {@link Fluid} 才会产生 {@link FluidState}；未注册的液体方块不会产生状态，并且会被接触和物理查询忽略。</p>
 */
final class WorldFluidStates {

    private final Map<Block, Fluid> fluidsByBlock;
    private final ConcurrentHashMap<BlockState, FluidState> stateCache = new ConcurrentHashMap<>();

    WorldFluidStates(RegistryAccess registries, Registry<Block> blocks) {
        Map<Block, Fluid> fluidMap = new LinkedHashMap<>();
        Registry<Fluid> fluidRegistry = registries.registry(Registries.FLUID);
        for (Fluid fluid : fluidRegistry.values()) {
            Block block = blocks.get(fluid.block()).orElseThrow(() -> new NoSuchElementException(
                    "Fluid references unregistered block '" + fluid.block() + "'"));
            if (!block.settings().liquid()) {
                throw new IllegalStateException(
                        "Fluid block '" + fluid.block() + "' must declare liquid(true)");
            }
            Fluid previous = fluidMap.put(block, fluid);
            if (previous != null) {
                throw new IllegalStateException(
                        "Block '" + fluid.block() + "' is bound to multiple fluids");
            }
        }
        this.fluidsByBlock = Map.copyOf(fluidMap);
    }

    Optional<Fluid> fluidFor(Block block) {
        Objects.requireNonNull(block, "block");
        return Optional.ofNullable(fluidsByBlock.get(block));
    }

    /**
     * 缓存混凝土方块状态的流体状态，或当方块不是液体或没有注册 {@link Fluid} 时缓存 null。
     */
    FluidState fluidStateOrNull(BlockState state) {
        Objects.requireNonNull(state, "state");
        if (!state.block().settings().liquid()) {
            return null;
        }
        FluidState cached = stateCache.get(state);
        if (cached != null) {
            return cached;
        }
        Fluid fluid = fluidsByBlock.get(state.block());
        if (fluid == null) {
            return null;
        }
        FluidSettings fluidSettings = fluid.settings();
        int level = fluidSettings.sourceLevel();
        Optional<BlockProperty<?>> levelProperty =
                state.block().property(fluidSettings.levelPropertyName());
        if (levelProperty.isPresent() && levelProperty.get().valueType().equals(Integer.class)) {
            @SuppressWarnings("unchecked")
            BlockProperty<Integer> property = (BlockProperty<Integer>) levelProperty.get();
            level = state.get(property);
        }
        if (level < 1) {
            level = 1;
        }
        boolean falling = false;
        Optional<BlockProperty<?>> fallingProperty =
                state.block().property(fluidSettings.fallingPropertyName());
        if (fallingProperty.isPresent() && fallingProperty.get().valueType().equals(Boolean.class)) {
            @SuppressWarnings("unchecked")
            BlockProperty<Boolean> property = (BlockProperty<Boolean>) fallingProperty.get();
            falling = state.get(property);
        }
        double surfaceHeight = falling
                ? 1.0
                : Math.min(1.0, level / (double) (fluidSettings.sourceLevel() + 1));
        FluidState created = new FluidState(fluid, state, level, falling, surfaceHeight);
        FluidState previous = stateCache.putIfAbsent(state, created);
        return previous == null ? created : previous;
    }
}
