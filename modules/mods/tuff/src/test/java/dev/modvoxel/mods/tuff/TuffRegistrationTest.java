package dev.modvoxel.mods.tuff;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.RegistryType;
import dev.modvoxel.mods.base.BaseTestHarness;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** tuff 主题注册所有权与资源归属测试。 */
class TuffRegistrationTest {
    @Test
    void contentIsRegisteredInThemeNamespace() {
        BaseTestHarness harness = BaseTestHarness.boot();
        owned(harness, Registries.BLOCK, "tuff_wall");
        owned(harness, Registries.RECIPE, "polished_tuff");
    }

    private static <T> void owned(BaseTestHarness harness, RegistryType<T> type, String path) {
        ResourceLocation id = ResourceLocation.of("modvoxel.tuff", path);
        assertTrue(harness.registries.registry(type).contains(id), id + " must be registered in modvoxel.tuff");
    }
}
