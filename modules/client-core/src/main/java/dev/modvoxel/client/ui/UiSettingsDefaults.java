package dev.modvoxel.client.ui;

import dev.modvoxel.api.resource.ResourceManager;
import dev.modvoxel.client.resource.ClientResources;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * {@code modvoxel:ui/defaults.json} 的严格解析结果：用户设置默认值与数值边界。
 *
 * <p>资源缺失、UTF-8 损坏、未知字段、缺失字段或越界值均在类初始化阶段快速失败。默认值与边界
 * 均来自资源，代码只保留夹取、吸附与平台视口推导算法。</p>
 */
final class UiSettingsDefaults {

    static final String RESOURCE = "modvoxel:ui/defaults.json";

    record Bounds(
            int renderDistanceMin,
            int renderDistanceMax,
            float fovMin,
            float fovMax,
            float uiScaleMin,
            float uiScaleMax,
            List<Float> uiScalePresets,
            int maxResolution,
            int particleMin,
            int particleMax,
            float mouseSensitivityMin,
            float mouseSensitivityMax,
            float mouseSensitivityStep,
            float volumeMin,
            float volumeMax,
            float uiScaleStep) {

        Bounds {
            uiScalePresets = List.copyOf(Objects.requireNonNull(uiScalePresets, "uiScalePresets"));
            if (renderDistanceMin < 0 || renderDistanceMin >= renderDistanceMax) {
                throw new IllegalArgumentException("Invalid render distance bounds");
            }
            if (!Float.isFinite(fovMin) || !Float.isFinite(fovMax) || fovMin <= 0.0f || fovMin >= fovMax) {
                throw new IllegalArgumentException("Invalid FOV bounds");
            }
            if (!Float.isFinite(uiScaleMin) || !Float.isFinite(uiScaleMax)
                    || uiScaleMin <= 0.0f || uiScaleMin >= uiScaleMax) {
                throw new IllegalArgumentException("Invalid UI scale bounds");
            }
            if (uiScalePresets.isEmpty()) {
                throw new IllegalArgumentException("UI scale presets must not be empty");
            }
            for (float preset : uiScalePresets) {
                if (!Float.isFinite(preset) || preset < 0.0f
                        || preset > 0.0f && (preset < uiScaleMin || preset > uiScaleMax)) {
                    throw new IllegalArgumentException("Invalid UI scale preset: " + preset);
                }
            }
            if (maxResolution < 1) {
                throw new IllegalArgumentException("maxResolution must be positive");
            }
            if (particleMin < 0 || particleMin >= particleMax) {
                throw new IllegalArgumentException("Invalid particle bounds");
            }
            if (!Float.isFinite(mouseSensitivityMin) || !Float.isFinite(mouseSensitivityMax)
                    || mouseSensitivityMin <= 0.0f || mouseSensitivityMin >= mouseSensitivityMax
                    || !Float.isFinite(mouseSensitivityStep) || mouseSensitivityStep <= 0.0f) {
                throw new IllegalArgumentException("Invalid mouse sensitivity bounds");
            }
            if (!Float.isFinite(volumeMin) || !Float.isFinite(volumeMax)
                    || volumeMin < 0.0f || volumeMin >= volumeMax) {
                throw new IllegalArgumentException("Invalid volume bounds");
            }
            if (!Float.isFinite(uiScaleStep) || uiScaleStep <= 0.0f) {
                throw new IllegalArgumentException("uiScaleStep must be finite and positive");
            }
        }
    }

    record Defaults(
            int renderDistance,
            float fov,
            boolean vsync,
            String windowMode,
            int resolutionWidth,
            int resolutionHeight,
            int particleLevel,
            boolean smoothLighting,
            String themeId,
            String language,
            float uiScale,
            boolean reducedMotion,
            boolean subtitles,
            float mouseSensitivity,
            boolean invertY,
            boolean touchControls,
            float masterVolume,
            float musicVolume,
            float effectsVolume,
            float ambientVolume,
            boolean audioMuted,
            String audioDeviceId,
            String backendName) {

        Defaults {
            Objects.requireNonNull(windowMode, "windowMode");
            if (!windowMode.equals("WINDOWED") && !windowMode.equals("BORDERLESS")
                    && !windowMode.equals("FULLSCREEN")) {
                throw new IllegalArgumentException("Unknown default windowMode: " + windowMode);
            }
            if (themeId == null || themeId.isBlank()) {
                throw new IllegalArgumentException("Default themeId must not be blank");
            }
            if (language == null || language.isBlank()) {
                throw new IllegalArgumentException("Default language must not be blank");
            }
            audioDeviceId = audioDeviceId == null ? "" : audioDeviceId;
            backendName = backendName == null ? "" : backendName;
        }
    }

    record Data(Defaults defaults, Bounds bounds) {
        Data {
            Objects.requireNonNull(defaults, "defaults");
            Objects.requireNonNull(bounds, "bounds");
            validate(defaults, bounds);
        }

        private static void validate(Defaults defaults, Bounds bounds) {
            if (defaults.renderDistance() < bounds.renderDistanceMin()
                    || defaults.renderDistance() > bounds.renderDistanceMax()) {
                throw new IllegalArgumentException("Default renderDistance is outside bounds");
            }
            if (!Float.isFinite(defaults.fov()) || defaults.fov() < bounds.fovMin()
                    || defaults.fov() > bounds.fovMax()) {
                throw new IllegalArgumentException("Default fov is outside bounds");
            }
            if (defaults.particleLevel() < bounds.particleMin()
                    || defaults.particleLevel() > bounds.particleMax()) {
                throw new IllegalArgumentException("Default particleLevel is outside bounds");
            }
            if (defaults.resolutionWidth() < 1 || defaults.resolutionWidth() > bounds.maxResolution()
                    || defaults.resolutionHeight() < 1 || defaults.resolutionHeight() > bounds.maxResolution()) {
                throw new IllegalArgumentException("Default resolution is outside bounds");
            }
            if (!Float.isFinite(defaults.uiScale()) || defaults.uiScale() < 0.0f
                    || defaults.uiScale() > 0.0f && (defaults.uiScale() < bounds.uiScaleMin()
                    || defaults.uiScale() > bounds.uiScaleMax())) {
                throw new IllegalArgumentException("Default uiScale is outside bounds");
            }
            if (!Float.isFinite(defaults.mouseSensitivity())
                    || defaults.mouseSensitivity() < bounds.mouseSensitivityMin()
                    || defaults.mouseSensitivity() > bounds.mouseSensitivityMax()) {
                throw new IllegalArgumentException("Default mouseSensitivity is outside bounds");
            }
            for (float volume : new float[] {defaults.masterVolume(), defaults.musicVolume(),
                    defaults.effectsVolume(), defaults.ambientVolume()}) {
                if (!Float.isFinite(volume) || volume < bounds.volumeMin() || volume > bounds.volumeMax()) {
                    throw new IllegalArgumentException("Default audio volume is outside bounds");
                }
            }
        }
    }

    private static final String[] ROOT_KEYS = {"defaults", "bounds"};
    private static final String[] DEFAULT_KEYS = {
            "renderDistance", "fov", "vsync", "windowMode", "resolutionWidth", "resolutionHeight",
            "particleLevel", "smoothLighting", "themeId", "language", "uiScale", "reducedMotion",
            "subtitles", "mouseSensitivity", "invertY", "touchControls", "masterVolume", "musicVolume",
            "effectsVolume", "ambientVolume", "audioMuted", "audioDeviceId", "backendName"
    };
    private static final String[] BOUND_KEYS = {
            "renderDistanceMin", "renderDistanceMax", "fovMin", "fovMax", "uiScaleMin", "uiScaleMax",
            "uiScalePresets", "maxResolution", "particleMin", "particleMax", "mouseSensitivityMin",
            "mouseSensitivityMax", "mouseSensitivityStep", "volumeMin", "volumeMax", "uiScaleStep"
    };

    private static final Data CORE = load(ClientResources.manager());

    private UiSettingsDefaults() {
    }

    static Data data() {
        return CORE;
    }

    static Data load(ResourceManager resources) {
        Objects.requireNonNull(resources, "resources");
        return parse(resources.readUtf8(RESOURCE));
    }

    static Data parse(String text) {
        return parseInternal(RESOURCE, text);
    }

    static Data parseInternal(String resourceId, String text) {
        try {
            Map<String, Object> root = UiJson.object(resourceId, UiJson.parse(resourceId, text), "$");
            UiJson.validateKeys(resourceId, root, "", ROOT_KEYS);
            Map<String, Object> defaults = UiJson.objectWithKnownKeys(
                    resourceId, root, "defaults", "defaults", DEFAULT_KEYS);
            Map<String, Object> bounds = UiJson.objectWithKnownKeys(
                    resourceId, root, "bounds", "bounds", BOUND_KEYS);
            Defaults parsedDefaults = validated("defaults", () -> new Defaults(
                requiredInt(defaults, "renderDistance", "defaults"),
                requiredFloat(defaults, "fov", "defaults"),
                requiredBool(defaults, "vsync", "defaults"),
                requiredString(defaults, "windowMode", "defaults"),
                requiredInt(defaults, "resolutionWidth", "defaults"),
                requiredInt(defaults, "resolutionHeight", "defaults"),
                requiredInt(defaults, "particleLevel", "defaults"),
                requiredBool(defaults, "smoothLighting", "defaults"),
                requiredString(defaults, "themeId", "defaults"),
                requiredString(defaults, "language", "defaults"),
                requiredFloat(defaults, "uiScale", "defaults"),
                requiredBool(defaults, "reducedMotion", "defaults"),
                requiredBool(defaults, "subtitles", "defaults"),
                requiredFloat(defaults, "mouseSensitivity", "defaults"),
                requiredBool(defaults, "invertY", "defaults"),
                requiredBool(defaults, "touchControls", "defaults"),
                requiredFloat(defaults, "masterVolume", "defaults"),
                requiredFloat(defaults, "musicVolume", "defaults"),
                requiredFloat(defaults, "effectsVolume", "defaults"),
                requiredFloat(defaults, "ambientVolume", "defaults"),
                requiredBool(defaults, "audioMuted", "defaults"),
                    requiredString(defaults, "audioDeviceId", "defaults"),
                    requiredString(defaults, "backendName", "defaults")));
            List<Float> presets = requiredFloatList(bounds, "uiScalePresets", "bounds");
            Bounds parsedBounds = validated("bounds", () -> new Bounds(
                requiredInt(bounds, "renderDistanceMin", "bounds"),
                requiredInt(bounds, "renderDistanceMax", "bounds"),
                requiredFloat(bounds, "fovMin", "bounds"),
                requiredFloat(bounds, "fovMax", "bounds"),
                requiredFloat(bounds, "uiScaleMin", "bounds"),
                requiredFloat(bounds, "uiScaleMax", "bounds"),
                presets,
                requiredInt(bounds, "maxResolution", "bounds"),
                requiredInt(bounds, "particleMin", "bounds"),
                requiredInt(bounds, "particleMax", "bounds"),
                requiredFloat(bounds, "mouseSensitivityMin", "bounds"),
                requiredFloat(bounds, "mouseSensitivityMax", "bounds"),
                requiredFloat(bounds, "mouseSensitivityStep", "bounds"),
                    requiredFloat(bounds, "volumeMin", "bounds"),
                    requiredFloat(bounds, "volumeMax", "bounds"),
                    requiredFloat(bounds, "uiScaleStep", "bounds")));
            return validated("$", () -> new Data(parsedDefaults, parsedBounds));
        } catch (IllegalArgumentException failure) {
            throw withResource(resourceId, failure);
        }
    }

    private static <T> T validated(String section, java.util.function.Supplier<T> supplier) {
        try {
            return supplier.get();
        } catch (IllegalArgumentException invalid) {
            throw new IllegalArgumentException(section + ": " + invalid.getMessage(), invalid);
        }
    }

    private static IllegalArgumentException withResource(String resourceId, IllegalArgumentException failure) {
        String message = failure.getMessage();
        if (message != null && message.startsWith(resourceId + ": ")) {
            return failure;
        }
        return new IllegalArgumentException(resourceId + ": " + (message == null ? "Invalid defaults" : message),
                failure);
    }

    private static Object required(Map<String, Object> values, String key, String section) {
        if (!values.containsKey(key) || values.get(key) == null) {
            throw new IllegalArgumentException("Missing required defaults token " + section + "." + key);
        }
        return values.get(key);
    }

    private static String requiredString(Map<String, Object> values, String key, String section) {
        Object raw = required(values, key, section);
        if (!(raw instanceof String text)) {
            throw new IllegalArgumentException(section + "." + key + " must be a string");
        }
        return text;
    }

    private static boolean requiredBool(Map<String, Object> values, String key, String section) {
        Object raw = required(values, key, section);
        if (!(raw instanceof Boolean flag)) {
            throw new IllegalArgumentException(section + "." + key + " must be a boolean");
        }
        return flag;
    }

    private static int requiredInt(Map<String, Object> values, String key, String section) {
        Object raw = required(values, key, section);
        if (!(raw instanceof Number number)) {
            throw new IllegalArgumentException(section + "." + key + " must be an integer");
        }
        double value = number.doubleValue();
        if (!Double.isFinite(value) || value != Math.rint(value)
                || value < Integer.MIN_VALUE || value > Integer.MAX_VALUE) {
            throw new IllegalArgumentException(section + "." + key + " must be an integer");
        }
        return (int) value;
    }

    private static float requiredFloat(Map<String, Object> values, String key, String section) {
        Object raw = required(values, key, section);
        if (!(raw instanceof Number number)) {
            throw new IllegalArgumentException(section + "." + key + " must be a number");
        }
        float value = number.floatValue();
        if (!Float.isFinite(value)) {
            throw new IllegalArgumentException(section + "." + key + " must be finite");
        }
        return value;
    }

    private static List<Float> requiredFloatList(Map<String, Object> values, String key, String section) {
        Object raw = required(values, key, section);
        if (!(raw instanceof List<?> list)) {
            throw new IllegalArgumentException(section + "." + key + " must be an array");
        }
        List<Float> result = new ArrayList<>(list.size());
        for (Object element : list) {
            if (!(element instanceof Number number)) {
                throw new IllegalArgumentException(section + "." + key + " must contain numbers");
            }
            float value = number.floatValue();
            if (!Float.isFinite(value)) {
                throw new IllegalArgumentException(section + "." + key + " must contain finite numbers");
            }
            result.add(value);
        }
        return List.copyOf(result);
    }
}
