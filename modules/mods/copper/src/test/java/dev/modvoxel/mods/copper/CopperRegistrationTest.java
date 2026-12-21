package dev.modvoxel.mods.copper;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.RegistryType;
import dev.modvoxel.mods.base.BaseTestHarness;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** copper 主题注册所有权与资源归属测试。 */
class CopperRegistrationTest {
    @Test
    void contentIsRegisteredInThemeNamespace() {
        BaseTestHarness harness = BaseTestHarness.boot();
        owned(harness, Registries.BLOCK, "oxidized_copper");
        owned(harness, Registries.BLOCK, "copper_ore");
        owned(harness, Registries.ITEM, "raw_copper");
        owned(harness, Registries.RECIPE, "copper_block");
    }

    private static <T> void owned(BaseTestHarness harness, RegistryType<T> type, String path) {
        ResourceLocation id = ResourceLocation.of("modvoxel.copper", path);
        assertTrue(harness.registries.registry(type).contains(id), id + " must be registered in modvoxel.copper");
    }
}
