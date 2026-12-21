package dev.modvoxel.android;

import dev.modvoxel.android.mods.BundledMods;

import dev.modvoxel.api.mod.ModDescriptor;
import dev.modvoxel.loader.ModSource;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BundledModsTest {

    @Test
    void bundledModsLoadInDependencyOrder() {
        bundledDescriptorsCoverAllModsInDependencyOrder();
        sourcesArePreloadedInDependencyOrder();
    }

    void bundledDescriptorsCoverAllModsInDependencyOrder() {
        List<ModDescriptor> descriptors = BundledMods.descriptors();
        assertEquals(8, descriptors.size());
        assertEquals(List.of(
                        "modvoxel.base",
                        "modvoxel.color",
                        "modvoxel.copper",
                        "modvoxel.deepfreeze",
                        "modvoxel.stone",
                        "modvoxel.tools",
                        "modvoxel.wood",
                        "modvoxel.worldgen"),
                descriptors.stream().map(ModDescriptor::id).toList());
        assertEquals(descriptors.get(0), BundledMods.baseDescriptor());
        assertEquals(BundledMods.BASE_MOD_ID, BundledMods.baseDescriptor().id());
        assertEquals(List.of(BundledMods.BASE_ENTRYPOINT), BundledMods.baseDescriptor().entrypoints());
        assertEquals(BundledMods.reservedModIds(), descriptors.stream().map(ModDescriptor::id).toList());

        Set<String> seen = new HashSet<>();
        for (int index = 0; index < descriptors.size(); index++) {
            ModDescriptor descriptor = descriptors.get(index);
            assertTrue(seen.add(descriptor.id()), "duplicate bundled id " + descriptor.id());
            for (var dependency : descriptor.dependencies()) {
                assertTrue(seen.contains(dependency.modId()),
                        descriptor.id() + " must be ordered after dependency " + dependency.modId());
            }
            assertEquals(1, descriptor.entrypoints().size());
        }
        ModDescriptor worldgen = descriptors.get(descriptors.size() - 1);
        assertEquals("modvoxel.worldgen", worldgen.id());
        assertEquals("dev.modvoxel.mods.worldgen.WorldGenMod", worldgen.entrypoints().get(0));
        assertEquals(7, worldgen.dependencies().size());
    }

    void sourcesArePreloadedInDependencyOrder() {
        List<ModSource> sources = BundledMods.sources(BundledModsTest.class.getClassLoader());
        assertEquals(8, sources.size());
        List<ModDescriptor> descriptors = BundledMods.descriptors();
        for (int index = 0; index < sources.size(); index++) {
            ModSource source = sources.get(index);
            assertEquals(descriptors.get(index), source.descriptor());
            assertTrue(source.origin().startsWith("preloaded:" + descriptors.get(index).id()));
        }
    }
}
