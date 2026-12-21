package dev.modvoxel.mods.kit;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.resource.ResourceException;
import dev.modvoxel.api.resource.ResourceManager;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ResourceTsvTest {

    private static final ResourceLocation ID = ResourceLocation.of("modvoxel.test", "data/table.tsv");

    @Test
    void loadsStrictRowsInOrderAndSkipsCommentsAndBlankLines() {
        ResourceManager resources = resources(Map.of(ID, "\uFEFF# 注释\n\n0\tfoo\n1\tbar\n"));
        List<ResourceTsv.Row> rows = ResourceTsv.load(resources, ID, 2);
        assertEquals(2, rows.size());
        assertEquals("0", rows.get(0).key());
        assertEquals("foo", rows.get(0).column(1));
        assertEquals(3, rows.get(0).lineNumber());
        assertEquals("bar", rows.get(1).column(1));
        assertEquals(4, rows.get(1).lineNumber());
    }

    @Test
    void missingResourceFailsFast() {
        ResourceManager resources = resources(Map.of());
        ResourceException failure = assertThrows(ResourceException.class,
                () -> ResourceTsv.load(resources, ID, 2));
        assertEquals(ID.toString(), failure.resourceId());
    }

    @Test
    void rejectsMalformedRowsAndDuplicateKeys() {
        assertMalformed("0\tfoo\textra\n", 2, "expected 2");
        assertMalformed("0\t\n", 2, "non-empty");
        assertMalformed("0\t foo\n", 2, "non-empty");
        assertMalformed("0\tfoo\n0\tbar\n", 2, "duplicate key");
        assertMalformed("0\tfoo\n1\tbar\n", 1, "expected 1");
    }

    private static void assertMalformed(String text, int columns, String expectedMessage) {
        ResourceManager resources = resources(Map.of(ID, text));
        ResourceException failure = assertThrows(ResourceException.class,
                () -> ResourceTsv.load(resources, ID, columns));
        assertEquals(ID.toString(), failure.resourceId());
        if (expectedMessage != null) {
            org.junit.jupiter.api.Assertions.assertTrue(
                    failure.getMessage().contains(expectedMessage), failure.getMessage());
        }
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
