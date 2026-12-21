package dev.modvoxel.desktop.config;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.resource.ResourceException;
import dev.modvoxel.client.resource.ClientResources;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ClientDefaultsTest {

    @Test
    void loadsDefaultsRangesAndAllowedValuesFromCoreResource() {
        ClientDefaults defaults = ClientDefaults.get();
        assertEquals(22, defaults.settingSpecs().size());
        assertEquals(21, defaults.cliSpecs().size());
        assertEquals(2, defaults.windowSpecs().size());
        assertEquals(960, defaults.windowWidth());
        assertEquals(540, defaults.windowHeight());
        assertEquals("dark", defaults.defaultTheme());
        assertEquals("en_us", defaults.defaultLanguage());
        assertEquals(0.0f, defaults.defaultUiScale(), 1.0e-6f);
        assertEquals(1.0, defaults.setting("uiScale").min(), 1.0e-6);
        assertEquals(3.0, defaults.setting("uiScale").max(), 1.0e-6);
        assertEquals(0.0, defaults.setting("uiScale").requireAuto(), 1.0e-6);
        assertEquals(6, defaults.settingInt("renderDistance"));
        assertEquals(2, defaults.setting("renderDistance").minInt());
        assertEquals(16, defaults.setting("renderDistance").maxInt());
        assertEquals(50.0, defaults.setting("fov").min(), 1.0e-6);
        assertEquals(110.0, defaults.setting("fov").max(), 1.0e-6);
        assertEquals(1, defaults.setting("resolutionWidth").minInt());
        assertEquals(7680, defaults.setting("resolutionWidth").maxInt());
        assertEquals(0.2, defaults.setting("mouseSensitivity").min(), 1.0e-6);
        assertEquals(3.0, defaults.setting("mouseSensitivity").max(), 1.0e-6);
        assertEquals(0.8f, defaults.settingFloat("masterVolume"), 1.0e-6f);
        assertEquals(0.6f, defaults.settingFloat("musicVolume"), 1.0e-6f);
        assertEquals(0.8f, defaults.settingFloat("effectsVolume"), 1.0e-6f);
        assertEquals(0.65f, defaults.settingFloat("ambientVolume"), 1.0e-6f);
        assertEquals("", defaults.settingString("audioDevice"));
        assertEquals(List.of("dark", "light", "high-contrast"), defaults.setting("theme").allowed());
        assertEquals(List.of("en_us", "zh_cn"), defaults.setting("language").allowed());
        assertEquals("WINDOWED", defaults.settingString("windowMode"));
        assertEquals(3, defaults.setting("windowMode").allowed().size());
        assertEquals("opengl", defaults.cliString("backend"));
        assertEquals(List.of("opengl", "gles", "vulkan"), defaults.cli("backend").allowed());
        assertEquals("mods", defaults.cliString("mods"));
        assertTrue(defaults.cliBool("vsync"));
        assertEquals(0, defaults.cliInt("frames"));
        assertEquals(0L, defaults.cliLong("seed"));
        assertEquals(0.25f, defaults.cliFloat("timeOfDay"), 1.0e-6f);
        assertEquals(0.0, defaults.cli("timeOfDay").min(), 1.0e-6);
        assertEquals(1.0, defaults.cli("timeOfDay").max(), 1.0e-6);
        assertEquals("none", defaults.cliString("screen"));
        assertEquals(24, defaults.cli("screen").allowed().size());
        assertEquals(1568, defaults.resizeTestWidth());
        assertEquals(1056, defaults.resizeTestHeight());
        assertEquals(30, defaults.resizeTestMinFrames());
        assertEquals("", defaults.cliString("audioDevice"));
        assertThrows(IllegalStateException.class, () -> defaults.setting("unknown"));
    }

    @Test
    void missingAndMalformedDefaultsFailFast() {
        ResourceException missing = assertThrows(ResourceException.class,
                () -> ClientDefaults.load(ClientResources.manager(),
                        ResourceLocation.of("modvoxel", "config/missing-client-defaults.tsv")));
        assertTrue(missing.getMessage().contains("missing-client-defaults.tsv"));

        String valid = ClientResources.readUtf8(ClientDefaults.RESOURCE);
        assertMalformed(valid + "setting.unknown\tstring\tx\t\t\t\t\n", "unknown key 'setting.unknown'");
        assertMalformed(valid.replace(
                "setting.theme\tenum\tdark\t\t\tdark|light|high-contrast\t\n", ""),
                "missing required key 'setting.theme'");
        assertMalformed(valid + "window.width\tint\t960\t1\t\t\t\n", "duplicate key 'window.width'");
        assertMalformed(valid.replace("setting.vsync\tbool\t", "setting.vsync\tboolean\t"),
                "unknown type 'boolean'");
        assertMalformed(valid.replace(
                "setting.renderDistance\tint\t6\t2\t16\t",
                "setting.renderDistance\tint\t99\t2\t16\t"), "above max");
        assertMalformed(valid.replace(
                "setting.theme\tenum\tdark\t\t\tdark|light|high-contrast\t",
                "setting.theme\tenum\tneon\t\t\tdark|light|high-contrast\t"), "not in allowed values");
        assertMalformed(valid.replace(
                "setting.language\tenum\ten_us\t\t\ten_us|zh_cn",
                "setting.language\tenum\ten_us"), "expected 7 tab-separated columns");
        assertMalformed(valid.replace(
                "setting.fov\tfloat\t70.0\t50.0\t110.0\t",
                "setting.fov\tfloat\t70.0\tabc\t110.0\t"), "invalid min 'abc'");
        assertMalformed(valid.replace(
                "setting.uiScale\tfloat\t0.0\t1.0\t3.0\t\t0.0",
                "setting.uiScale\tfloat\t0.0\t1.0\t3.0\t\t"), "below min");
        assertMalformed(valid.replace(
                "setting.theme\tenum\tdark\t\t\tdark|light|high-contrast\t",
                "setting.theme\tenum\tdark\t\t\tdark|light|high-contrast\t0.0"), "auto value is only valid");
        assertMalformed("# only a comment\n", "missing defaults header");
    }

    private static void assertMalformed(String text, String expectedFragment) {
        IllegalArgumentException failure = assertThrows(IllegalArgumentException.class,
                () -> ClientDefaults.parse("test-defaults.tsv", text));
        assertTrue(failure.getMessage().contains(expectedFragment), failure.getMessage());
    }
}
