package dev.modvoxel.mods.end_blocks;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.RegistryType;
import dev.modvoxel.mods.base.BaseTestHarness;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** end_blocks 主题注册所有权与资源归属测试。 */
class EndBlocksRegistrationTest {
    @Test
    void contentIsRegisteredInThemeNamespace() {
        BaseTestHarness harness = BaseTestHarness.boot();
        owned(harness, Registries.BLOCK, "end_stone");
        owned(harness, Registries.BLOCK, "end_portal_frame");
        owned(harness, Registries.BLOCK, "chorus_plant");
        owned(harness, Registries.ITEM, "chorus_fruit");
        owned(harness, Registries.BLOCK, "purpur_pillar");
        owned(harness, Registries.RECIPE, "purpur_block");
        owned(harness, Registries.ITEM, "popped_chorus_fruit");
    }

    private static <T> void owned(BaseTestHarness harness, RegistryType<T> type, String path) {
        ResourceLocation id = ResourceLocation.of("modvoxel.end_blocks", path);
        assertTrue(harness.registries.registry(type).contains(id), id + " must be registered in modvoxel.end_blocks");
    }
}
