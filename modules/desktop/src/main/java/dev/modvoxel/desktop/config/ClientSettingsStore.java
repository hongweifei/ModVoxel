package dev.modvoxel.desktop.config;

import dev.modvoxel.client.ui.UiSettings;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;
import java.util.Properties;

/**
 * 确定性属性 - {@link UiSettings} 的文件持久性。未知或格式错误的值将被忽略，因此部分编辑或损坏的文件永远不会阻止启动。
 */
public final class ClientSettingsStore {

    private static final String FILE_NAME = "client.properties";

    private final Path file;

    public ClientSettingsStore(Path file) {
        this.file = Objects.requireNonNull(file, "file");
    }

    public static Path defaultPath() {
        String home = System.getProperty("user.home", ".");
        return Path.of(home, ".modvoxel", FILE_NAME);
    }

    public Path file() {
        return file;
    }

    public boolean load(UiSettings settings) {
        Objects.requireNonNull(settings, "settings");
        if (!Files.isRegularFile(file)) {
            return false;
        }
        Properties properties = new Properties();
        try (InputStream input = Files.newInputStream(file)) {
            properties.load(input);
        } catch (IOException | IllegalArgumentException failure) {
            return false;
        }
        String theme = properties.getProperty("theme");
        if (theme != null) {
            settings.setThemeIdSilently(theme);
        }
        String language = properties.getProperty("language");
        if (language != null) {
            settings.setLanguageCodeSilently(language);
        }
        settings.setUiScaleSilently(floatValue(properties, "uiScale", settings.uiScale()));
        settings.setRenderDistanceSilently(intValue(properties, "renderDistance", settings.renderDistance()));
        settings.setFovSilently(floatValue(properties, "fov", settings.fov()));
        settings.setVsyncSilently(boolValue(properties, "vsync", settings.vsync()));
        settings.setWindowModeSilently(UiSettings.WindowMode.parse(
                properties.getProperty("windowMode"), settings.windowMode()));
        settings.setResolutionSilently(
                intValue(properties, "resolutionWidth", settings.resolutionWidth()),
                intValue(properties, "resolutionHeight", settings.resolutionHeight()));
        settings.setParticleLevelSilently(intValue(properties, "particleLevel", settings.particleLevel()));
        settings.setSmoothLightingSilently(boolValue(properties, "smoothLighting", settings.smoothLighting()));
        settings.setReducedMotionSilently(boolValue(properties, "reducedMotion", settings.reducedMotion()));
        settings.setSubtitlesSilently(boolValue(properties, "subtitles", settings.subtitles()));
        settings.setMouseSensitivitySilently(floatValue(properties, "mouseSensitivity", settings.mouseSensitivity()));
        settings.setInvertYSilently(boolValue(properties, "invertY", settings.invertY()));
        settings.setTouchControlsSilently(boolValue(properties, "touchControls", settings.touchControls()));
        settings.setAudioVolumesSilently(
                floatValue(properties, "masterVolume", settings.masterVolume()),
                floatValue(properties, "musicVolume", settings.musicVolume()),
                floatValue(properties, "effectsVolume", settings.effectsVolume()),
                floatValue(properties, "ambientVolume", settings.ambientVolume()));
        settings.setAudioMutedSilently(boolValue(properties, "audioMuted", settings.audioMuted()));
        settings.setAudioDeviceIdSilently(properties.getProperty("audioDevice", settings.audioDeviceId()));
        return true;
    }

    public boolean save(UiSettings settings) {
        Objects.requireNonNull(settings, "settings");
        Properties properties = new Properties();
        properties.setProperty("theme", settings.themeId());
        properties.setProperty("language", settings.languageCode());
        properties.setProperty("uiScale", Float.toString(settings.uiScale()));
        properties.setProperty("renderDistance", Integer.toString(settings.renderDistance()));
        properties.setProperty("fov", Float.toString(settings.fov()));
        properties.setProperty("vsync", Boolean.toString(settings.vsync()));
        properties.setProperty("windowMode", settings.windowMode().name());
        properties.setProperty("resolutionWidth", Integer.toString(settings.resolutionWidth()));
        properties.setProperty("resolutionHeight", Integer.toString(settings.resolutionHeight()));
        properties.setProperty("particleLevel", Integer.toString(settings.particleLevel()));
        properties.setProperty("smoothLighting", Boolean.toString(settings.smoothLighting()));
        properties.setProperty("reducedMotion", Boolean.toString(settings.reducedMotion()));
        properties.setProperty("subtitles", Boolean.toString(settings.subtitles()));
        properties.setProperty("mouseSensitivity", Float.toString(settings.mouseSensitivity()));
        properties.setProperty("invertY", Boolean.toString(settings.invertY()));
        properties.setProperty("touchControls", Boolean.toString(settings.touchControls()));
        properties.setProperty("masterVolume", Float.toString(settings.masterVolume()));
        properties.setProperty("musicVolume", Float.toString(settings.musicVolume()));
        properties.setProperty("effectsVolume", Float.toString(settings.effectsVolume()));
        properties.setProperty("ambientVolume", Float.toString(settings.ambientVolume()));
        properties.setProperty("audioMuted", Boolean.toString(settings.audioMuted()));
        properties.setProperty("audioDevice", settings.audioDeviceId());
        try {
            Path parent = file.toAbsolutePath().getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            try (OutputStream output = Files.newOutputStream(file)) {
                properties.store(output, "ModVoxel client settings");
            }
            return true;
        } catch (IOException failure) {
            return false;
        }
    }

    private static int intValue(Properties properties, String key, int fallback) {
        String raw = properties.getProperty(key);
        if (raw == null) {
            return fallback;
        }
        try {
            return Integer.parseInt(raw.trim());
        } catch (NumberFormatException invalid) {
            return fallback;
        }
    }

    private static float floatValue(Properties properties, String key, float fallback) {
        String raw = properties.getProperty(key);
        if (raw == null) {
            return fallback;
        }
        try {
            float value = Float.parseFloat(raw.trim());
            return Float.isFinite(value) ? value : fallback;
        } catch (NumberFormatException invalid) {
            return fallback;
        }
    }

    private static boolean boolValue(Properties properties, String key, boolean fallback) {
        String raw = properties.getProperty(key);
        if (raw == null) {
            return fallback;
        }
        String trimmed = raw.trim();
        if (trimmed.equalsIgnoreCase("true")) {
            return true;
        }
        if (trimmed.equalsIgnoreCase("false")) {
            return false;
        }
        return fallback;
    }
}
