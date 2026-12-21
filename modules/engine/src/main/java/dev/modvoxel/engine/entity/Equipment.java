package dev.modvoxel.engine.entity;

import dev.modvoxel.api.content.EquipmentSlot;
import dev.modvoxel.api.content.Item;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.api.registry.RegistryKey;
import dev.modvoxel.engine.world.World;

import java.util.Objects;

/**
 * 实体设备槽位的装配和拆卸服务。
 *
 * <p>槽位规则：空栈总是没有装备；堆栈计数不得超过 {@link EquipmentSlot#slotLimit()}；声明 {@code equipmentSlot} 的物品只能放置在槽位中；盔甲槽位还接受带有槽位标签（{@code modvoxel:equipment/<slot>}）的物品。手槽位接受任何没有申报设备槽位的物品。成功更改后可取消 {@link EquipmentChangeEvent}s。</p>
 */
public final class Equipment {

    private Equipment() {
    }

    /** 当 {@code stack} 可以放入 {@code slot} 时，返回 true。 */
    public static boolean canEquip(World world, EquipmentSlot slot, ItemStack stack) {
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(slot, "slot");
        Objects.requireNonNull(stack, "stack");
        if (stack.isEmpty()) {
            return true;
        }
        if (stack.count() > slot.slotLimit()) {
            return false;
        }
        Item item = stack.item();
        var declared = item.settings().equipmentSlot();
        if (declared.isPresent()) {
            if (declared.get() != slot) {
                return false;
            }
        } else {
            if (!slot.isArmorSlot()) {
                return true;
            }
            Registry<Item> items = world.registries().registry(Registries.ITEM);
            RegistryKey<Item> key = items.keyOf(item).orElse(null);
            if (key == null) {
                return false;
            }
            return world.registries().tags().isTagged(slot.tag(), key);
        }
        if (slot.isArmorSlot() && !item.settings().isArmor()) {
            return false;
        }
        return true;
    }

    /**
     * 将 {@code stack} 装备到 {@code slot}。空的堆栈会取消槽位的装备。当堆栈不允许、更改事件被取消或目标已死亡时，返回 false。
     */
    public static boolean equip(World world, Entity entity, EquipmentSlot slot, ItemStack stack) {
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(entity, "entity");
        Objects.requireNonNull(slot, "slot");
        Objects.requireNonNull(stack, "stack");
        if (entity.isDead() || !canEquip(world, slot, stack)) {
            return false;
        }
        ItemStack previous = entity.equipment(slot);
        if (previous.equals(stack)) {
            return true;
        }
        EquipmentChangeEvent event = new EquipmentChangeEvent(world, entity, slot, previous, stack);
        world.events().post(event);
        if (event.isCanceled()) {
            return false;
        }
        entity.setEquipment(slot, stack);
        return true;
    }

    /**
     * 当槽位为空或更改事件被取消时，删除并返回 {@code slot} 或 {@link ItemStack#EMPTY} 中的堆栈。
     */
    public static ItemStack unequip(World world, Entity entity, EquipmentSlot slot) {
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(entity, "entity");
        Objects.requireNonNull(slot, "slot");
        ItemStack previous = entity.equipment(slot);
        if (previous.isEmpty()) {
            return ItemStack.EMPTY;
        }
        EquipmentChangeEvent event = new EquipmentChangeEvent(world, entity, slot, previous, ItemStack.EMPTY);
        world.events().post(event);
        if (event.isCanceled()) {
            return ItemStack.EMPTY;
        }
        entity.setEquipment(slot, ItemStack.EMPTY);
        return previous;
    }
}
