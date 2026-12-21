package dev.modvoxel.mods.flora;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.RegistryType;
import dev.modvoxel.mods.base.BaseTestHarness;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** flora 主题注册所有权与资源归属测试。 */
class FloraRegistrationTest {
    @Test
    void contentIsRegisteredInThemeNamespace() {
        BaseTestHarness harness = BaseTestHarness.boot();
        owned(harness, Registries.BLOCK, "brain_coral");
        owned(harness, Registries.BLOCK, "potted_oak_sapling");
        owned(harness, Registries.BLOCK, "torchflower");
        owned(harness, Registries.BLOCK, "brown_mushroom_block");
        owned(harness, Registries.BLOCK, "dandelion");
        owned(harness, Registries.BLOCK, "cactus");
        owned(harness, Registries.ITEM, "poppy");
    }

    private static <T> void owned(BaseTestHarness harness, RegistryType<T> type, String path) {
        ResourceLocation id = ResourceLocation.of("modvoxel.flora", path);
        assertTrue(harness.registries.registry(type).contains(id), id + " must be registered in modvoxel.flora");
    }
}
