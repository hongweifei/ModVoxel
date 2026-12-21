package dev.modvoxel.mods.deepfreeze;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.resource.ClasspathResourceManager;
import dev.modvoxel.api.resource.ResourceException;
import dev.modvoxel.api.resource.ResourceManager;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DeepFreezeTablesTest {

    private static final ResourceLocation RECIPES = ResourceLocation.of(
            "modvoxel.deepfreeze", "data/recipes.tsv");

    @Test
    void loadsBundledDeepFreezeTablesAndPreservesCounts() {
        try (ResourceManager resources = new ClasspathResourceManager(
                "deepfreeze-resource-test", DeepFreezeTablesTest.class.getClassLoader())) {
            DeepFreezeTables tables = DeepFreezeTables.load(resources);
            assertEquals(2, tables.biomes().size());
            assertEquals(28, tables.stonecutting().size());
            assertEquals(2, tables.potions().size());
            assertEquals(3, tables.progress().size());
            assertEquals(22, tables.recipes().size());
            assertEquals(1, tables.jukeboxSongs().size());
            assertEquals(1, tables.sulfurArchetypes().size());
            assertEquals(2, tables.entities().size());
        }
    }

    @Test
    void missingAndMalformedRecipeTablesFailFast() {
        try (ResourceManager delegate = new ClasspathResourceManager(
                "deepfreeze-resource-test", DeepFreezeTablesTest.class.getClassLoader())) {
            ResourceManager unknownKind = override(delegate, RECIPES,
                    "packed_ice_bricks\tunknown\tpacked_ice\tpacked_ice_bricks\t4\n");
            ResourceException kindFailure = assertThrows(ResourceException.class,
                    () -> DeepFreezeTables.load(unknownKind));
            assertEquals(RECIPES.toString(), kindFailure.resourceId());
            assertTrue(kindFailure.getMessage().contains("unknown recipe template"));

            ResourceManager badCount = override(delegate, RECIPES,
                    "packed_ice_bricks\tshapeless_2x2\tpacked_ice\tpacked_ice_bricks\t0\n");
            ResourceException countFailure = assertThrows(ResourceException.class,
                    () -> DeepFreezeTables.load(badCount));
            assertTrue(countFailure.getMessage().contains("column 'count'"));
        }
        ResourceManager empty = new ResourceManager() {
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
        };
        ResourceException failure = assertThrows(ResourceException.class,
                () -> DeepFreezeTables.load(empty));
        assertEquals(ResourceLocation.of("modvoxel.deepfreeze", "data/biomes.tsv").toString(),
                failure.resourceId());
    }

    private static ResourceException missing(ResourceLocation location) {
        return new ResourceException(location, "empty-test", "Resource not found");
    }

    private static ResourceManager override(ResourceManager delegate, ResourceLocation target, String text) {
        return new ResourceManager() {
            @Override
            public InputStream open(ResourceLocation location) {
                if (location.equals(target)) {
                    return new ByteArrayInputStream(text.getBytes(StandardCharsets.UTF_8));
                }
                return delegate.open(location);
            }

            @Override
            public byte[] readBytes(ResourceLocation location) {
                if (location.equals(target)) {
                    return text.getBytes(StandardCharsets.UTF_8);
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
