package dev.modvoxel.app;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.ContentOwnership;
import dev.modvoxel.api.content.ContentProfile;
import dev.modvoxel.api.registry.Registries;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ContentOwnershipTest {

    @TempDir
    Path tempDir;

    @Test
    void runtimeRegistrationsMatchBundledOwnershipTable() throws IOException {
        ContentOwnership ownership = ContentOwnership.load();
        ContentProfile profile = ContentProfile.load();
        assertEquals(1311, ownership.blockCount());
        assertEquals(1686, ownership.itemCount());
        assertEquals(2997, ownership.entries().size());

        ContentOwnership.Entry oakLog = ownership.find("block", "oak_log").orElseThrow();
        assertEquals("modvoxel.wood", oakLog.owner());
        assertEquals(ContentOwnership.Status.THEME, oakLog.status());
        ContentOwnership.Entry torch = ownership.find("block", "torch").orElseThrow();
        assertEquals("modvoxel.workstations", torch.owner());
        assertEquals(ContentOwnership.Status.THEME, torch.status());
        ContentOwnership.Entry air = ownership.find("block", "air").orElseThrow();
        assertEquals("modvoxel.base", air.owner());
        assertEquals(ContentOwnership.Status.PLACEHOLDER, air.status());

        Path mods = Files.createDirectory(tempDir.resolve("mods"));
        String jars = System.getProperty("modvoxel.modJars");
        for (String entry : jars.split(java.util.regex.Pattern.quote(java.io.File.pathSeparator))) {
            Path source = Path.of(entry);
            Files.copy(source, mods.resolve(source.getFileName()));
        }
        try (GameRuntime runtime = GameRuntime.open(
                RuntimeOptions.of(mods, 0L).withDimension(ResourceLocation.parse("modvoxel.base:starter")),
                List.of(), null)) {
            ownership.validate(profile, runtime.registries());
            assertTrue(runtime.registries().registry(Registries.BLOCK)
                    .contains(ResourceLocation.of("modvoxel.wood", "oak_log")));
            assertTrue(runtime.registries().registry(Registries.BLOCK)
                    .contains(ResourceLocation.of("modvoxel.workstations", "torch")));
        }
    }
}
