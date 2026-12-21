package dev.modvoxel.client.player;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.EntityType;
import dev.modvoxel.api.content.EquipmentSlot;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.engine.entity.ItemDrops;
import dev.modvoxel.engine.inventory.Inventory;
import dev.modvoxel.engine.world.World;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * 单机/客户端玩家死亡时的共享掉落规则：清空库存与装备，并在死亡位置生成可拾取物品实体。
 */
public final class PlayerDeathDrops {

    private PlayerDeathDrops() {
    }

    /**
     * 将库存和装备中的全部非空堆栈掉落到世界并清空玩家槽位。
     *
     * @return 生成的掉落堆栈数量
     */
    public static int dropInventoryAndEquipment(
            World world, Vec3 deathPosition, Inventory inventory, PlayerBody body) {
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(deathPosition, "deathPosition");
        Objects.requireNonNull(inventory, "inventory");
        Objects.requireNonNull(body, "body");
        List<ItemStack> drops = new ArrayList<>();
        for (int slot = 0; slot < inventory.size(); slot++) {
            ItemStack stack = inventory.getStack(slot);
            if (!stack.isEmpty()) {
                drops.add(stack);
            }
        }
        inventory.clear();
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            ItemStack stack = body.get(slot);
            if (stack != null && !stack.isEmpty()) {
                drops.add(stack);
                body.set(slot, ItemStack.EMPTY);
            }
        }
        if (drops.isEmpty()) {
            return 0;
        }
        EntityType itemType = itemEntityType(world);
        if (itemType == null) {
            return 0;
        }
        ItemDrops.spawnAll(
                world, itemType, deathPosition, drops, ItemDrops.DEFAULT_PICKUP_DELAY_TICKS);
        return drops.size();
    }

    private static EntityType itemEntityType(World world) {
        Registry<EntityType> types = world.registries().registry(Registries.ENTITY_TYPE);
        for (ResourceLocation id : types.locations()) {
            if ("item".equals(id.path())) {
                return types.get(id).orElse(null);
            }
        }
        return null;
    }
}
