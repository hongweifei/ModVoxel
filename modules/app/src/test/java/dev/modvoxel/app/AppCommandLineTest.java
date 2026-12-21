package dev.modvoxel.app;

import dev.modvoxel.api.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AppCommandLineTest {

    @Test
    void parsesOptionsRejectsMalformedInputAndDetectsHelp() {
        parsesDefaultsAndAllOptions();
        rejectsMalformedOptionsAndDetectsHelp();
    }

    private void parsesDefaultsAndAllOptions() {
        AppCommandLine.Arguments defaults = AppCommandLine.parse(new String[0]);
        assertEquals(Path.of("mods"), defaults.modsDirectory());
        assertEquals(0L, defaults.seed());
        assertNull(defaults.dimension());
        assertEquals(20, defaults.ticks());
        assertNull(defaults.save());

        AppCommandLine.Arguments parsed = AppCommandLine.parse(new String[] {
                "--mods", "custom", "--seed", "42", "--dimension", "example:overworld",
                "--ticks", "7", "--save", "world.mvxw"
        });
        assertEquals(Path.of("custom"), parsed.modsDirectory());
        assertEquals(42L, parsed.seed());
        assertEquals(ResourceLocation.parse("example:overworld"), parsed.dimension());
        assertEquals(7, parsed.ticks());
        assertEquals(Path.of("world.mvxw"), parsed.save());
    }

    private void rejectsMalformedOptionsAndDetectsHelp() {
        assertTrue(AppCommandLine.isHelp(new String[] {"--help"}));
        assertTrue(AppCommandLine.isHelp(new String[] {"--ticks", "1", "-h"}));
        assertFalse(AppCommandLine.isHelp(new String[0]));

        assertThrows(IllegalArgumentException.class, () -> AppCommandLine.parse(new String[] {"--unknown"}));
        assertThrows(IllegalArgumentException.class, () -> AppCommandLine.parse(new String[] {"--mods"}));
        assertThrows(IllegalArgumentException.class, () -> AppCommandLine.parse(new String[] {"--seed", "x"}));
        assertThrows(IllegalArgumentException.class, () -> AppCommandLine.parse(new String[] {"--ticks", "-1"}));
    }
}
