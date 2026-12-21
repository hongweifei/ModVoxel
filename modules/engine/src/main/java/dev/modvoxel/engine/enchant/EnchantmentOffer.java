package dev.modvoxel.engine.enchant;

import dev.modvoxel.api.ResourceLocation;

import java.util.Objects;

/** 附魔台提供的一个候选附魔：附魔 id、等级与玩家等级花费。 */
public record EnchantmentOffer(ResourceLocation enchantment, int level, int cost) {
    public EnchantmentOffer {
        Objects.requireNonNull(enchantment, "enchantment");
        if (level < 1 || level > 255) {
            throw new IllegalArgumentException("Offer level outside [1, 255]");
        }
        if (cost < 1 || cost > 255) {
            throw new IllegalArgumentException("Offer cost outside [1, 255]");
        }
    }
}
