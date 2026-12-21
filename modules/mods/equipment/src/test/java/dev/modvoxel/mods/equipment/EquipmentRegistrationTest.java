package dev.modvoxel.mods.equipment;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.RegistryType;
import dev.modvoxel.mods.base.BaseTestHarness;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** equipment 主题注册所有权与资源归属测试。 */
class EquipmentRegistrationTest {
    @Test
    void contentIsRegisteredInThemeNamespace() {
        BaseTestHarness harness = BaseTestHarness.boot();
        owned(harness, Registries.ITEM, "turtle_helmet");
        owned(harness, Registries.ITEM, "crossbow");
        owned(harness, Registries.ITEM, "wooden_spear");
        owned(harness, Registries.ITEM, "diamond_nautilus_armor");
        owned(harness, Registries.ITEM, "netherite_horse_armor");
        owned(harness, Registries.ITEM, "trident");
        owned(harness, Registries.ITEM, "elytra");
        owned(harness, Registries.ITEM, "armadillo_scute");
        owned(harness, Registries.ITEM, "bolt_armor_trim_smithing_template");
        owned(harness, Registries.ITEM, "iron_pickaxe");
        owned(harness, Registries.ITEM, "iron_helmet");
        owned(harness, Registries.RECIPE, "diamond_sword");
        owned(harness, Registries.ENCHANTMENT, "sure_grip");
    }

    private static <T> void owned(BaseTestHarness harness, RegistryType<T> type, String path) {
        ResourceLocation id = ResourceLocation.of("modvoxel.equipment", path);
        assertTrue(harness.registries.registry(type).contains(id), id + " must be registered in modvoxel.equipment");
    }
}
