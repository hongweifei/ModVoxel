package dev.modvoxel.desktop.config;

import dev.modvoxel.client.ui.UiSettings;
import dev.modvoxel.client.ui.UiStrings;
import dev.modvoxel.client.ui.UiTheme;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;
import java.util.Properties;

/**
 * 确定性属性文件与 {@link UiSettings} 之间的持久化适配。
 *
 * <p>属性文件格式与现有 {@code ~/.modvoxel/client.properties} 保持一致；字段键名、缺失键与非法值的
 * 回退默认值全部来自 {@link ClientDefaults} 缓存的核心资源。未知属性键按属性文件语义忽略，
 * 已有用户配置文件每次加载仅读取一次。</p>
 */
public final class ClientSettingsStore {

    private static final String FILE_NAME = "client.properties";

    private final Path file;
    private final ClientDefaults defaults;

    public ClientSettingsStore(Path file) {
        this.file = Objects.requireNonNull(file, "file");
        this.defaults = ClientDefaults.get();
    }

    public static Path defaultPath() {
        String home = System.getProperty("user.home", ".");
        return Path.of(home, ".modvoxel", FILE_NAME);
    }

    public Path file() {
        return file;
    }

    /** 将资源中的设置默认值应用到目标对象（不读取用户配置文件）。 */
    public static void applyDefaults(UiSettings settings) {
        Objects.requireNonNull(settings, "settings");
        for (ClientDefaults.Spec spec : ClientDefaults.get().settingSpecs()) {
            applySetting(settings, spec, null);
        }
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
        for (ClientDefaults.Spec spec : defaults.settingSpecs()) {
            applySetting(settings, spec, properties.getProperty(spec.name()));
        }
        return true;
    }

    public boolean save(UiSettings settings) {
        Objects.requireNonNull(settings, "settings");
        Properties properties = new Properties();
        for (ClientDefaults.Spec spec : defaults.settingSpecs()) {
            properties.setProperty(spec.name(), settingValue(settings, spec));
        }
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

    private static void applySetting(UiSettings settings, ClientDefaults.Spec spec, String raw) {
        switch (spec.name()) {
            case "theme" -> settings.setThemeIdSilently(themeValue(spec, raw));
            case "language" -> settings.setLanguageCodeSilently(languageValue(spec, raw));
            case "uiScale" -> settings.setUiScaleSilently(floatValue(raw, spec));
            case "renderDistance" -> settings.setRenderDistanceSilently(intValue(raw, spec));
            case "fov" -> settings.setFovSilently(floatValue(raw, spec));
            case "vsync" -> settings.setVsyncSilently(boolValue(raw, spec));
            case "windowMode" -> settings.setWindowModeSilently(windowModeValue(spec, raw));
            case "resolutionWidth" -> settings.setResolutionSilently(
                    intValue(raw, spec), settings.resolutionHeight());
            case "resolutionHeight" -> settings.setResolutionSilently(
                    settings.resolutionWidth(), intValue(raw, spec));
            case "particleLevel" -> settings.setParticleLevelSilently(intValue(raw, spec));
            case "smoothLighting" -> settings.setSmoothLightingSilently(boolValue(raw, spec));
            case "reducedMotion" -> settings.setReducedMotionSilently(boolValue(raw, spec));
            case "subtitles" -> settings.setSubtitlesSilently(boolValue(raw, spec));
            case "mouseSensitivity" -> settings.setMouseSensitivitySilently(floatValue(raw, spec));
            case "invertY" -> settings.setInvertYSilently(boolValue(raw, spec));
            case "touchControls" -> settings.setTouchControlsSilently(boolValue(raw, spec));
            case "masterVolume" -> settings.setAudioVolumesSilently(
                    floatValue(raw, spec), settings.musicVolume(),
                    settings.effectsVolume(), settings.ambientVolume());
            case "musicVolume" -> settings.setAudioVolumesSilently(
                    settings.masterVolume(), floatValue(raw, spec),
                    settings.effectsVolume(), settings.ambientVolume());
            case "effectsVolume" -> settings.setAudioVolumesSilently(
                    settings.masterVolume(), settings.musicVolume(),
                    floatValue(raw, spec), settings.ambientVolume());
            case "ambientVolume" -> settings.setAudioVolumesSilently(
                    settings.masterVolume(), settings.musicVolume(),
                    settings.effectsVolume(), floatValue(raw, spec));
            case "audioMuted" -> settings.setAudioMutedSilently(boolValue(raw, spec));
            case "audioDevice" -> settings.setAudioDeviceIdSilently(stringValue(raw, spec));
            default -> throw new IllegalStateException("Unsupported client setting '" + spec.name() + "'");
        }
    }

    private static String settingValue(UiSettings settings, ClientDefaults.Spec spec) {
        return switch (spec.name()) {
            case "theme" -> settings.themeId();
            case "language" -> settings.languageCode();
            case "uiScale" -> Float.toString(settings.uiScale());
            case "renderDistance" -> Integer.toString(settings.renderDistance());
            case "fov" -> Float.toString(settings.fov());
            case "vsync" -> Boolean.toString(settings.vsync());
            case "windowMode" -> settings.windowMode().name();
            case "resolutionWidth" -> Integer.toString(settings.resolutionWidth());
            case "resolutionHeight" -> Integer.toString(settings.resolutionHeight());
            case "particleLevel" -> Integer.toString(settings.particleLevel());
            case "smoothLighting" -> Boolean.toString(settings.smoothLighting());
            case "reducedMotion" -> Boolean.toString(settings.reducedMotion());
            case "subtitles" -> Boolean.toString(settings.subtitles());
            case "mouseSensitivity" -> Float.toString(settings.mouseSensitivity());
            case "invertY" -> Boolean.toString(settings.invertY());
            case "touchControls" -> Boolean.toString(settings.touchControls());
            case "masterVolume" -> Float.toString(settings.masterVolume());
            case "musicVolume" -> Float.toString(settings.musicVolume());
            case "effectsVolume" -> Float.toString(settings.effectsVolume());
            case "ambientVolume" -> Float.toString(settings.ambientVolume());
            case "audioMuted" -> Boolean.toString(settings.audioMuted());
            case "audioDevice" -> settings.audioDeviceId();
            default -> throw new IllegalStateException("Unsupported client setting '" + spec.name() + "'");
        };
    }

    private static String themeValue(ClientDefaults.Spec spec, String raw) {
        if (raw == null) {
            return spec.defaultValue();
        }
        try {
            String id = UiTheme.byId(raw).id();
            return spec.allowed().contains(id) ? id : spec.defaultValue();
        } catch (IllegalArgumentException unknown) {
            return spec.defaultValue();
        }
    }

    private static String languageValue(ClientDefaults.Spec spec, String raw) {
        if (raw == null) {
            return spec.defaultValue();
        }
        String normalized = UiStrings.normalize(raw);
        return spec.allowed().contains(normalized) ? normalized : spec.defaultValue();
    }

    private static UiSettings.WindowMode windowModeValue(ClientDefaults.Spec spec, String raw) {
        UiSettings.WindowMode fallback = UiSettings.WindowMode.valueOf(spec.defaultValue());
        return UiSettings.WindowMode.parse(raw, fallback);
    }

    private static String stringValue(String raw, ClientDefaults.Spec spec) {
        return raw != null ? raw : spec.defaultValue();
    }

    private static int intValue(String raw, ClientDefaults.Spec spec) {
        if (raw == null) {
            return spec.intDefault();
        }
        try {
            return Integer.parseInt(raw.trim());
        } catch (NumberFormatException invalid) {
            return spec.intDefault();
        }
    }

    private static float floatValue(String raw, ClientDefaults.Spec spec) {
        if (raw == null) {
            return spec.floatDefault();
        }
        try {
            float value = Float.parseFloat(raw.trim());
            return Float.isFinite(value) ? value : spec.floatDefault();
        } catch (NumberFormatException invalid) {
            return spec.floatDefault();
        }
    }

    private static boolean boolValue(String raw, ClientDefaults.Spec spec) {
        if (raw == null) {
            return spec.boolDefault();
        }
        String trimmed = raw.trim();
        if (trimmed.equalsIgnoreCase("true")) {
            return true;
        }
        if (trimmed.equalsIgnoreCase("false")) {
            return false;
        }
        return spec.boolDefault();
    }
}
