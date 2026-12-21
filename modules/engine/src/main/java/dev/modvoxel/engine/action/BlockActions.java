package dev.modvoxel.engine.action;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.BlockEntityType;
import dev.modvoxel.api.content.BlockSettings;
import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.content.EntityType;
import dev.modvoxel.api.content.Item;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.content.LootTable;
import dev.modvoxel.api.content.ToolClass;
import dev.modvoxel.api.content.ToolSpec;
import dev.modvoxel.api.event.EventBus;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.engine.block.BlockEntity;
import dev.modvoxel.engine.block.BlockUseEvent;
import dev.modvoxel.engine.block.StationInteractions;
import dev.modvoxel.engine.enchant.EnchantmentRuntime;
import dev.modvoxel.engine.entity.ItemDrops;
import dev.modvoxel.engine.experience.ExperienceOrbs;
import dev.modvoxel.engine.inventory.Container;
import dev.modvoxel.engine.inventory.Inventory;
import dev.modvoxel.engine.loot.LootTableRoller;
import dev.modvoxel.engine.math.DeterministicRandom;
import dev.modvoxel.engine.math.RandomSource;
import dev.modvoxel.engine.world.World;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * 模组-内容驱动方块放置和破坏动作。
 *
 * <p>物品选择与 {@code ItemSettings.placeableBlock} 进行放置。方块从他们的战利品桌子上产生掉落物；如果方块声明了必需的工具，则除非提供的工具匹配，否则 drop 为空。世界的事件巴士上的休息和就座事件可以取消。</p>
 */
public final class BlockActions {

    private BlockActions() {
    }

    /**
     * 判断放置目标格是否可被新方块替换。
     *
     * <p>可替换方块（空气、草等）和所有液体方块都可放置替换；液体的源状态与流动状态均为
     * {@code liquid(true)}，无需额外声明 {@code replaceable}。放置后原液体单元被新方块占据，
     * 流体模拟会按状态变化重新调度相邻流体。</p>
     */
    public static boolean canReplaceForPlacement(BlockState state) {
        Objects.requireNonNull(state, "state");
        BlockSettings settings = state.block().settings();
        return settings.replaceable() || settings.liquid();
    }

    /**
     * 将库存槽位中的可放置物品放置在可替换位置（包括水、熔岩等液体单元）。
     *
     * @return true 如果放置了方块并且消耗了一个物品
     */
    public static boolean tryPlace(
            World world,
            EventBus events,
            Inventory inventory,
            int inventorySlot,
            BlockPos position) {
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(events, "events");
        Objects.requireNonNull(inventory, "inventory");
        Objects.requireNonNull(position, "position");

        ItemStack held = inventory.getStack(inventorySlot);
        if (held.isEmpty()) {
            return false;
        }
        Optional<ResourceLocation> placeableId = held.item().settings().placeableBlock();
        if (placeableId.isEmpty()) {
            return false;
        }
        Registry<Block> blocks = world.registries().registry(Registries.BLOCK);
        Block block = blocks.get(placeableId.get()).orElseThrow(() -> new IllegalStateException(
                "Item in slot " + inventorySlot + " references unregistered block '" + placeableId.get() + "'"));

        BlockState previous = world.getBlockState(position);
        if (!canReplaceForPlacement(previous)) {
            return false;
        }
        BlockState placed = block.defaultState();
        if (placed.equals(previous)) {
            return false;
        }
        BlockPlaceEvent event = new BlockPlaceEvent(world, position, previous, placed, held);
        events.post(event);
        if (event.isCanceled()) {
            return false;
        }
        BlockState current = world.getBlockState(position);
        if (!current.equals(previous) || !canReplaceForPlacement(current)) {
            return false;
        }
        if (placed.block().settings().blockEntityType().isPresent()) {
            ResourceLocation blockEntityTypeId = placed.block().settings().blockEntityType().get();
            Registry<BlockEntityType> blockEntityTypes = world.registries().registry(Registries.BLOCK_ENTITY_TYPE);
            blockEntityTypes.get(blockEntityTypeId).orElseThrow(() -> new IllegalStateException(
                    "Block references unregistered block entity type '" + blockEntityTypeId + "'"));
        }
        world.setBlockState(position, placed);
        if (placed.block().settings().blockEntityType().isPresent()
                && world.getBlockEntity(position).isEmpty()) {
            world.createBlockEntity(placed.block().settings().blockEntityType().get(), position);
        }
        inventory.setStack(inventorySlot, held.shrink(1));
        return true;
    }

    /**
     * 在方块上使用物品或空手在容器槽位中，发布可取消的 {@link BlockUseEvent}。监听器取消事件标记已处理的交互；他们可能会改变容器槽位来插入、提取或交换物品。
     *
     * @param container 容器持有交互堆栈，或者当没有容器时为 {@code null}
     * 已提供（在这种情况下 {@code slot} 必须是 {@code -1}）
     * @param slot {@code container} 或 {@code -1} 中的槽位索引
     * @return true 当监听器处理交互时
     */
    public static boolean useBlock(
            World world,
            EventBus events,
            Container container,
            int slot,
            BlockPos position) {
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(events, "events");
        Objects.requireNonNull(position, "position");
        if (slot < -1) {
            throw new IllegalArgumentException("Interaction slot must be -1 or a valid slot, got " + slot);
        }
        if (container == null && slot != -1) {
            throw new IllegalArgumentException("A container is required when slot is not -1");
        }
        if (container != null && slot >= container.size()) {
            throw new IndexOutOfBoundsException(
                    "Interaction slot " + slot + " outside [0, " + container.size() + ")");
        }
        ItemStack held = container == null || slot < 0 ? ItemStack.EMPTY : container.getStack(slot);
        BlockState state = world.getBlockState(position);
        BlockUseEvent event = new BlockUseEvent(world, position, state, held, container, slot);
        events.post(event);
        if (event.isCanceled()) {
            return true;
        }
        return StationInteractions.dispatch(event);
    }

    /**
     * 破坏易碎的方块，将其替换为世界的空方块，并将战利品插入库存中。不使用工具时，将 {@code -1} 转为 {@code toolSlot}；当方块被移除时，有效槽位中的可损坏工具会获得一个伤害点（并在其极限处损坏）。
     */
    public static BreakResult breakBlock(
            World world,
            EventBus events,
            Inventory inventory,
            int toolSlot,
            BlockPos position) {
        return breakBlockInternal(world, events, inventory, toolSlot, position, null);
    }

    /**
     * 破坏一个可破坏方块，行为与 {@link #breakBlock} 完全相同，但会把生成的掉落物以 {@link dev.modvoxel.engine.entity.ItemEntity} 实例形式在方块中心生成，并使用 {@link ItemDrops#DEFAULT_PICKUP_DELAY_TICKS} 的拾取延迟，不直接放入物品栏。物品栏仍用于工具耐久损耗。
     */
    public static BreakResult breakBlockAsItems(
            World world,
            EventBus events,
            Inventory inventory,
            int toolSlot,
            BlockPos position,
            EntityType itemEntityType) {
        Objects.requireNonNull(itemEntityType, "itemEntityType");
        return breakBlockInternal(world, events, inventory, toolSlot, position, itemEntityType);
    }

    private static BreakResult breakBlockInternal(
            World world,
            EventBus events,
            Inventory inventory,
            int toolSlot,
            BlockPos position,
            EntityType itemEntityType) {
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(events, "events");
        Objects.requireNonNull(inventory, "inventory");
        Objects.requireNonNull(position, "position");
        if (toolSlot < -1) {
            throw new IllegalArgumentException("toolSlot must be -1 (no tool) or a valid inventory slot, got " + toolSlot);
        }
        ItemStack tool = toolSlot < 0 ? ItemStack.EMPTY : inventory.getStack(toolSlot);

        BlockState state = world.getBlockState(position);
        BlockSettings settings = state.block().settings();
        if (!settings.breakable()) {
            return BreakResult.notBroken(state);
        }
        BlockBreakEvent event = new BlockBreakEvent(world, position, state, tool);
        events.post(event);
        if (event.isCanceled()) {
            return BreakResult.notBroken(state);
        }

        // 在改变世界之前解决战利品与方块实体内容，这样引用损坏不会留下半成品世界。
        boolean tileDrops = world.gameRules().getBoolean("doTileDrops");
        List<ItemStack> rolled = tileDrops
                ? new ArrayList<>(rollDrops(world, position, state, tool))
                : new ArrayList<>();
        BlockEntity blockEntity = world.getBlockEntity(position).orElse(null);
        if (tileDrops && blockEntity != null && blockEntity.hasInventory()) {
            Inventory stored = blockEntity.inventoryOrThrow();
            for (int slot = 0; slot < stored.size(); slot++) {
                ItemStack stack = stored.getStack(slot);
                if (!stack.isEmpty()) {
                    rolled.add(stack);
                }
            }
        }

        if (toolSlot >= 0 && !tool.isEmpty() && tool.item().isDamageable()) {
            damageTool(world, position, inventory, toolSlot, tool);
        }
        world.setBlockState(position, world.emptyState());
        int blockExperience = settings.experience() > 0
                ? settings.experience()
                : defaultBlockExperience(world, state.block());
        if (blockExperience > 0) {
            boolean toolAllowed = settings.requiredTool().isEmpty()
                    || toolMatches(tool, settings.requiredTool().get());
            if (toolAllowed) {
                ExperienceOrbs.spawn(world, position.center(), blockExperience);
            }
        }

        List<ItemStack> overflow = new ArrayList<>();
        if (itemEntityType != null) {
            for (ItemStack drop : rolled) {
                ItemDrops.spawn(
                        world,
                        itemEntityType,
                        position.center(),
                        drop,
                        ItemDrops.DEFAULT_PICKUP_DELAY_TICKS);
            }
        } else {
            for (ItemStack drop : rolled) {
                ItemStack remainder = inventory.insert(drop);
                if (!remainder.isEmpty()) {
                    overflow.add(remainder);
                }
            }
        }
        return new BreakResult(true, state, rolled, List.copyOf(overflow));
    }

    private static void damageTool(World world, BlockPos position, Inventory inventory, int toolSlot, ItemStack tool) {
        String itemId = world.registries().registry(Registries.ITEM)
                .keyOf(tool.item())
                .map(key -> key.location().toString())
                .orElse("");
        long roll = rollSeed(world.seed(), position) ^ itemId.hashCode();
        if (EnchantmentRuntime.durabilitySaved(tool, roll)) {
            return;
        }
        int damage = tool.damage() + 1;
        if (damage > tool.item().maxDamage()) {
            inventory.setStack(toolSlot, ItemStack.EMPTY);
        } else {
            inventory.setStack(toolSlot, tool.withDamage(damage));
        }
    }

    private static List<ItemStack> rollDrops(World world, BlockPos position, BlockState state, ItemStack tool) {
        BlockSettings settings = state.block().settings();
        Optional<ToolClass> requiredTool = settings.requiredTool();
        if (requiredTool.isPresent() && !toolMatches(tool, requiredTool.get())) {
            return List.of();
        }
        Optional<ResourceLocation> lootTableId = settings.lootTable();
        if (lootTableId.isEmpty()) {
            return List.of();
        }
        LootTable table = world.registries().registry(Registries.LOOT_TABLE).get(lootTableId.get()).orElseThrow(
                () -> new IllegalStateException(
                        "Block references unregistered loot table '" + lootTableId.get() + "'"));
        RandomSource random = new DeterministicRandom(rollSeed(world.seed(), position));
        List<ItemStack> drops = new ArrayList<>(LootTableRoller.roll(table, world.registries(), random));
        int fortune = EnchantmentRuntime.level(world, tool, "fortune");
        int silkTouch = EnchantmentRuntime.level(world, tool, "silk_touch");
        if (fortune > 0 && silkTouch == 0 && !drops.isEmpty()) {
            RandomSource bonusRandom = new DeterministicRandom(
                    rollSeed(world.seed(), position) ^ 0xF07A1E123456789L);
            for (int index = 0; index < drops.size(); index++) {
                ItemStack drop = drops.get(index);
                if (drop.isEmpty()) {
                    continue;
                }
                int extra = 1 + bonusRandom.nextInt(fortune);
                int newCount = Math.min(drop.maxStackSize(), drop.count() + extra);
                drops.set(index, drop.withCount(newCount));
            }
        }
        return drops;
    }

    private static int defaultBlockExperience(World world, Block block) {
        return world.registries().registry(Registries.BLOCK)
                .keyOf(block)
                .map(key -> ExperienceOrbs.defaultBlockExperience(key.location().path()))
                .orElse(0);
    }

    private static boolean toolMatches(ItemStack tool, ToolClass requiredTool) {
        if (requiredTool == ToolClass.NONE) {
            return true;
        }
        if (tool.isEmpty()) {
            return false;
        }
        Optional<ToolSpec> spec = tool.item().settings().tool();
        return spec.isPresent() && spec.get().toolClass() == requiredTool;
    }

    private static long rollSeed(long worldSeed, BlockPos position) {
        long positionMix = ((long) position.x() * 0x9E3779B97F4A7C15L)
                ^ ((long) position.y() * 0xC2B2AE3D27D4EB4FL)
                ^ ((long) position.z() * 0x165667B19E3779F9L);
        return DeterministicRandom.mix(worldSeed ^ positionMix);
    }
}
