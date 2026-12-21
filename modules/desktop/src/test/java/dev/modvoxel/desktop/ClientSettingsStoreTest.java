package dev.modvoxel.desktop;

import dev.modvoxel.client.ui.UiSettings;
import dev.modvoxel.client.ui.UiStrings;
import dev.modvoxel.client.ui.UiTheme;
import dev.modvoxel.desktop.config.ClientDefaults;
import dev.modvoxel.desktop.config.ClientSettingsStore;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ClientSettingsStoreTest {

    @Test
    void persistsEverySettingAndFallsBackForMissingOrCorruptFiles(@TempDir Path directory) throws IOException {
        Path file = directory.resolve("nested").resolve("client.properties");
        ClientSettingsStore store = new ClientSettingsStore(file);
        UiSettings original = new UiSettings();
        original.setThemeId(UiTheme.LIGHT.id());
        original.setLanguageCode(UiStrings.SIMPLIFIED_CHINESE);
        original.setUiScale(1.5f);
        original.setRenderDistance(10);
        original.setFov(95.0f);
        original.setVsync(false);
        original.setWindowMode(UiSettings.WindowMode.BORDERLESS);
        original.setResolution(1600, 900);
        original.setParticleLevel(1);
        original.setSmoothLighting(true);
        original.setReducedMotion(true);
        original.setSubtitles(true);
        original.setMouseSensitivity(1.75f);
        original.setInvertY(true);
        original.setTouchControls(true);
        original.setMasterVolume(0.4f);
        original.setMusicVolume(0.3f);
        original.setEffectsVolume(0.9f);

        assertTrue(store.save(original));
        UiSettings loaded = new UiSettings();
        assertTrue(store.load(loaded));
        assertEquals(UiTheme.LIGHT.id(), loaded.themeId());
        assertEquals(UiStrings.SIMPLIFIED_CHINESE, loaded.languageCode());
        assertEquals(1.5f, loaded.uiScale(), 1.0e-6f);
        assertEquals(1.5f, loaded.effectiveUiScale(), 1.0e-6f);
        assertEquals(10, loaded.renderDistance());
        assertEquals(95.0f, loaded.fov(), 1.0e-6f);
        assertFalse(loaded.vsync());
        assertEquals(UiSettings.WindowMode.BORDERLESS, loaded.windowMode());
        assertEquals(1600, loaded.resolutionWidth());
        assertEquals(900, loaded.resolutionHeight());
        assertEquals(1, loaded.particleLevel());
        assertTrue(loaded.smoothLighting());
        assertTrue(loaded.reducedMotion());
        assertTrue(loaded.subtitles());
        assertEquals(1.75f, loaded.mouseSensitivity(), 1.0e-6f);
        assertTrue(loaded.invertY());
        assertTrue(loaded.touchControls());
        assertEquals(0.4f, loaded.masterVolume(), 1.0e-6f);
        assertEquals(0.3f, loaded.musicVolume(), 1.0e-6f);
        assertEquals(0.9f, loaded.effectsVolume(), 1.0e-6f);

        Properties written = new Properties();
        try (InputStream input = Files.newInputStream(file)) {
            written.load(input);
        }
        assertEquals(ClientDefaults.get().settingSpecs().size(), written.size());
        for (ClientDefaults.Spec spec : ClientDefaults.get().settingSpecs()) {
            assertTrue(written.containsKey(spec.name()), "missing persisted key " + spec.name());
        }

        UiSettings partialTarget = new UiSettings();
        partialTarget.setThemeId(UiTheme.LIGHT.id());
        partialTarget.setRenderDistance(12);
        partialTarget.setFov(100.0f);
        ClientSettingsStore.applyDefaults(partialTarget);
        assertEquals(ClientDefaults.get().defaultTheme(), partialTarget.themeId());
        assertEquals(6, partialTarget.renderDistance());
        assertEquals(70.0f, partialTarget.fov(), 1.0e-6f);
        assertEquals(0.8f, partialTarget.masterVolume(), 1.0e-6f);

        Path partial = directory.resolve("partial.properties");
        Files.writeString(partial, "theme=light\nrenderDistance=9\n", StandardCharsets.UTF_8);
        UiSettings partialLoaded = new UiSettings();
        partialLoaded.setFov(100.0f);
        partialLoaded.setMasterVolume(0.1f);
        assertTrue(new ClientSettingsStore(partial).load(partialLoaded));
        assertEquals(UiTheme.LIGHT.id(), partialLoaded.themeId());
        assertEquals(9, partialLoaded.renderDistance());
        assertEquals(70.0f, partialLoaded.fov(), 1.0e-6f);
        assertEquals(0.8f, partialLoaded.masterVolume(), 1.0e-6f);
        assertEquals(1280, partialLoaded.resolutionWidth());
        assertEquals(UiSettings.WindowMode.WINDOWED, partialLoaded.windowMode());

        ClientSettingsStore missing = new ClientSettingsStore(directory.resolve("missing.properties"));
        UiSettings defaults = new UiSettings();
        assertFalse(missing.load(defaults));
        assertEquals(UiTheme.DARK.id(), defaults.themeId());

        Path corrupt = directory.resolve("corrupt.properties");
        Files.writeString(corrupt, "theme=neon\nuiScale=not-a-number\nresolutionWidth=999999\n"
                + "windowMode=sideways\nvsync=maybe\nrenderDistance=abc\n"
                + "masterVolume=abc\nfov=200\nmouseSensitivity=NaN\n", StandardCharsets.UTF_8);
        ClientSettingsStore corruptStore = new ClientSettingsStore(corrupt);
        UiSettings settings = new UiSettings();
        assertTrue(corruptStore.load(settings));
        assertEquals(UiTheme.DARK.id(), settings.themeId());
        assertEquals(0.0f, settings.uiScale(), 1.0e-6f);
        assertEquals(UiSettings.MAX_RESOLUTION, settings.resolutionWidth());
        assertEquals(UiSettings.WindowMode.WINDOWED, settings.windowMode());
        assertTrue(settings.vsync());
        assertEquals(6, settings.renderDistance());
        assertEquals(0.8f, settings.masterVolume(), 1.0e-6f);
        assertEquals(110.0f, settings.fov(), 1.0e-6f);
        assertEquals(1.0f, settings.mouseSensitivity(), 1.0e-6f);
        assertEquals("", settings.audioDeviceId());
    }
}
