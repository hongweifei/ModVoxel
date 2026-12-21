package dev.modvoxel.engine.entity;

import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.engine.inventory.Inventory;
import dev.modvoxel.engine.world.World;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * 具有可取消的 {@link ItemPickupEvent} 和部分堆栈余数处理的确定性附近物品拾取。
 *
 * <p>{@link ItemDrops} 的引擎内部合作者。物品实体按世界快照顺序考虑；删除或部分实体永远不会丢失未收集的剩余部分物品。</p>
 */
final class ItemPickupService {

    private ItemPickupService() {
    }

    static List<ItemStack> pickup(World world, Entity picker, Inventory inventory, double radius) {
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(picker, "picker");
        Objects.requireNonNull(inventory, "inventory");
        if (!Double.isFinite(radius) || radius < 0.0) {
            throw new IllegalArgumentException("Pickup radius must be finite and non-negative");
        }
        double radiusSquared = radius * radius;
        List<ItemStack> picked = new ArrayList<>();
        List<Entity> snapshot = new ArrayList<>(world.entities());
        for (Entity entity : snapshot) {
            if (!(entity instanceof ItemEntity itemEntity) || !itemEntity.canBePickedUp()) {
                continue;
            }
            if (itemEntity.id() == picker.id()) {
                continue;
            }
            double dx = itemEntity.position().x() - picker.position().x();
            double dy = itemEntity.position().y() - picker.position().y();
            double dz = itemEntity.position().z() - picker.position().z();
            if (dx * dx + dy * dy + dz * dz > radiusSquared) {
                continue;
            }
            if (world.entity(itemEntity.id()).orElse(null) != itemEntity) {
                continue;
            }
            ItemPickupEvent event = new ItemPickupEvent(world, itemEntity, picker);
            world.events().post(event);
            if (event.isCanceled() || world.entity(itemEntity.id()).orElse(null) != itemEntity) {
                continue;
            }
            ItemStack before = itemEntity.stack();
            if (before.isEmpty()) {
                continue;
            }
            ItemStack remainder = inventory.insert(before);
            int moved = before.count() - remainder.count();
            if (moved <= 0) {
                continue;
            }
            ItemStack movedStack = before.withCount(moved);
            picked.add(movedStack);
            if (remainder.isEmpty()) {
                world.removeEntity(itemEntity.id());
            } else {
                itemEntity.setStack(remainder);
            }
            world.events().post(new ItemPickedUpEvent(world, picker, movedStack));
        }
        return List.copyOf(picked);
    }
}
