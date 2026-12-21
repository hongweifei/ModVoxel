package dev.modvoxel.api.content;

import java.util.Objects;

/**
 * 不可变的附魔内容对象。
 */
public final class Enchantment {

    private final EnchantmentSettings settings;

    public Enchantment(EnchantmentSettings settings) {
        this.settings = Objects.requireNonNull(settings, "settings");
    }

    public EnchantmentSettings settings() {
        return settings;
    }
}
