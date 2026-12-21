package dev.modvoxel.engine.alchemy;

import dev.modvoxel.api.ResourceLocation;

import java.util.List;
import java.util.Objects;

/** 一种药水的规范定义；数据组件 {@code POTION} 指向该定义的 id。 */
public record PotionDefinition(
        ResourceLocation id,
        List<PotionEffectSpec> effects,
        int color) {

    public PotionDefinition {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(effects, "effects");
        effects = List.copyOf(effects);
        if ((color & 0xFFFFFF) != color) {
            throw new IllegalArgumentException("Potion color must be 0xRRGGBB");
        }
    }
}
