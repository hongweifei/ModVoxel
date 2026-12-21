package dev.modvoxel.engine.entity;

import dev.modvoxel.api.content.EntityType;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.engine.world.World;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * 确定性物品-drop 生成和附近的堆栈合并。
 *
 * <p>{@link ItemDrops} 的引擎内部合作者。合并按顺序扫描世界实体并在分配新的物品实体 id 之前使 {@link ItemDrops#MERGE_RADIUS} 内兼容的现有堆栈饱和。</p>
 */
final class ItemDropSpawner {

    private ItemDropSpawner() {
    }

    static Optional<ItemEntity> spawn(
            World world,
            EntityType itemEntityType,
            Vec3 position,
            ItemStack stack,
            int pickupDelayTicks) {
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(itemEntityType, "itemEntityType");
        Objects.requireNonNull(position, "position");
        Objects.requireNonNull(stack, "stack");
        if (stack.isEmpty()) {
            throw new IllegalArgumentException("Cannot spawn an empty item stack");
        }
        if (pickupDelayTicks < 0) {
            throw new IllegalArgumentException("pickupDelayTicks must be non-negative");
        }
        ItemStack remainder = stack;
        double radiusSquared = ItemDrops.MERGE_RADIUS * ItemDrops.MERGE_RADIUS;
        for (Entity candidate : world.entities()) {
            if (remainder.isEmpty()) {
                break;
            }
            if (!(candidate instanceof ItemEntity existing) || existing.isDead()) {
                continue;
            }
            if (!existing.stack().canStackWith(remainder)) {
                continue;
            }
            double dx = existing.position().x() - position.x();
            double dy = existing.position().y() - position.y();
            double dz = existing.position().z() - position.z();
            if (dx * dx + dy * dy + dz * dz > radiusSquared) {
                continue;
            }
            int space = existing.stack().maxStackSize() - existing.stack().count();
            if (space <= 0) {
                continue;
            }
            int moved = Math.min(space, remainder.count());
            existing.setStack(existing.stack().grow(moved));
            remainder = remainder.shrink(moved);
        }
        if (remainder.isEmpty()) {
            return Optional.empty();
        }
        int id = world.allocateEntityId();
        ItemEntity itemEntity = new ItemEntity(id, itemEntityType, position, remainder, pickupDelayTicks);
        if (!world.addEntity(itemEntity)) {
            return Optional.empty();
        }
        return Optional.of(itemEntity);
    }

    static List<ItemEntity> spawnAll(
            World world,
            EntityType itemEntityType,
            Vec3 position,
            List<ItemStack> stacks,
            int pickupDelayTicks) {
        Objects.requireNonNull(stacks, "stacks");
        List<ItemEntity> spawned = new ArrayList<>();
        for (ItemStack stack : stacks) {
            if (stack == null || stack.isEmpty()) {
                continue;
            }
            spawn(world, itemEntityType, position, stack, pickupDelayTicks)
                    .ifPresent(spawned::add);
        }
        return List.copyOf(spawned);
    }

    static List<ItemEntity> spawnBlockDrops(
            World world, EntityType itemEntityType, BlockPos position, List<ItemStack> stacks) {
        Objects.requireNonNull(position, "position");
        return spawnAll(world, itemEntityType, position.center(), stacks,
                ItemDrops.DEFAULT_PICKUP_DELAY_TICKS);
    }
}
