package dev.modvoxel.api.content;

import java.util.Objects;

/**
 * 结界的设置。
 *
 * @param maxLevel 最高等级，{@code [1, 10]}
 * @param rarity 相对稀有
 * @param minCost 最小附魔成本，非负
 * @param maxCost 最大附魔成本，至少 {@code minCost}，最多 255
 * @param treasureOnly 该结界是否只能作为宝藏使用
 */
public record EnchantmentSettings(
        int maxLevel,
        EnchantmentRarity rarity,
        int minCost,
        int maxCost,
        boolean treasureOnly) {

    public EnchantmentSettings {
        ContentValidation.inRange(maxLevel, 1, 10, "Enchantment maxLevel");
        Objects.requireNonNull(rarity, "rarity");
        if (minCost < 0 || maxCost < minCost || maxCost > 255) {
            throw new IllegalArgumentException("Enchantment costs must satisfy 0 <= minCost <= maxCost <= 255");
        }
    }
}
