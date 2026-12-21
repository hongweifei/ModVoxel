package dev.modvoxel.api.content;

import java.util.Objects;

/**
 * 不可变的物品定义。具体的物品身份是通过在物品注册表中注册实例来分配的。
 */
public final class Item {

    private final ItemSettings settings;

    public Item(ItemSettings settings) {
        this.settings = Objects.requireNonNull(settings, "settings");
    }

    public ItemSettings settings() {
        return settings;
    }

    public int maxStackSize() {
        return settings.maxStackSize();
    }

    public int maxDamage() {
        return settings.maxDamage();
    }

    public boolean isStackable() {
        return settings.maxStackSize() > 1;
    }

    public boolean isDamageable() {
        return settings.maxDamage() > 0;
    }

    @Override
    public String toString() {
        return "Item[maxStack=" + settings.maxStackSize() + ", maxDamage=" + settings.maxDamage() + "]";
    }
}
