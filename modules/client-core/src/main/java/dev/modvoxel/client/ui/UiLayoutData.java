package dev.modvoxel.client.ui;

import dev.modvoxel.api.resource.ResourceManager;
import dev.modvoxel.client.resource.ClientResources;

import java.util.Map;
import java.util.Objects;

/**
 * {@code modvoxel:ui/layout.json} 的严格解析结果：视口断点、自动缩放目标与设置面板尺寸。
 *
 * <p>资源缺失、未知字段、缺失字段或非法数值均在初始化阶段快速失败；布局算法本身仍保留在
 * {@link UiViewport} 与设置界面代码中。</p>
 */
public final class UiLayoutData {

    public static final String RESOURCE = "modvoxel:ui/layout.json";

    public record Viewport(
            float minVirtualWidth,
            float minVirtualHeight,
            float compactMaxWidth,
            float regularMaxWidth,
            float maxScale,
            float targetVirtualWidth,
            float targetVirtualHeight) {

        public Viewport {
            for (float value : new float[] {minVirtualWidth, minVirtualHeight, compactMaxWidth,
                    regularMaxWidth, maxScale, targetVirtualWidth, targetVirtualHeight}) {
                if (!Float.isFinite(value) || value <= 0.0f) {
                    throw new IllegalArgumentException("Viewport layout tokens must be finite and positive");
                }
            }
            if (compactMaxWidth <= minVirtualWidth || regularMaxWidth <= compactMaxWidth) {
                throw new IllegalArgumentException("Viewport breakpoints must increase from compact to regular");
            }
            if (targetVirtualWidth < minVirtualWidth || targetVirtualHeight < minVirtualHeight) {
                throw new IllegalArgumentException("Viewport target canvas must not be smaller than minimum canvas");
            }
        }
    }

    public record Settings(
            float panelMaxWidth,
            float panelMaxHeight,
            float panelMinHeight,
            float controlWidth,
            float searchMaxWidth,
            float searchMinWidth,
            float searchWidthFraction) {

        public Settings {
            for (float value : new float[] {panelMaxWidth, panelMaxHeight, panelMinHeight,
                    controlWidth, searchMaxWidth, searchMinWidth, searchWidthFraction}) {
                if (!Float.isFinite(value) || value <= 0.0f) {
                    throw new IllegalArgumentException("Settings layout tokens must be finite and positive");
                }
            }
            if (panelMinHeight > panelMaxHeight) {
                throw new IllegalArgumentException("Settings panel minimum height exceeds maximum height");
            }
            if (searchMinWidth > searchMaxWidth) {
                throw new IllegalArgumentException("Settings search minimum width exceeds maximum width");
            }
            if (searchWidthFraction > 1.0f) {
                throw new IllegalArgumentException("Settings search width fraction must be at most 1");
            }
        }
    }

    private static final String[] ROOT_KEYS = {"viewport", "settings"};
    private static final String[] VIEWPORT_KEYS = {
            "minVirtualWidth", "minVirtualHeight", "compactMaxWidth", "regularMaxWidth", "maxScale",
            "targetVirtualWidth", "targetVirtualHeight"
    };
    private static final String[] SETTINGS_KEYS = {
            "panelMaxWidth", "panelMaxHeight", "panelMinHeight", "controlWidth", "searchMaxWidth",
            "searchMinWidth", "searchWidthFraction"
    };

    private static final UiLayoutData CORE = load(ClientResources.manager());

    private final Viewport viewport;
    private final Settings settings;

    private UiLayoutData(Viewport viewport, Settings settings) {
        this.viewport = Objects.requireNonNull(viewport, "viewport");
        this.settings = Objects.requireNonNull(settings, "settings");
    }

    public Viewport viewport() {
        return viewport;
    }

    public Settings settings() {
        return settings;
    }

    public static UiLayoutData data() {
        return CORE;
    }

    public static UiLayoutData load(ResourceManager resources) {
        Objects.requireNonNull(resources, "resources");
        return parse(resources.readUtf8(RESOURCE));
    }

    public static UiLayoutData parse(String text) {
        return parseInternal(RESOURCE, text);
    }

    static UiLayoutData parseInternal(String resourceId, String text) {
        try {
            Map<String, Object> root = UiJson.object(resourceId, UiJson.parse(resourceId, text), "$");
            UiJson.validateKeys(resourceId, root, "", ROOT_KEYS);
            Map<String, Object> viewport = UiJson.objectWithKnownKeys(
                    resourceId, root, "viewport", "viewport", VIEWPORT_KEYS);
            Map<String, Object> settings = UiJson.objectWithKnownKeys(
                    resourceId, root, "settings", "settings", SETTINGS_KEYS);
            Viewport parsedViewport = validated("viewport", () -> new Viewport(
                    requiredFloat(viewport, "minVirtualWidth", "viewport"),
                    requiredFloat(viewport, "minVirtualHeight", "viewport"),
                    requiredFloat(viewport, "compactMaxWidth", "viewport"),
                    requiredFloat(viewport, "regularMaxWidth", "viewport"),
                    requiredFloat(viewport, "maxScale", "viewport"),
                    requiredFloat(viewport, "targetVirtualWidth", "viewport"),
                    requiredFloat(viewport, "targetVirtualHeight", "viewport")));
            Settings parsedSettings = validated("settings", () -> new Settings(
                    requiredFloat(settings, "panelMaxWidth", "settings"),
                    requiredFloat(settings, "panelMaxHeight", "settings"),
                    requiredFloat(settings, "panelMinHeight", "settings"),
                    requiredFloat(settings, "controlWidth", "settings"),
                    requiredFloat(settings, "searchMaxWidth", "settings"),
                    requiredFloat(settings, "searchMinWidth", "settings"),
                    requiredFloat(settings, "searchWidthFraction", "settings")));
            return new UiLayoutData(parsedViewport, parsedSettings);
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
        return new IllegalArgumentException(resourceId + ": " + (message == null ? "Invalid layout" : message),
                failure);
    }

    private static float requiredFloat(Map<String, Object> values, String key, String section) {
        if (!values.containsKey(key) || values.get(key) == null) {
            throw new IllegalArgumentException("Missing required layout token " + section + "." + key);
        }
        Object raw = values.get(key);
        if (!(raw instanceof Number number)) {
            throw new IllegalArgumentException(section + "." + key + " must be a number");
        }
        float value = number.floatValue();
        if (!Float.isFinite(value)) {
            throw new IllegalArgumentException(section + "." + key + " must be finite");
        }
        return value;
    }
}
