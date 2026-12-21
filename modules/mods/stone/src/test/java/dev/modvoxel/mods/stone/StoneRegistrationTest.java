package dev.modvoxel.mods.stone;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.RegistryType;
import dev.modvoxel.mods.base.BaseTestHarness;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** stone 主题注册所有权与资源归属测试。 */
class StoneRegistrationTest {
    @Test
    void contentIsRegisteredInThemeNamespace() {
        BaseTestHarness harness = BaseTestHarness.boot();
        owned(harness, Registries.BLOCK, "granite");
        owned(harness, Registries.ITEM, "stone_slab");
        owned(harness, Registries.RECIPE, "stone_bricks");
    }

    private static <T> void owned(BaseTestHarness harness, RegistryType<T> type, String path) {
        ResourceLocation id = ResourceLocation.of("modvoxel.stone", path);
        assertTrue(harness.registries.registry(type).contains(id), id + " must be registered in modvoxel.stone");
    }
}
