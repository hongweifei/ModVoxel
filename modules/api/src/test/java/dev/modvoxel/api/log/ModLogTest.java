package dev.modvoxel.api.log;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ModLogTest {

    @Test
    void formatsMessagesAndRespectsLevelThresholds() {
        formatsIndexedPlaceholdersAndEscapedBraces();
        rejectsMalformedFormattingAndArgumentMismatches();
        levelsRespectThresholdFromMostSevereToTrace();
    }

    @Test
    void streamAndFactoryLoggersFilterAndValidate() {
        streamLoggerFiltersLevelsAndWritesStableLines();
        disabledLevelsDoNotFormatOrEmit();
        enabledLevelsFailFastOnBadFormatting();
        factoriesCreateNamedLoggersAndValidateArguments();
    }

    private void formatsIndexedPlaceholdersAndEscapedBraces() {
        assertEquals("Loaded 3 of mods: {ok}", ModLog.format("Loaded {0} of {1}: {{ok}}", 3, "mods"));
        assertEquals("b-a-b", ModLog.format("{1}-{0}-{1}", "a", "b"));
        assertEquals("x null", ModLog.format("x {0}", (Object) null));
        assertEquals("no args", ModLog.format("no args"));
        assertEquals("arg0", ModLog.format("{00}", "arg0"));
        assertEquals("literal {0}", ModLog.format("literal {{0}}"));
    }

    private void rejectsMalformedFormattingAndArgumentMismatches() {
        assertThrows(IllegalArgumentException.class, () -> ModLog.format("unclosed {0", "x"));
        assertThrows(IllegalArgumentException.class, () -> ModLog.format("empty {}", "x"));
        assertThrows(IllegalArgumentException.class, () -> ModLog.format("bad {x}", "x"));
        assertThrows(IllegalArgumentException.class, () -> ModLog.format("missing {1}", "only-one"));
        assertThrows(IllegalArgumentException.class, () -> ModLog.format("unused argument", "extra"));
        assertThrows(IllegalArgumentException.class, () -> ModLog.format("unmatched }", "x"));
        assertThrows(IllegalArgumentException.class, () -> ModLog.format("overflow {999999999999999999999}", "x"));
        assertThrows(NullPointerException.class, () -> ModLog.format(null));
        assertThrows(NullPointerException.class, () -> ModLog.format("x {0}", (Object[]) null));
    }

    private void levelsRespectThresholdFromMostSevereToTrace() {
        assertTrue(ModLog.Level.ERROR.isEnabledBy(ModLog.Level.WARN));
        assertTrue(ModLog.Level.WARN.isEnabledBy(ModLog.Level.WARN));
        assertFalse(ModLog.Level.INFO.isEnabledBy(ModLog.Level.WARN));
        assertTrue(ModLog.Level.INFO.isEnabledBy(ModLog.Level.INFO));
        assertFalse(ModLog.Level.DEBUG.isEnabledBy(ModLog.Level.INFO));
        assertTrue(ModLog.Level.DEBUG.isEnabledBy(ModLog.Level.DEBUG));
        assertFalse(ModLog.Level.TRACE.isEnabledBy(ModLog.Level.DEBUG));
        assertTrue(ModLog.Level.TRACE.isEnabledBy(ModLog.Level.TRACE));
        assertThrows(NullPointerException.class, () -> ModLog.Level.INFO.isEnabledBy(null));
    }

    private void streamLoggerFiltersLevelsAndWritesStableLines() {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        PrintStream output = new PrintStream(bytes, true, StandardCharsets.UTF_8);
        ModLog log = ModLogs.stderr("test.log", ModLog.Level.DEBUG, output);

        assertEquals("test.log", log.name());
        assertTrue(log.isEnabled(ModLog.Level.DEBUG));
        assertFalse(log.isEnabled(ModLog.Level.TRACE));

        log.info("Loaded {0} mod(s) from {1}", 2, "mods");
        log.debug("Debug {0}", "detail");
        log.trace("not emitted {0}", "hidden");
        output.flush();

        assertEquals(
                "[INFO] test.log: Loaded 2 mod(s) from mods" + System.lineSeparator()
                        + "[DEBUG] test.log: Debug detail" + System.lineSeparator(),
                bytes.toString(StandardCharsets.UTF_8));
    }

    private void disabledLevelsDoNotFormatOrEmit() {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        PrintStream output = new PrintStream(bytes, true, StandardCharsets.UTF_8);
        ModLog log = ModLogs.stderr("test.disabled", ModLog.Level.INFO, output);

        log.debug("malformed {0", "never-formatted");
        log.log(ModLog.Level.TRACE, "unused argument check skipped", "extra");
        log.error("Enabled {0}", "error");
        output.flush();

        assertEquals(
                "[ERROR] test.disabled: Enabled error" + System.lineSeparator(),
                bytes.toString(StandardCharsets.UTF_8));
    }

    private void enabledLevelsFailFastOnBadFormatting() {
        PrintStream output = new PrintStream(new ByteArrayOutputStream(), true, StandardCharsets.UTF_8);
        ModLog log = ModLogs.stderr("test.fail", ModLog.Level.DEBUG, output);

        assertThrows(IllegalArgumentException.class, () -> log.info("missing {1}", "one"));
        assertThrows(IllegalArgumentException.class, () -> log.info("unused argument", "one"));
        assertThrows(NullPointerException.class, () -> log.info("x", (Object[]) null));
        assertThrows(NullPointerException.class, () -> log.log(null, "x"));
        assertThrows(NullPointerException.class, () -> log.log(ModLog.Level.INFO, null));
        assertThrows(NullPointerException.class, () -> log.isEnabled(null));
    }

    private void factoriesCreateNamedLoggersAndValidateArguments() {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        PrintStream output = new PrintStream(bytes, true, StandardCharsets.UTF_8);
        ModLogFactory factory = ModLogs.stderrFactory(ModLog.Level.WARN, output);

        ModLog first = factory.create("first");
        ModLog second = factory.create("second");
        first.warn("one {0}", 1);
        second.error("two {0}", 2);
        second.info("hidden");
        output.flush();

        assertEquals(
                "[WARN] first: one 1" + System.lineSeparator()
                        + "[ERROR] second: two 2" + System.lineSeparator(),
                bytes.toString(StandardCharsets.UTF_8));
        assertThrows(IllegalArgumentException.class, () -> factory.create(" "));
        assertThrows(NullPointerException.class, () -> factory.create(null));
        assertThrows(NullPointerException.class, () -> ModLogs.stderrFactory(null));
        assertThrows(NullPointerException.class, () -> ModLogs.stderrFactory(ModLog.Level.INFO, null));
        assertThrows(NullPointerException.class, () -> ModLogs.stderr(null));
        assertThrows(IllegalArgumentException.class, () -> ModLogs.stderr(""));
    }
}
