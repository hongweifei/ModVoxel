package dev.modvoxel.mods.wood;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.RegistryType;
import dev.modvoxel.mods.base.BaseTestHarness;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** wood 主题注册所有权与资源归属测试。 */
class WoodRegistrationTest {
    @Test
    void contentIsRegisteredInThemeNamespace() {
        BaseTestHarness harness = BaseTestHarness.boot();
        owned(harness, Registries.BLOCK, "mangrove_leaves");
        owned(harness, Registries.BLOCK, "shroomlight");
        owned(harness, Registries.BLOCK, "oak_log");
        owned(harness, Registries.BLOCK, "spruce_stairs");
        owned(harness, Registries.RECIPE, "oak_planks");
    }

    private static <T> void owned(BaseTestHarness harness, RegistryType<T> type, String path) {
        ResourceLocation id = ResourceLocation.of("modvoxel.wood", path);
        assertTrue(harness.registries.registry(type).contains(id), id + " must be registered in modvoxel.wood");
    }
}
