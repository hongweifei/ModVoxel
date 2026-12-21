package dev.modvoxel.mods.base;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.resource.ClasspathResourceManager;
import dev.modvoxel.api.resource.ResourceException;
import dev.modvoxel.api.resource.ResourceManager;
import org.junit.jupiter.api.Test;

import java.io.InputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ResourceTableTest {

    private static final ResourceLocation BLOCKS_RESOURCE =
            ResourceLocation.of(BaseMod.NAMESPACE, "data/parity/blocks.tsv");
    private static final ResourceLocation ORES_RESOURCE =
            ResourceLocation.of(BaseMod.NAMESPACE, "data/expanded/ores.tsv");

    @Test
    void loadsAllBaseResourceTablesFromTheBaselineModClasspath() {
        try (ResourceManager resources = new ClasspathResourceManager(
                "base-resource-test", ResourceTableTest.class.getClassLoader())) {
            ParityTables parity = ParityTables.load(resources);
            assertEquals(376, parity.blocks().size());
            assertEquals(656, parity.items().size());
            assertEquals(30, parity.biomes().size());
            assertEquals(160, parity.entities().size());
            assertEquals(40, parity.effects().size());
            assertEquals(43, parity.enchantments().size());
            assertEquals(39, parity.blockEntities().size());
            assertEquals(26, parity.menus().size());
            assertEquals(128, parity.particles().size());
            assertEquals(2049, parity.sounds().size());
            assertEquals(6, parity.cooking().size());

            ExpandedTables expanded = ExpandedTables.load(resources);
            assertEquals(7, expanded.ores().size());
            assertEquals(15, expanded.items().size());
            assertEquals(2, expanded.tools().size());
            assertEquals(2, expanded.armor().size());
            assertEquals(15, expanded.cooking().size());
            assertEquals(3, expanded.biomes().size());
        }
    }

    @Test
    void missingOrMalformedResourceTablesFailFastWithResourceIdentity() {
        try (ResourceManager delegate = new ClasspathResourceManager(
                "base-resource-test", ResourceTableTest.class.getClassLoader())) {
            ResourceManager duplicateOrdinal = override(delegate, BLOCKS_RESOURCE,
                    "0\tcoal_ore\n0\tiron_ore\n");
            ResourceException duplicateFailure = assertThrows(ResourceException.class,
                    () -> ParityTables.load(duplicateOrdinal));
            assertEquals(BLOCKS_RESOURCE.toString(), duplicateFailure.resourceId());
            assertTrue(duplicateFailure.getMessage().contains("duplicate key"));

            ResourceManager badPath = override(delegate, BLOCKS_RESOURCE, "0\tBAD_PATH\n");
            ResourceException pathFailure = assertThrows(ResourceException.class,
                    () -> ParityTables.load(badPath));
            assertTrue(pathFailure.getMessage().contains("invalid path"));

            ResourceManager malformedColumns = override(delegate, ORES_RESOURCE,
                    "coal_ore\tdeepslate_coal_ore\n");
            ResourceException columnFailure = assertThrows(ResourceException.class,
                    () -> ExpandedTables.load(malformedColumns));
            assertEquals(ORES_RESOURCE.toString(), columnFailure.resourceId());
            assertTrue(columnFailure.getMessage().contains("expected 6"));
        }
        try (ResourceManager empty = new ResourceManager() {
            @Override
            public InputStream open(ResourceLocation location) {
                throw missing(location);
            }

            @Override
            public byte[] readBytes(ResourceLocation location) {
                throw missing(location);
            }

            @Override
            public String readUtf8(ResourceLocation location) {
                throw missing(location);
            }

            @Override
            public boolean exists(ResourceLocation location) {
                return false;
            }
        }) {
            ResourceException failure = assertThrows(ResourceException.class,
                    () -> ParityTables.load(empty));
            assertEquals(BLOCKS_RESOURCE.toString(), failure.resourceId());
        }
    }

    private static ResourceException missing(ResourceLocation location) {
        return new ResourceException(location, "empty-test", "Resource not found");
    }

    private static ResourceManager override(ResourceManager delegate, ResourceLocation target, String text) {
        return new ResourceManager() {
            @Override
            public InputStream open(ResourceLocation location) {
                if (location.equals(target)) {
                    return new java.io.ByteArrayInputStream(text.getBytes(java.nio.charset.StandardCharsets.UTF_8));
                }
                return delegate.open(location);
            }

            @Override
            public byte[] readBytes(ResourceLocation location) {
                if (location.equals(target)) {
                    return text.getBytes(java.nio.charset.StandardCharsets.UTF_8);
                }
                return delegate.readBytes(location);
            }

            @Override
            public String readUtf8(ResourceLocation location) {
                if (location.equals(target)) {
                    return text;
                }
                return delegate.readUtf8(location);
            }

            @Override
            public boolean exists(ResourceLocation location) {
                return location.equals(target) || delegate.exists(location);
            }
        };
    }
}
