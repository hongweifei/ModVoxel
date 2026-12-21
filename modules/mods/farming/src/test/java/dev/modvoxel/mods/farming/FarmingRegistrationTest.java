package dev.modvoxel.mods.farming;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.RegistryType;
import dev.modvoxel.mods.base.BaseTestHarness;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** farming 主题注册所有权与资源归属测试。 */
class FarmingRegistrationTest {
    @Test
    void contentIsRegisteredInThemeNamespace() {
        BaseTestHarness harness = BaseTestHarness.boot();
        owned(harness, Registries.BLOCK, "wheat");
        owned(harness, Registries.BLOCK, "cocoa");
        owned(harness, Registries.BLOCK, "pitcher_crop");
        owned(harness, Registries.ITEM, "cooked_mutton");
        owned(harness, Registries.ITEM, "golden_apple");
        owned(harness, Registries.ITEM, "honey_bottle");
        owned(harness, Registries.ITEM, "rotten_flesh");
        owned(harness, Registries.ITEM, "sweet_berries");
        owned(harness, Registries.RECIPE, "bread");
    }

    private static <T> void owned(BaseTestHarness harness, RegistryType<T> type, String path) {
        ResourceLocation id = ResourceLocation.of("modvoxel.farming", path);
        assertTrue(harness.registries.registry(type).contains(id), id + " must be registered in modvoxel.farming");
    }
}
