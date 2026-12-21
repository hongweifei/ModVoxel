package dev.modvoxel.tools;

import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ToolOptionsTest {

    @Test
    void parsesDefaultsFlagsAndRejectsInvalidOptions() {
        demoDefaultsMatchDocumentedValues();
        parsesDemoAndInfoFlags();
        rejectsUnknownOptionsAndMissingValues();
    }

    private void demoDefaultsMatchDocumentedValues() {
        ToolOptions.Demo options = ToolOptions.Demo.parse(List.of());

        assertEquals(Path.of("mods"), options.modsDirectory());
        assertEquals(Path.of(".work", "tools-demo"), options.workDirectory());
    }

    private void parsesDemoAndInfoFlags() {
        ToolOptions.Demo demo = ToolOptions.Demo.parse(
                List.of("--mods", "custom-mods", "--work-dir", "custom-work"));
        assertEquals(Path.of("custom-mods"), demo.modsDirectory());
        assertEquals(Path.of("custom-work"), demo.workDirectory());

        ToolOptions.Info info = ToolOptions.Info.parse(List.of("--mods", "custom-mods"));
        assertEquals(Path.of("custom-mods"), info.modsDirectory());
    }

    private void rejectsUnknownOptionsAndMissingValues() {
        IllegalArgumentException unknown = assertThrows(
                IllegalArgumentException.class, () -> ToolOptions.Demo.parse(List.of("--unknown")));
        assertTrue(unknown.getMessage().contains("Unknown demo option '--unknown'"));

        IllegalArgumentException infoUnknown = assertThrows(
                IllegalArgumentException.class, () -> ToolOptions.Info.parse(List.of("--work-dir")));
        assertTrue(infoUnknown.getMessage().contains("Unknown info option '--work-dir'"));

        IllegalArgumentException missing = assertThrows(
                IllegalArgumentException.class, () -> ToolOptions.Demo.parse(List.of("--mods")));
        assertTrue(missing.getMessage().contains("requires a value"));
    }
}
