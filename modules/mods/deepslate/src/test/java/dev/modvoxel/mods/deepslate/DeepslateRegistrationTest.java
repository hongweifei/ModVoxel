package dev.modvoxel.mods.deepslate;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.RegistryType;
import dev.modvoxel.mods.base.BaseTestHarness;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** deepslate 主题注册所有权与资源归属测试。 */
class DeepslateRegistrationTest {
    @Test
    void contentIsRegisteredInThemeNamespace() {
        BaseTestHarness harness = BaseTestHarness.boot();
        owned(harness, Registries.BLOCK, "deepslate_bricks");
        owned(harness, Registries.RECIPE, "deepslate_bricks");
    }

    private static <T> void owned(BaseTestHarness harness, RegistryType<T> type, String path) {
        ResourceLocation id = ResourceLocation.of("modvoxel.deepslate", path);
        assertTrue(harness.registries.registry(type).contains(id), id + " must be registered in modvoxel.deepslate");
    }
}
