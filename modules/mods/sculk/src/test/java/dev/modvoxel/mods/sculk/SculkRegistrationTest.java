package dev.modvoxel.mods.sculk;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.RegistryType;
import dev.modvoxel.mods.base.BaseTestHarness;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** sculk 主题注册所有权与资源归属测试。 */
class SculkRegistrationTest {
    @Test
    void contentIsRegisteredInThemeNamespace() {
        BaseTestHarness harness = BaseTestHarness.boot();
        owned(harness, Registries.BLOCK, "sculk_sensor");
        owned(harness, Registries.BLOCK, "reinforced_deepslate");
        owned(harness, Registries.ITEM, "echo_shard");
        owned(harness, Registries.ITEM, "goat_horn");
        owned(harness, Registries.BLOCK, "sculk_vein");
    }

    private static <T> void owned(BaseTestHarness harness, RegistryType<T> type, String path) {
        ResourceLocation id = ResourceLocation.of("modvoxel.sculk", path);
        assertTrue(harness.registries.registry(type).contains(id), id + " must be registered in modvoxel.sculk");
    }
}
