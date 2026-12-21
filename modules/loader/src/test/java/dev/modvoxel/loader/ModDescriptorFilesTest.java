package dev.modvoxel.loader;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ModDescriptorFilesTest {

    @Test
    void rejectsOversizedExplodedDescriptor() throws IOException {
        try (TestMods.WorkDir work = TestMods.workDir()) {
            Path root = work.path("oversized");
            Files.writeString(root.resolve(DirectoryModLocator.DESCRIPTOR_NAME),
                    "x".repeat(1_048_577), StandardCharsets.UTF_8);

            ModLoadException failure = assertThrows(ModLoadException.class, () -> ModDescriptorFiles.readDirectory(root));
            assertTrue(failure.getMessage().contains("exceeds"));
        }
    }
}
