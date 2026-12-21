package dev.modvoxel.mods.sandstone;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.RegistryType;
import dev.modvoxel.mods.base.BaseTestHarness;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** sandstone 主题注册所有权与资源归属测试。 */
class SandstoneRegistrationTest {
    @Test
    void contentIsRegisteredInThemeNamespace() {
        BaseTestHarness harness = BaseTestHarness.boot();
        owned(harness, Registries.BLOCK, "red_sandstone_stairs");
        owned(harness, Registries.RECIPE, "cut_sandstone");
    }

    private static <T> void owned(BaseTestHarness harness, RegistryType<T> type, String path) {
        ResourceLocation id = ResourceLocation.of("modvoxel.sandstone", path);
        assertTrue(harness.registries.registry(type).contains(id), id + " must be registered in modvoxel.sandstone");
    }
}
