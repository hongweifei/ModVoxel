package dev.modvoxel.mods.kit;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.collision.VoxelShape;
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

class ShapeTableTest {

    @Test
    void loadsBundledDeclarativeShapeTable() {
        ShapeTable table = ShapeTable.loadBundled();
        assertEquals(20, table.size());
        VoxelShape anvil = table.shape("anvil");
        assertEquals(3, anvil.boxCount());
        VoxelShape cauldron = table.shape("cauldron");
        assertEquals(5, cauldron.boxCount());
        VoxelShape plant = table.shape("plant_outline");
        assertEquals(0.25, plant.minX(), 1.0e-12);
        assertEquals(0.875, plant.maxY(), 1.0e-12);
    }

    @Test
    void missingAndMalformedShapeTablesFailFast() {
        ResourceException missing = assertThrows(ResourceException.class,
                () -> ShapeTable.load(resources(Map.of())));
        assertEquals(ShapeTable.RESOURCE.toString(), missing.resourceId());

        assertMalformed("", "empty");
        assertMalformed("# comment only\n", "empty");
        assertMalformed("a.0\ta\t0\t0\t0\t0\t1.5\t1\t1\n", "in [0, 1]");
        assertMalformed("a.0\ta\t0\t0.5\t0\t0\t0.5\t1\t1\n", "positive extent");
        assertMalformed("a.0\ta\t0\t0\t0\t0\t1\t1\t1\na.0\ta\t0\t0\t0\t0\t1\t1\t1\n",
                "duplicate key");
        assertMalformed("a.0\ta\t0\t0\t0\t0\t1\t1\t1\nb.0\tb\t0\t0\t0\t0\t1\t1\t1\n"
                + "a.1\ta\t1\t0\t0\t0\t1\t1\t1\n", "contiguous");
        assertMalformed("a.0\tBadName\t0\t0\t0\t0\t1\t1\t1\n", "shape name");
        assertMalformed("a.1\ta\t1\t0\t0\t0\t1\t1\t1\n", "index 0");
        assertMalformed("BAD\ta\t0\t0\t0\t0\t1\t1\t1\n", "key must be");
    }

    private static void assertMalformed(String text, String expectedMessage) {
        ResourceLocation id = ShapeTable.RESOURCE;
        ResourceManager resources = resources(Map.of(id, text));
        ResourceException failure = assertThrows(ResourceException.class, () -> ShapeTable.load(resources));
        assertEquals(id.toString(), failure.resourceId());
        assertTrue(failure.getMessage().contains(expectedMessage), failure.getMessage());
    }

    private static ResourceManager resources(Map<ResourceLocation, String> entries) {
        return new ResourceManager() {
            @Override
            public InputStream open(ResourceLocation location) {
                return new ByteArrayInputStream(readBytes(location));
            }

            @Override
            public byte[] readBytes(ResourceLocation location) {
                return readUtf8(location).getBytes(StandardCharsets.UTF_8);
            }

            @Override
            public String readUtf8(ResourceLocation location) {
                String value = entries.get(location);
                if (value == null) {
                    throw new ResourceException(location, "test-memory", "Resource not found");
                }
                return value;
            }

            @Override
            public boolean exists(ResourceLocation location) {
                return entries.containsKey(location);
            }
        };
    }
}
