package dev.modvoxel.desktop;

import dev.modvoxel.desktop.config.ClientDefaults;
import dev.modvoxel.desktop.config.ClientOptions;
import dev.modvoxel.render.BackendKind;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ClientOptionsTest {
    @Test
    void parsesDefaultsBackendsAndFullConfiguration() {
        parsesImeDebugFlag();
        parsesAllSupportedBackends();
        unknownBackendFailsWithSupportedNames();
        parsesFullClientConfiguration();
        defaultsAreSensible();
    }

    @Test
    void parsesUiAppearanceBenchmarkAndWaterOptions() {
        parsesUiAppearanceFlagsAndRejectsInvalidValues();
        parsesBenchmarkAndWaterCaptureOptions();
    }

    private void parsesImeDebugFlag() {
        assertFalse(ClientOptions.parse(new String[0]).imeDebug());
        assertTrue(ClientOptions.parse(new String[] {"--ime-debug"}).imeDebug());
        assertTrue(ClientOptions.usage().contains("--ime-debug"));
    }

    private void parsesAllSupportedBackends() {
        assertEquals(BackendKind.OPENGL, ClientOptions.parse(new String[] {"--backend", "opengl"}).backend());
        assertEquals(BackendKind.OPENGL_ES, ClientOptions.parse(new String[] {"--backend", "gles"}).backend());
        assertEquals(BackendKind.VULKAN, ClientOptions.parse(new String[] {"--backend", "vulkan"}).backend());
    }

    private void unknownBackendFailsWithSupportedNames() {
        IllegalArgumentException failure = assertThrows(
                IllegalArgumentException.class,
                () -> ClientOptions.parse(new String[] {"--backend", "metal"}));
        assertTrue(failure.getMessage().contains("metal"));
        assertTrue(failure.getMessage().contains("opengl"));
        assertTrue(failure.getMessage().contains("gles"));
        assertTrue(failure.getMessage().contains("vulkan"));
        assertThrows(IllegalArgumentException.class, () -> ClientOptions.parseBackend("opengl3"));
        assertThrows(IllegalArgumentException.class, () -> ClientOptions.parseBackend(""));
    }

    private void parsesFullClientConfiguration() {
        ClientOptions options = ClientOptions.parse(new String[] {
                "--mods", ".work/mods",
                "--backend", "opengl",
                "--width", "960",
                "--height", "540",
                "--frames", "30",
                "--screenshot", ".work/render-smoke/opengl.png",
                "--seed", "42",
                "--fly",
                "--time-of-day", "0.75",
                "--demo",
                "--screen", "inventory"
        });
        assertEquals(Path.of(".work/mods").toAbsolutePath().normalize(), options.modsDirectory());
        assertEquals(BackendKind.OPENGL, options.backend());
        assertEquals(960, options.width());
        assertEquals(540, options.height());
        assertEquals(30, options.frames());
        assertEquals(Path.of(".work/render-smoke/opengl.png"), options.screenshot());
        assertEquals(42L, options.seed());
        assertTrue(options.fly());
        assertEquals(0.75f, options.timeOfDay(), 1.0e-9f);
        assertTrue(options.demo());
        assertEquals(ClientOptions.ScreenOption.INVENTORY, options.screen());
        for (String name : new String[] {"none", "inventory", "inventory-crafting", "inventory-equipment",
                "pause", "pause-confirm", "debug", "title", "worlds",
                "settings", "settings-controls", "settings-audio", "settings-language",
                "settings-accessibility", "settings-mods", "settings-about", "chat", "death",
                "loading", "hud", "container", "furnace"}) {
            ClientOptions parsed = ClientOptions.parse(new String[] {"--screen", name});
            assertEquals(ClientOptions.ScreenOption.parse(name), parsed.screen());
        }

        ClientOptions resize = ClientOptions.parse(new String[] {"--resize-test", "--screenshot", "out.png"});
        assertTrue(resize.resizeTest());
        assertFalse(resize.noConfig());
        assertEquals(1568, resize.width());
        assertEquals(1056, resize.height());
        assertEquals(30, resize.frames());
        assertTrue(resize.screenshot().endsWith("out.png"));

        ClientOptions explicit = ClientOptions.parse(new String[] {
                "--resize-test", "--width", "800", "--height", "600", "--frames", "5", "--no-config"
        });
        assertEquals(800, explicit.width());
        assertEquals(600, explicit.height());
        assertEquals(30, explicit.frames(), "resize test always runs all five stages");
        assertTrue(explicit.noConfig());
        assertEquals(ClientOptions.ScreenOption.INVENTORY_CRAFTING,
                ClientOptions.parse(new String[] {"--screen", "inventory-crafting"}).screen());
        assertEquals(ClientOptions.ScreenOption.INVENTORY_EQUIPMENT,
                ClientOptions.parse(new String[] {"--screen", "inventory-equipment"}).screen());
        assertEquals(ClientOptions.ScreenOption.PAUSE_CONFIRM,
                ClientOptions.parse(new String[] {"--screen", "pause-confirm"}).screen());
    }

    private void defaultsAreSensible() {
        ClientOptions options = ClientOptions.parse(new String[0]);
        assertEquals(Path.of("mods").toAbsolutePath().normalize(), options.modsDirectory());
        assertEquals(BackendKind.OPENGL, options.backend());
        assertEquals(960, options.width());
        assertEquals(540, options.height());
        assertEquals(0, options.frames());
        assertNull(options.screenshot());
        assertEquals(0L, options.seed());
        assertTrue(!options.fly() && !options.demo());
        assertEquals(ClientOptions.ScreenOption.NONE, options.screen());
        assertEquals(0.25f, options.timeOfDay(), 1.0e-9f);
        assertEquals(0.0f, ClientOptions.parse(new String[] {"--time-of-day", "1.0"}).timeOfDay(), 1.0e-9f);
        ClientOptions parsedVulkan = ClientOptions.parse(new String[] {
                "--mods", "mods", "--backend", "vulkan", "--width", "800", "--height", "600",
                "--frames", "3", "--seed", "7"
        });
        assertEquals(ClientOptions.ScreenOption.NONE, parsedVulkan.screen());
        ClientOptions parsedGles = ClientOptions.parse(new String[] {
                "--mods", "mods", "--backend", "gles", "--width", "800", "--height", "600",
                "--frames", "3", "--seed", "7", "--fly", "--time-of-day", "0.5", "--demo"
        });
        assertEquals(ClientOptions.ScreenOption.NONE, parsedGles.screen());
        assertTrue(parsedGles.fly() && parsedGles.demo());
        assertTrue(ClientOptions.usage().contains("--screen"));
        assertTrue(ClientOptions.usage().contains("--benchmark"));
        assertTrue(ClientOptions.usage().contains("--underwater"));
        assertTrue(ClientOptions.usage().contains("--water-view"));
        assertTrue(ClientOptions.usage().contains("--theme"));
        assertTrue(ClientOptions.usage().contains("--ui-scale"));
        assertTrue(ClientOptions.usage().contains("--language"));
        assertTrue(ClientOptions.usage().contains("--resize-test"));
        assertTrue(ClientOptions.usage().contains("--no-config"));
        assertEquals("dark", parsedGles.theme());
        assertEquals(0.0f, parsedGles.uiScale(), 1.0e-6f);
        assertEquals("en_us", parsedGles.language());
        assertTrue(!parsedGles.underwater() && !parsedGles.waterView());
    }

    private void parsesUiAppearanceFlagsAndRejectsInvalidValues() {
        ClientOptions options = ClientOptions.parse(new String[] {
                "--theme", "high-contrast", "--ui-scale", "1.5", "--language", "zh_cn"
        });
        assertEquals("high-contrast", options.theme());
        assertEquals(1.5f, options.uiScale(), 1.0e-6f);
        assertEquals("zh_cn", options.language());
        assertEquals(0.0f, ClientOptions.parse(new String[] {"--ui-scale", "auto"}).uiScale(), 1.0e-6f);
        ClientDefaults.Spec uiScaleSpec = ClientDefaults.get().setting("uiScale");
        assertEquals(0.0f, ClientOptions.parse(new String[] {"--ui-scale", "0"}).uiScale(), 1.0e-6f);
        assertEquals(1.0f, ClientOptions.parse(new String[] {"--ui-scale", "1.0"}).uiScale(), 1.0e-6f);
        assertEquals(3.0f, ClientOptions.parse(new String[] {"--ui-scale", "3.0"}).uiScale(), 1.0e-6f);
        String usage = ClientOptions.usage();
        assertTrue(usage.contains("--ui-scale auto|" + uiScaleSpec.min() + ".." + uiScaleSpec.max()), usage);
        assertTrue(usage.contains("--time-of-day <0..1>"), usage);
        assertFalse(ClientOptions.parse(new String[0]).noConfig());
        assertFalse(ClientOptions.parse(new String[0]).resizeTest());
        assertEquals("dark", ClientOptions.parse(new String[] {"--theme", "DARK"}).theme());
        for (String unsupported : new String[] {"default", "high_contrast", "contrast"}) {
            IllegalArgumentException failure = assertThrows(IllegalArgumentException.class,
                    () -> ClientOptions.parse(new String[] {"--theme", unsupported}), unsupported);
            assertTrue(failure.getMessage().contains("dark, light, high-contrast"), failure.getMessage());
        }
        assertEquals("en_us", ClientOptions.parse(new String[] {"--language", "en-GB"}).language());
        assertThrows(IllegalArgumentException.class,
                () -> ClientOptions.parse(new String[] {"--theme", "neon"}));
        IllegalArgumentException belowMin = assertThrows(IllegalArgumentException.class,
                () -> ClientOptions.parse(new String[] {"--ui-scale", "0.99"}));
        assertTrue(belowMin.getMessage().contains("1.0, 3.0"), belowMin.getMessage());
        assertThrows(IllegalArgumentException.class,
                () -> ClientOptions.parse(new String[] {"--ui-scale", "3.01"}));
        assertThrows(IllegalArgumentException.class,
                () -> ClientOptions.parse(new String[] {"--ui-scale", "0.1"}));
        assertThrows(IllegalArgumentException.class,
                () -> ClientOptions.parse(new String[] {"--ui-scale", "NaN"}));
        assertThrows(IllegalArgumentException.class,
                () -> ClientOptions.parse(new String[] {"--theme"}));
        assertThrows(IllegalArgumentException.class,
                () -> ClientOptions.parse(new String[] {"--language"}));
    }

    private void parsesBenchmarkAndWaterCaptureOptions() {
        ClientOptions benchmark = ClientOptions.parse(new String[] {"--benchmark"});
        assertTrue(benchmark.benchmark());
        assertTrue(!benchmark.vsync(), "benchmark mode disables vsync unless overridden");
        assertTrue(ClientOptions.parse(new String[] {"--benchmark", "--vsync"}).vsync());
        assertTrue(!ClientOptions.parse(new String[] {"--no-vsync"}).vsync());
        ClientOptions water = ClientOptions.parse(new String[] {
                "--underwater", "--water-view", "--benchmark"
        });
        assertTrue(water.underwater());
        assertTrue(water.waterView());
    }

    @Test
    void invalidArgumentsFailFast() {
        assertThrows(IllegalArgumentException.class, () -> ClientOptions.parse(new String[] {"--backend"}));
        assertThrows(IllegalArgumentException.class, () -> ClientOptions.parse(new String[] {"--width"}));
        assertThrows(IllegalArgumentException.class, () -> ClientOptions.parse(new String[] {"--width", "0"}));
        assertThrows(IllegalArgumentException.class, () -> ClientOptions.parse(new String[] {"--height", "-5"}));
        assertThrows(IllegalArgumentException.class, () -> ClientOptions.parse(new String[] {"--frames", "-1"}));
        assertThrows(IllegalArgumentException.class, () -> ClientOptions.parse(new String[] {"--frames", "abc"}));
        assertThrows(IllegalArgumentException.class, () -> ClientOptions.parse(new String[] {"--seed", "not-a-long"}));
        assertThrows(IllegalArgumentException.class, () -> ClientOptions.parse(new String[] {"--unknown"}));
        assertThrows(IllegalArgumentException.class, () -> ClientOptions.parse(new String[] {"--time-of-day"}));
        assertThrows(IllegalArgumentException.class, () -> ClientOptions.parse(new String[] {"--time-of-day", "abc"}));
        assertThrows(IllegalArgumentException.class, () -> ClientOptions.parse(new String[] {"--time-of-day", "-0.1"}));
        assertThrows(IllegalArgumentException.class, () -> ClientOptions.parse(new String[] {"--time-of-day", "1.1"}));
        assertThrows(IllegalArgumentException.class, () -> ClientOptions.parse(new String[] {"--time-of-day", "NaN"}));
        assertThrows(IllegalArgumentException.class, () -> ClientOptions.parse(new String[] {"--screen"}));
        assertThrows(IllegalArgumentException.class, () -> ClientOptions.parse(new String[] {"--screen", "hologram"}));
    }
}
