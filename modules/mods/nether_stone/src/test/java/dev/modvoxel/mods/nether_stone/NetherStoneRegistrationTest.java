package dev.modvoxel.mods.nether_stone;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.RegistryType;
import dev.modvoxel.mods.base.BaseTestHarness;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** nether_stone 主题注册所有权与资源归属测试。 */
class NetherStoneRegistrationTest {
    @Test
    void contentIsRegisteredInThemeNamespace() {
        BaseTestHarness harness = BaseTestHarness.boot();
        owned(harness, Registries.BLOCK, "blackstone");
        owned(harness, Registries.ITEM, "nether_brick");
        owned(harness, Registries.BLOCK, "netherrack");
        owned(harness, Registries.BLOCK, "quartz_block");
        owned(harness, Registries.RECIPE, "polished_basalt");
    }

    private static <T> void owned(BaseTestHarness harness, RegistryType<T> type, String path) {
        ResourceLocation id = ResourceLocation.of("modvoxel.nether_stone", path);
        assertTrue(harness.registries.registry(type).contains(id), id + " must be registered in modvoxel.nether_stone");
    }
}
