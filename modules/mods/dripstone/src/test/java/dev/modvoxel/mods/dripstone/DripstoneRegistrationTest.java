package dev.modvoxel.mods.dripstone;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.RegistryType;
import dev.modvoxel.mods.base.BaseTestHarness;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** dripstone 主题注册所有权与资源归属测试。 */
class DripstoneRegistrationTest {
    @Test
    void contentIsRegisteredInThemeNamespace() {
        BaseTestHarness harness = BaseTestHarness.boot();
        owned(harness, Registries.BLOCK, "pointed_dripstone");
        owned(harness, Registries.RECIPE, "dripstone_block");
    }

    private static <T> void owned(BaseTestHarness harness, RegistryType<T> type, String path) {
        ResourceLocation id = ResourceLocation.of("modvoxel.dripstone", path);
        assertTrue(harness.registries.registry(type).contains(id), id + " must be registered in modvoxel.dripstone");
    }
}
