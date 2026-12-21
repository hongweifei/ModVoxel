package dev.modvoxel.client.resource;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.resource.ResourceException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ClientResourcesTest {

    @Test
    void resolvesPackagedCoreResourcesByNamespaceAndReportsMissingPaths() {
        String enUs = ClientResources.readUtf8("modvoxel:ui/strings/en_us.tsv");
        assertTrue(enUs.contains("inv.recipe_hint"));

        ResourceLocation missing = ResourceLocation.of("modvoxel", "ui/strings/missing.tsv");
        ResourceException failure = assertThrows(
                ResourceException.class, () -> ClientResources.readUtf8(missing));
        assertTrue(failure.getMessage().contains(missing.toString()));
        assertTrue(failure.getMessage().contains("classpath:modvoxel-core"));

        ResourceException invalid = assertThrows(
                ResourceException.class, () -> ClientResources.readUtf8("ui/strings/en_us.tsv"));
        assertTrue(invalid.getMessage().contains("Invalid resource location"));
    }
}
