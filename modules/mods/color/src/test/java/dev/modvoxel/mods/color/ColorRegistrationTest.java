package dev.modvoxel.mods.color;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.RegistryType;
import dev.modvoxel.mods.base.BaseTestHarness;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** color 主题注册所有权与资源归属测试。 */
class ColorRegistrationTest {
    @Test
    void contentIsRegisteredInThemeNamespace() {
        BaseTestHarness harness = BaseTestHarness.boot();
        owned(harness, Registries.BLOCK, "candle");
        owned(harness, Registries.BLOCK, "red_candle_cake");
        owned(harness, Registries.RECIPE, "candle");
        owned(harness, Registries.BLOCK, "white_wool");
        owned(harness, Registries.BLOCK, "red_bed");
        owned(harness, Registries.RECIPE, "white_wool_from_string");
        owned(harness, Registries.RECIPE, "smelt_sand_glass");
    }

    private static <T> void owned(BaseTestHarness harness, RegistryType<T> type, String path) {
        ResourceLocation id = ResourceLocation.of("modvoxel.color", path);
        assertTrue(harness.registries.registry(type).contains(id), id + " must be registered in modvoxel.color");
    }
}
