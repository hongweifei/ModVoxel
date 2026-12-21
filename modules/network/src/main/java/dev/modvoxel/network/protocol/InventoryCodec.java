package dev.modvoxel.network.protocol;

import dev.modvoxel.api.content.DataComponentCodec;
import dev.modvoxel.api.content.Item;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.api.registry.RegistryAccess;
import dev.modvoxel.api.registry.RegistryKey;

import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Objects;

/**
 * 使用本地物品注册表将 {@link ItemStack} 值和完整清单与 {@link WireSlot} 条目进行转换。未知物品、过度堆叠计数、非法组件和超出范围伤害是解码时的协议错误。
 */
public final class InventoryCodec {

    private InventoryCodec() {
    }

    public static WireSlot toWire(RegistryAccess registries, ItemStack stack) throws ProtocolException {
        Objects.requireNonNull(registries, "registries");
        Objects.requireNonNull(stack, "stack");
        if (stack.isEmpty()) {
            return WireSlot.EMPTY;
        }
        Registry<Item> items = registries.registry(Registries.ITEM);
        RegistryKey<Item> key;
        try {
            key = items.keyOfOrThrow(stack.item());
        } catch (NoSuchElementException unregistered) {
            throw new ProtocolException("Cannot encode unregistered item stack", unregistered);
        }
        try {
            DataComponentCodec.encode(stack.components());
        } catch (IllegalArgumentException invalid) {
            throw new ProtocolException(
                    "Cannot encode item stack components: " + invalid.getMessage(), invalid);
        }
        return new WireSlot(key.location(), stack.count(), stack.components());
    }

    public static List<WireSlot> toWire(RegistryAccess registries, List<ItemStack> stacks)
            throws ProtocolException {
        Objects.requireNonNull(stacks, "stacks");
        List<WireSlot> slots = new ArrayList<>(stacks.size());
        for (ItemStack stack : stacks) {
            slots.add(toWire(registries, stack));
        }
        return List.copyOf(slots);
    }

    public static ItemStack fromWire(RegistryAccess registries, WireSlot wire) throws ProtocolException {
        Objects.requireNonNull(registries, "registries");
        Objects.requireNonNull(wire, "wire");
        if (wire.isEmpty()) {
            return ItemStack.EMPTY;
        }
        Registry<Item> items = registries.registry(Registries.ITEM);
        Item item = items.get(wire.item()).orElseThrow(
                () -> new ProtocolException("Unknown item id '" + wire.item() + "' in slot"));
        try {
            DataComponentCodec.encode(wire.components());
            return ItemStack.of(item, wire.count(), wire.components());
        } catch (IllegalArgumentException invalid) {
            throw new ProtocolException(
                    "Invalid slot stack for item '" + wire.item() + "': " + invalid.getMessage(), invalid);
        }
    }

    public static List<ItemStack> fromWire(RegistryAccess registries, List<WireSlot> slots)
            throws ProtocolException {
        Objects.requireNonNull(slots, "slots");
        List<ItemStack> stacks = new ArrayList<>(slots.size());
        for (WireSlot slot : slots) {
            stacks.add(fromWire(registries, slot));
        }
        return List.copyOf(stacks);
    }
}
