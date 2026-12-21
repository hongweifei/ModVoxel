package dev.modvoxel.mods.base;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.BlockProperty;
import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.api.math.Direction;
import dev.modvoxel.api.mod.ModContext;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.engine.block.BlockStateChangeFastEvent;
import dev.modvoxel.engine.world.World;

import java.util.Objects;

/**
 * 基地模组的水和熔岩流体之间的确定性相互作用。引擎提供通用的流体事件和方块状态变化；此内容规则监视已更改的流体单元格，并根据流体' 源/流动状态转换相邻单元格：
 * <ul>
 * <li>接触任何水的熔岩源在转换后的单元中会变成黑曜石</li>
 * <li>流动的熔岩接触水源就会变成石头</li>
 * <li>流动的熔岩接触流动的水就变成了鹅卵石</li>
 * </ul>
 * 转换后的单元格是未更改的邻居单元格；因此，对于所得到的状态对来说，放置是与顺序无关的。
 */
final class FluidInteractions {

    private final Block waterBlock;
    private final Block lavaBlock;
    private final ResourceLocation stoneId;
    private final ResourceLocation cobblestoneId;
    private final ResourceLocation obsidianId;
    private final BlockProperty<Integer> levelProperty;
    private final BlockProperty<Boolean> fallingProperty;
    private final int sourceLevel;

    private FluidInteractions(
            Block waterBlock,
            Block lavaBlock,
            ResourceLocation stoneId,
            ResourceLocation cobblestoneId,
            ResourceLocation obsidianId) {
        this.waterBlock = Objects.requireNonNull(waterBlock, "waterBlock");
        this.lavaBlock = Objects.requireNonNull(lavaBlock, "lavaBlock");
        this.stoneId = Objects.requireNonNull(stoneId, "stoneId");
        this.cobblestoneId = Objects.requireNonNull(cobblestoneId, "cobblestoneId");
        this.obsidianId = Objects.requireNonNull(obsidianId, "obsidianId");
        this.levelProperty = intProperty(waterBlock, BaseMod.WATER_LEVEL_PROPERTY);
        this.fallingProperty = boolProperty(waterBlock, BaseMod.WATER_FALLING_PROPERTY);
        requireProperty(lavaBlock, levelProperty);
        requireProperty(lavaBlock, fallingProperty);
        this.sourceLevel = levelProperty.values().stream().mapToInt(Integer::intValue).max().orElse(8);
    }

    static void registerEvents(
            ModContext context,
            Block waterBlock,
            Block lavaBlock,
            ResourceLocation stone,
            ResourceLocation cobblestone,
            ResourceLocation obsidian) {
        Objects.requireNonNull(context, "context");
        FluidInteractions interactions = new FluidInteractions(
                waterBlock, lavaBlock, stone, cobblestone, obsidian);
        context.events().subscribe(BlockStateChangeFastEvent.class, interactions::onStateChanged);
    }

    private void onStateChanged(BlockStateChangeFastEvent event) {
        BlockState changed = event.newState();
        boolean isWater = changed.block() == waterBlock;
        boolean isLava = changed.block() == lavaBlock;
        if (!isWater && !isLava) {
            return;
        }
        World world = event.world();
        int positionX = event.x();
        int positionY = event.y();
        int positionZ = event.z();
        Block other = isWater ? lavaBlock : waterBlock;
        for (Direction direction : Direction.values()) {
            int x = positionX + direction.stepX();
            int y = positionY + direction.stepY();
            int z = positionZ + direction.stepZ();
            if (!world.containsY(y)) {
                continue;
            }
            BlockState neighbor = world.getLoadedBlockStateOrNull(x, y, z);
            if (neighbor == null || neighbor.block() != other) {
                continue;
            }
            BlockState lavaState = isLava ? changed : neighbor;
            BlockState waterState = isWater ? changed : neighbor;
            Block replacement = reaction(world, lavaState, waterState);
            world.setBlockState(x, y, z, replacement.defaultState());
        }
    }

    private Block reaction(World world, BlockState lavaState, BlockState waterState) {
        Registry<Block> blocks = world.registries().registry(Registries.BLOCK);
        if (isSource(lavaState)) {
            return blocks.getOrThrow(obsidianId);
        }
        if (isSource(waterState)) {
            return blocks.getOrThrow(stoneId);
        }
        return blocks.getOrThrow(cobblestoneId);
    }

    private boolean isSource(BlockState state) {
        return state.get(levelProperty) == sourceLevel && !state.get(fallingProperty);
    }

    @SuppressWarnings("unchecked")
    private static BlockProperty<Integer> intProperty(Block block, String name) {
        BlockProperty<?> property = block.property(name).orElseThrow(() ->
                new IllegalArgumentException("Block " + block + " has no property '" + name + "'"));
        if (!property.valueType().equals(Integer.class)) {
            throw new IllegalArgumentException("Property '" + name + "' must be an integer property");
        }
        return (BlockProperty<Integer>) property;
    }

    @SuppressWarnings("unchecked")
    private static BlockProperty<Boolean> boolProperty(Block block, String name) {
        BlockProperty<?> property = block.property(name).orElseThrow(() ->
                new IllegalArgumentException("Block " + block + " has no property '" + name + "'"));
        if (!property.valueType().equals(Boolean.class)) {
            throw new IllegalArgumentException("Property '" + name + "' must be a boolean property");
        }
        return (BlockProperty<Boolean>) property;
    }

    private static void requireProperty(Block block, BlockProperty<?> property) {
        if (!block.property(property.name()).orElseThrow(() ->
                new IllegalArgumentException("Block " + block + " has no property '" + property.name() + "'"))
                .equals(property)) {
            throw new IllegalArgumentException("Block " + block + " property '" + property.name()
                    + "' differs from the shared fluid property");
        }
    }
}
