package dev.modvoxel.mods.deepfreeze;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Item;
import dev.modvoxel.api.registry.TagKey;

import java.util.Objects;

/**
 * 描述硫立方体原型的数据记录。该引擎没有硫立方体实体运行时，因此该记录注册在模组本地 {@code modvoxel.deepfreeze:sulfur_cube_archetype}注册表中，供内容消费者和未来的实体实现使用。
 *
 * @param id 原型标识符
 * @param movementFriction 滑动时每刻保留的水平速度，以 {@code [0, 1]} 为单位
 * @param replacesWaterWithFrostedIce 下面运动是否用磨砂代替水冰
 * @param absorbableItems 包含物品的物品标签可以吸收该原型
 */
public record SulfurCubeArchetype(
        ResourceLocation id,
        double movementFriction,
        boolean replacesWaterWithFrostedIce,
        TagKey<Item> absorbableItems) {

    public SulfurCubeArchetype {
        Objects.requireNonNull(id, "id");
        if (!Double.isFinite(movementFriction) || movementFriction < 0.0 || movementFriction > 1.0) {
            throw new IllegalArgumentException("movementFriction must be finite and in [0, 1]");
        }
        Objects.requireNonNull(absorbableItems, "absorbableItems");
    }
}
