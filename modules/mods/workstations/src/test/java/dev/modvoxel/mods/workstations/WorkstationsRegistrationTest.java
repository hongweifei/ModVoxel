package dev.modvoxel.mods.workstations;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.RegistryType;
import dev.modvoxel.mods.base.BaseTestHarness;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** workstations 主题注册所有权与资源归属测试。 */
class WorkstationsRegistrationTest {
    @Test
    void contentIsRegisteredInThemeNamespace() {
        BaseTestHarness harness = BaseTestHarness.boot();
        owned(harness, Registries.BLOCK, "chiseled_bookshelf");
        owned(harness, Registries.BLOCK, "lectern");
        owned(harness, Registries.BLOCK, "enchanting_table");
        owned(harness, Registries.BLOCK, "brewing_stand");
        owned(harness, Registries.BLOCK, "cauldron");
        owned(harness, Registries.BLOCK, "trapped_chest");
        owned(harness, Registries.BLOCK_ENTITY_TYPE, "brewing_stand");
        owned(harness, Registries.MENU, "anvil");
        owned(harness, Registries.RECIPE, "lectern");
        owned(harness, Registries.BLOCK, "crafting_table");
        owned(harness, Registries.BLOCK, "chest");
        owned(harness, Registries.RECIPE, "torch");
    }

    private static <T> void owned(BaseTestHarness harness, RegistryType<T> type, String path) {
        ResourceLocation id = ResourceLocation.of("modvoxel.workstations", path);
        assertTrue(harness.registries.registry(type).contains(id), id + " must be registered in modvoxel.workstations");
    }
}
