package dev.modvoxel.mods.biomes;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.mods.base.BaseTestHarness;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** 群系主题注册所有权测试。 */
class BiomesRegistrationTest {
    @Test
    void biomeDefinitionsAreRegisteredInThemeNamespace() {
        BaseTestHarness harness = BaseTestHarness.boot();
        assertTrue(harness.registries.registry(Registries.BIOME)
                .contains(ResourceLocation.of("modvoxel.biomes", "plains")));
        assertTrue(harness.registries.registry(Registries.BIOME)
                .contains(ResourceLocation.of("modvoxel.biomes", "snowy_plains")));
        assertTrue(harness.registries.registry(Registries.BIOME)
                .contains(ResourceLocation.of("modvoxel.biomes", "deep_dark")));
        assertTrue(harness.registries.registry(Registries.BIOME)
                .contains(ResourceLocation.of("modvoxel.biomes", "dripstone_caves")));
        assertTrue(harness.registries.registry(Registries.BIOME)
                .contains(ResourceLocation.of("modvoxel.biomes", "lush_caves")));
        assertTrue(harness.registries.registry(Registries.BIOME)
                .contains(ResourceLocation.of("modvoxel.biomes", "meadow")));
    }
}
