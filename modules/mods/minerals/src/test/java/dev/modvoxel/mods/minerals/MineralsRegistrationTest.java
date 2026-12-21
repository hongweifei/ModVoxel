package dev.modvoxel.mods.minerals;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.RegistryType;
import dev.modvoxel.mods.base.BaseTestHarness;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** minerals 主题注册所有权与资源归属测试。 */
class MineralsRegistrationTest {
    @Test
    void contentIsRegisteredInThemeNamespace() {
        BaseTestHarness harness = BaseTestHarness.boot();
        owned(harness, Registries.BLOCK, "netherite_block");
        owned(harness, Registries.ITEM, "netherite_ingot");
        owned(harness, Registries.ITEM, "quartz");
        owned(harness, Registries.ITEM, "netherite_scrap");
        owned(harness, Registries.RECIPE, "nether_gold_ore_smelting");
        owned(harness, Registries.BLOCK, "ancient_debris");
        owned(harness, Registries.BLOCK, "iron_ore");
        owned(harness, Registries.ITEM, "diamond");
        owned(harness, Registries.RECIPE, "smelt_raw_iron");
        owned(harness, Registries.BLOCK, "raw_gold_block");
    }

    private static <T> void owned(BaseTestHarness harness, RegistryType<T> type, String path) {
        ResourceLocation id = ResourceLocation.of("modvoxel.minerals", path);
        assertTrue(harness.registries.registry(type).contains(id), id + " must be registered in modvoxel.minerals");
    }
}
