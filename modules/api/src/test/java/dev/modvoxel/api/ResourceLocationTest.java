package dev.modvoxel.api;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ResourceLocationTest {

    @Test
    void parsesFormatsOrdersAndTryParsesLocations() {
        parsesAndFormatsNamespacedLocations();
        fromPathUsesDefaultNamespace();
        tryParseReturnsEmptyForInvalidInput();
        ordersByNamespaceThenPath();
    }

    private void parsesAndFormatsNamespacedLocations() {
        ResourceLocation location = ResourceLocation.parse("modvoxel.base:blocks/oak_log");

        assertEquals("modvoxel.base", location.namespace());
        assertEquals("blocks/oak_log", location.path());
        assertEquals("modvoxel.base:blocks/oak_log", location.toString());
        assertEquals(ResourceLocation.of("modvoxel.base", "blocks/oak_log"), location);
        assertEquals(location.hashCode(), ResourceLocation.of("modvoxel.base", "blocks/oak_log").hashCode());
    }

    private void fromPathUsesDefaultNamespace() {
        ResourceLocation location = ResourceLocation.fromPath("texture/block/stone.png");

        assertEquals("modvoxel", location.namespace());
        assertEquals("modvoxel:texture/block/stone.png", location.toString());
    }

    @Test
    void rejectsMalformedLocations() {
        String[] invalid = {
                "", "stone", ":stone", "modvoxel:", "modvoxel:a:b", "ModVoxel:stone", "modvoxel:Stone",
                "mod voxel:stone", "modvoxel:stone block", "modvoxel:/stone", "modvoxel:stone/",
                "modvoxel:a//b", "modvoxel:./stone", "modvoxel:a/../b", "..:stone", "modvoxel:bad*name"
        };
        for (String value : invalid) {
            assertThrows(IllegalArgumentException.class, () -> ResourceLocation.parse(value), value);
        }
        assertThrows(IllegalArgumentException.class, () -> ResourceLocation.parse(null));
        assertThrows(IllegalArgumentException.class, () -> ResourceLocation.of("modvoxel", null));
        assertThrows(IllegalArgumentException.class, () -> ResourceLocation.of(null, "stone"));
    }

    private void tryParseReturnsEmptyForInvalidInput() {
        assertTrue(ResourceLocation.tryParse("modvoxel:stone").isPresent());
        assertFalse(ResourceLocation.tryParse("not a location").isPresent());
        assertFalse(ResourceLocation.tryParse(null).isPresent());
    }

    private void ordersByNamespaceThenPath() {
        List<ResourceLocation> locations = new ArrayList<>(List.of(
                ResourceLocation.parse("zeta:a"),
                ResourceLocation.parse("alpha:z"),
                ResourceLocation.parse("alpha:a"),
                ResourceLocation.parse("beta:a")));

        locations.sort(null);

        assertEquals(
                List.of("alpha:a", "alpha:z", "beta:a", "zeta:a"),
                locations.stream().map(ResourceLocation::toString).toList());
        assertTrue(ResourceLocation.parse("alpha:a").compareTo(ResourceLocation.parse("alpha:b")) < 0);
        assertEquals(Optional.of(ResourceLocation.parse("alpha:a")), ResourceLocation.tryParse("alpha:a"));
    }
}
