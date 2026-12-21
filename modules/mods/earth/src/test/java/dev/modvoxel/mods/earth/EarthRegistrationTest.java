package dev.modvoxel.mods.earth;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.RegistryType;
import dev.modvoxel.mods.base.BaseTestHarness;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** earth 主题注册所有权与资源归属测试。 */
class EarthRegistrationTest {
    @Test
    void contentIsRegisteredInThemeNamespace() {
        BaseTestHarness harness = BaseTestHarness.boot();
        owned(harness, Registries.RECIPE, "packed_mud");
        owned(harness, Registries.BLOCK, "grass_block");
        owned(harness, Registries.RECIPE, "mud_bricks");
        owned(harness, Registries.ITEM, "clay_ball");
    }

    private static <T> void owned(BaseTestHarness harness, RegistryType<T> type, String path) {
        ResourceLocation id = ResourceLocation.of("modvoxel.earth", path);
        assertTrue(harness.registries.registry(type).contains(id), id + " must be registered in modvoxel.earth");
    }
}
