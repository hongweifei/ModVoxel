package dev.modvoxel.engine.entity;

import dev.modvoxel.api.content.EntityType;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.engine.inventory.Inventory;
import dev.modvoxel.engine.world.World;

import java.util.List;
import java.util.Optional;

/**
 * 确定性的生成，合并、拾取和消失 {@link ItemEntity} 掉落的助手。
 *
 * <p>这个类是公共门面；生成/合并生活在 {@link ItemDropSpawner}，拾取集合在 {@link ItemPickupService}。</p>
 *
 * @see ItemDrops#spawn(World, EntityType, Vec3, ItemStack, int)
 * @see ItemDrops#pickup(World, Entity, Inventory)
 */
public final class ItemDrops {

    public static final int DEFAULT_PICKUP_DELAY_TICKS = 10;
    public static final int DESPAWN_AGE_TICKS = 6000;
    public static final double MERGE_RADIUS = 1.0;
    public static final double PICKUP_RADIUS = 1.25;

    private ItemDrops() {
    }

    public static Optional<ItemEntity> spawn(
            World world, EntityType itemEntityType, Vec3 position, ItemStack stack) {
        return spawn(world, itemEntityType, position, stack, 0);
    }

    /**
     * 生成和物品实体，首先将堆栈合并到 {@link #MERGE_RADIUS} 内（按世界实体顺序）附近兼容的物品实体，直至每个堆栈的最大堆栈大小。
     *
     * @return 生成实体，或者当整个堆栈合并或生成监听器取消时为空
     */
    public static Optional<ItemEntity> spawn(
            World world,
            EntityType itemEntityType,
            Vec3 position,
            ItemStack stack,
            int pickupDelayTicks) {
        return ItemDropSpawner.spawn(world, itemEntityType, position, stack, pickupDelayTicks);
    }

    /** 生成按顺序排列每个堆栈，尽可能合并。 */
    public static List<ItemEntity> spawnAll(
            World world,
            EntityType itemEntityType,
            Vec3 position,
            List<ItemStack> stacks,
            int pickupDelayTicks) {
        return ItemDropSpawner.spawnAll(world, itemEntityType, position, stacks, pickupDelayTicks);
    }

    /** 生成方块 - 在方块的中心中断掉落，并具有默认的拾取延迟。 */
    public static List<ItemEntity> spawnBlockDrops(
            World world, EntityType itemEntityType, BlockPos position, List<ItemStack> stacks) {
        return ItemDropSpawner.spawnBlockDrops(world, itemEntityType, position, stacks);
    }

    /** 生成生物死亡会在默认拾取延迟的位置掉落。 */
    public static List<ItemEntity> spawnDeathDrops(
            World world, EntityType itemEntityType, Vec3 position, List<ItemStack> stacks) {
        return spawnAll(world, itemEntityType, position, stacks, DEFAULT_PICKUP_DELAY_TICKS);
    }

    /** 使用 {@link #PICKUP_RADIUS} 收集附近的物品实体。 */
    public static List<ItemStack> pickup(World world, Entity picker, Inventory inventory) {
        return pickup(world, picker, inventory, PICKUP_RADIUS);
    }

    /**
     * 收集附近已超过接送延迟的物品实体。对于每个物品实体，都会过帐可取消的 {@link ItemPickupEvent}，然​​后将尽可能多的堆栈插入到库存中。完全收集的实体被移除；部分集合保留剩余部分。
     *
     * @return 实际收集的堆栈的不可变列表，按拾取顺序排列
     */
    public static List<ItemStack> pickup(World world, Entity picker, Inventory inventory, double radius) {
        return ItemPickupService.pickup(world, picker, inventory, radius);
    }
}
