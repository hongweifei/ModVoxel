package dev.modvoxel.client.ui;

import dev.modvoxel.api.resource.ResourceManager;
import dev.modvoxel.client.resource.ClientResources;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Stream;

/**
 * 从数据驱动 JSON 加载并深度合并 ModVoxelUI 主题。
 *
 * <p>内置主题 {@link UiTheme#DARK}、{@link UiTheme#LIGHT} 和 {@link UiTheme#HIGH_CONTRAST}
 * 分别来自 {@code modvoxel:ui/themes/dark.json}、{@code light.json} 与
 * {@code high-contrast.json}，在类初始化时严格解析并缓存为不可变对象。完整主题必须提供全部
 * 字段；自定义主题通过 {@code extends} 指定基础主题后可以只覆盖需要修改的字段。所有层级均拒绝
 * 未知字段、重复键、缺失字段与非法值。</p>
 *
 * <p>颜色接受 {@code "#RRGGBB"}、{@code "0xRRGGBB"} 或 24 位整数。
 * {@link #loadDirectory(Path, UiRegistry)} 按文件名确定性加载并注册主题，重复调用实现热重载。</p>
 */
public final class UiThemeLoader {

    private static final String[] ROOT_KEYS = {
            "id", "extends", "dark", "highContrast", "palette", "typography", "spacing", "radii",
            "borders", "elevation", "motion", "controls"
    };
    private static final String[] PALETTE_KEYS = {
            "surface", "surfaceRaised", "surfaceSunken", "surfaceOverlay", "border", "borderStrong",
            "text", "textMuted", "textInverse", "accent", "accentHover", "accentPressed", "accentText",
            "success", "warning", "danger", "focus", "scrim", "shadow", "selection", "hover", "pressed",
            "disabledSurface", "disabledText", "tooltipSurface", "inputSurface"
    };
    private static final String[] TYPOGRAPHY_KEYS = {
            "displayPx", "titlePx", "headingPx", "bodyPx", "labelPx", "captionPx", "boldHeadings",
            "lineGap"
    };
    private static final String[] SPACING_KEYS = {"xs", "sm", "md", "lg", "xl", "xxl"};
    private static final String[] RADII_KEYS = {"sm", "md", "lg", "pill"};
    private static final String[] BORDER_KEYS = {"hairline", "regular", "strong"};
    private static final String[] ELEVATION_KEYS = {"shadowOffset", "shadowAlpha", "scrimAlpha", "shadowLayers"};
    private static final String[] MOTION_KEYS = {
            "fastMs", "normalMs", "slowMs", "toastMs", "tooltipDelayMs", "easing"
    };
    private static final String[] CONTROLS_KEYS = {
            "buttonHeight", "fieldHeight", "rowHeight", "scrollbarWidth", "focusRingWidth",
            "minTouchTarget", "iconSize"
    };

    private UiThemeLoader() {
    }

    /** 从核心类路径资源加载一个完整内置主题。 */
    public static UiTheme loadBuiltIn(String resourceId) {
        return loadBuiltIn(ClientResources.manager(), resourceId);
    }

    /** 从指定资源管理器加载一个完整内置主题；缺失或畸形资源快速失败。 */
    public static UiTheme loadBuiltIn(ResourceManager resources, String resourceId) {
        Objects.requireNonNull(resources, "resources");
        Objects.requireNonNull(resourceId, "resourceId");
        String json = resources.readUtf8(resourceId);
        return parseInternal(resourceId, json, name -> {
            throw new IllegalArgumentException(
                    "root.extends: Built-in UI theme cannot extend another theme: " + name);
        });
    }

    /** 解析扩展内置或注册表中已有主题的 JSON。 */
    public static UiTheme parse(String json, UiRegistry registry) {
        Objects.requireNonNull(registry, "registry");
        return parseInternal("<inline-ui-theme>", json, name -> registry.theme(name).orElseThrow(
                () -> new IllegalArgumentException("root.extends: Unknown base UI theme: " + name)));
    }

    /** 解析 JSON 主题，{@code extends} 通过 {@code resolver} 解析。 */
    public static UiTheme parse(String json, Function<String, UiTheme> resolver) {
        return parseInternal("<inline-ui-theme>", json, resolver);
    }

    private static UiTheme parseInternal(String resourceId, String json, Function<String, UiTheme> resolver) {
        Objects.requireNonNull(resourceId, "resourceId");
        Objects.requireNonNull(json, "json");
        Objects.requireNonNull(resolver, "resolver");
        try {
            Map<String, Object> root = UiJson.object(resourceId, UiJson.parse(resourceId, json), "$");
            UiJson.validateKeys(resourceId, root, "", ROOT_KEYS);
            String id = requiredString(root, "id");
            if (id.isBlank()) {
                throw new IllegalArgumentException("root.id must be a non-blank string");
            }
            String extendsId = optionalString(root, "extends");
            UiTheme base = null;
            if (extendsId != null) {
                if (extendsId.isBlank()) {
                    throw new IllegalArgumentException("root.extends must be a non-blank theme id");
                }
                base = resolver.apply(extendsId);
                if (base == null) {
                    throw new IllegalArgumentException("root.extends: Unknown base UI theme: " + extendsId);
                }
            }
            boolean dark = base != null
                    ? bool(root, "dark", base.dark(), "root") : requiredBool(root, "dark", "root");
            boolean highContrast = base != null
                    ? bool(root, "highContrast", base.highContrast(), "root")
                    : requiredBool(root, "highContrast", "root");
            UiTheme finalBase = base;
            UiTheme.Palette palette = validated(resourceId, "palette", () -> finalBase != null
                    ? mergePalette(finalBase.palette(),
                    optionalSection(resourceId, root, "palette", PALETTE_KEYS))
                    : readPalette(requiredSection(resourceId, root, "palette", PALETTE_KEYS)));
            UiTheme.Typography typography = validated(resourceId, "typography", () -> finalBase != null
                    ? mergeTypography(finalBase.typography(),
                    optionalSection(resourceId, root, "typography", TYPOGRAPHY_KEYS))
                    : readTypography(requiredSection(resourceId, root, "typography", TYPOGRAPHY_KEYS)));
            UiTheme.Spacing spacing = validated(resourceId, "spacing", () -> finalBase != null
                    ? mergeSpacing(finalBase.spacing(),
                    optionalSection(resourceId, root, "spacing", SPACING_KEYS))
                    : readSpacing(requiredSection(resourceId, root, "spacing", SPACING_KEYS)));
            UiTheme.Radii radii = validated(resourceId, "radii", () -> finalBase != null
                    ? mergeRadii(finalBase.radii(),
                    optionalSection(resourceId, root, "radii", RADII_KEYS))
                    : readRadii(requiredSection(resourceId, root, "radii", RADII_KEYS)));
            UiTheme.Borders borders = validated(resourceId, "borders", () -> finalBase != null
                    ? mergeBorders(finalBase.borders(),
                    optionalSection(resourceId, root, "borders", BORDER_KEYS))
                    : readBorders(requiredSection(resourceId, root, "borders", BORDER_KEYS)));
            UiTheme.Elevation elevation = validated(resourceId, "elevation", () -> finalBase != null
                    ? mergeElevation(finalBase.elevation(),
                    optionalSection(resourceId, root, "elevation", ELEVATION_KEYS))
                    : readElevation(requiredSection(resourceId, root, "elevation", ELEVATION_KEYS)));
            UiTheme.Motion motion = validated(resourceId, "motion", () -> finalBase != null
                    ? mergeMotion(finalBase.motion(),
                    optionalSection(resourceId, root, "motion", MOTION_KEYS))
                    : readMotion(requiredSection(resourceId, root, "motion", MOTION_KEYS)));
            UiTheme.Controls controls = validated(resourceId, "controls", () -> finalBase != null
                    ? mergeControls(finalBase.controls(),
                    optionalSection(resourceId, root, "controls", CONTROLS_KEYS))
                    : readControls(requiredSection(resourceId, root, "controls", CONTROLS_KEYS)));
            return validated(resourceId, "$", () -> new UiTheme(id.trim(), dark, highContrast, palette, typography,
                    spacing, radii, borders, elevation, motion, controls));
        } catch (IllegalArgumentException failure) {
            throw withResource(resourceId, failure);
        }
    }

    /**
     * 加载目录下全部 {@code *.json} 主题并按文件名顺序注册到 {@code registry}；
     * 可重复调用以热重载编辑后的主题文件。
     */
    public static List<UiTheme> loadDirectory(Path directory, UiRegistry registry) throws IOException {
        Objects.requireNonNull(directory, "directory");
        Objects.requireNonNull(registry, "registry");
        if (!Files.isDirectory(directory)) {
            return List.of();
        }
        List<Path> files;
        try (Stream<Path> stream = Files.list(directory)) {
            files = stream.filter(Files::isRegularFile)
                    .filter(path -> path.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".json"))
                    .sorted(Comparator.comparing(path -> path.getFileName().toString()))
                    .collect(java.util.stream.Collectors.toList());
        }
        List<UiTheme> loaded = new ArrayList<>();
        List<Path> pending = new ArrayList<>(files);
        while (!pending.isEmpty()) {
            boolean progress = false;
            for (int index = 0; index < pending.size(); index++) {
                Path file = pending.get(index);
                String json = Files.readString(file, StandardCharsets.UTF_8);
                try {
                    UiTheme theme = parseInternal(file.toString(), json, name -> registry.theme(name).orElseThrow(
                            () -> new IllegalArgumentException("root.extends: Unknown base UI theme: " + name)));
                    registry.registerOrReplaceTheme(theme.id(), theme);
                    loaded.add(theme);
                    pending.remove(index);
                    index--;
                    progress = true;
                } catch (IllegalArgumentException unresolvedBase) {
                    String message = unresolvedBase.getMessage() == null ? "" : unresolvedBase.getMessage();
                    if (!message.contains("Unknown base UI theme")) {
                        throw unresolvedBase;
                    }
                }
            }
            if (!progress) {
                Path file = pending.get(0);
                throw new IllegalArgumentException("Theme file " + file.getFileName()
                        + " extends an unknown theme");
            }
        }
        return List.copyOf(loaded);
    }

    private static Map<String, Object> requiredSection(
            String resourceId, Map<String, Object> root, String key, String[] allowed) {
        return UiJson.objectWithKnownKeys(resourceId, root, key, key, allowed);
    }

    private static Map<String, Object> optionalSection(
            String resourceId, Map<String, Object> root, String key, String[] allowed) {
        return UiJson.optionalObject(resourceId, root, key, key, allowed);
    }

    private static <T> T validated(String resourceId, String section, java.util.function.Supplier<T> supplier) {
        try {
            return supplier.get();
        } catch (IllegalArgumentException invalid) {
            String message = invalid.getMessage() == null ? "Invalid UI theme value" : invalid.getMessage();
            if (message.startsWith(resourceId + ": ")) {
                message = message.substring(resourceId.length() + 2);
            }
            throw UiJson.error(resourceId, section, message);
        }
    }

    private static IllegalArgumentException withResource(String resourceId, IllegalArgumentException failure) {
        String message = failure.getMessage();
        if (message != null && message.startsWith(resourceId + ": ")) {
            return failure;
        }
        return new IllegalArgumentException(resourceId + ": " + (message == null ? "Invalid UI theme" : message),
                failure);
    }

    private static UiTheme.Palette readPalette(Map<String, Object> values) {
        int[] tokens = new int[PALETTE_KEYS.length];
        for (int index = 0; index < PALETTE_KEYS.length; index++) {
            String key = PALETTE_KEYS[index];
            tokens[index] = requiredColor(values, key, "palette");
        }
        return new UiTheme.Palette(tokens[0], tokens[1], tokens[2], tokens[3], tokens[4], tokens[5],
                tokens[6], tokens[7], tokens[8], tokens[9], tokens[10], tokens[11], tokens[12],
                tokens[13], tokens[14], tokens[15], tokens[16], tokens[17], tokens[18], tokens[19],
                tokens[20], tokens[21], tokens[22], tokens[23], tokens[24], tokens[25]);
    }

    private static UiTheme.Palette mergePalette(UiTheme.Palette base, Map<String, Object> values) {
        int[] tokens = {
                base.surface(), base.surfaceRaised(), base.surfaceSunken(), base.surfaceOverlay(),
                base.border(), base.borderStrong(), base.text(), base.textMuted(), base.textInverse(),
                base.accent(), base.accentHover(), base.accentPressed(), base.accentText(),
                base.success(), base.warning(), base.danger(), base.focus(), base.scrim(), base.shadow(),
                base.selection(), base.hover(), base.pressed(), base.disabledSurface(), base.disabledText(),
                base.tooltipSurface(), base.inputSurface()
        };
        for (int index = 0; index < PALETTE_KEYS.length; index++) {
            String key = PALETTE_KEYS[index];
            if (values.containsKey(key)) {
                tokens[index] = color(values.get(key), "palette." + key);
            }
        }
        return new UiTheme.Palette(tokens[0], tokens[1], tokens[2], tokens[3], tokens[4], tokens[5],
                tokens[6], tokens[7], tokens[8], tokens[9], tokens[10], tokens[11], tokens[12],
                tokens[13], tokens[14], tokens[15], tokens[16], tokens[17], tokens[18], tokens[19],
                tokens[20], tokens[21], tokens[22], tokens[23], tokens[24], tokens[25]);
    }

    private static UiTheme.Typography readTypography(Map<String, Object> values) {
        return new UiTheme.Typography(
                requiredNumber(values, "displayPx", "typography"),
                requiredNumber(values, "titlePx", "typography"),
                requiredNumber(values, "headingPx", "typography"),
                requiredNumber(values, "bodyPx", "typography"),
                requiredNumber(values, "labelPx", "typography"),
                requiredNumber(values, "captionPx", "typography"),
                requiredBool(values, "boldHeadings", "typography"),
                requiredNumber(values, "lineGap", "typography"));
    }

    private static UiTheme.Typography mergeTypography(UiTheme.Typography base, Map<String, Object> values) {
        return new UiTheme.Typography(
                number(values, "displayPx", base.displayPx(), "typography"),
                number(values, "titlePx", base.titlePx(), "typography"),
                number(values, "headingPx", base.headingPx(), "typography"),
                number(values, "bodyPx", base.bodyPx(), "typography"),
                number(values, "labelPx", base.labelPx(), "typography"),
                number(values, "captionPx", base.captionPx(), "typography"),
                bool(values, "boldHeadings", base.boldHeadings(), "typography"),
                number(values, "lineGap", base.lineGap(), "typography"));
    }

    private static UiTheme.Spacing readSpacing(Map<String, Object> values) {
        float[] tokens = new float[SPACING_KEYS.length];
        for (int index = 0; index < SPACING_KEYS.length; index++) {
            tokens[index] = requiredNumber(values, SPACING_KEYS[index], "spacing");
        }
        return new UiTheme.Spacing(tokens[0], tokens[1], tokens[2], tokens[3], tokens[4], tokens[5]);
    }

    private static UiTheme.Spacing mergeSpacing(UiTheme.Spacing base, Map<String, Object> values) {
        float[] defaults = {base.xs(), base.sm(), base.md(), base.lg(), base.xl(), base.xxl()};
        for (int index = 0; index < SPACING_KEYS.length; index++) {
            defaults[index] = number(values, SPACING_KEYS[index], defaults[index], "spacing");
        }
        return new UiTheme.Spacing(defaults[0], defaults[1], defaults[2], defaults[3], defaults[4], defaults[5]);
    }

    private static UiTheme.Radii readRadii(Map<String, Object> values) {
        float[] tokens = new float[RADII_KEYS.length];
        for (int index = 0; index < RADII_KEYS.length; index++) {
            tokens[index] = requiredNumber(values, RADII_KEYS[index], "radii");
        }
        return new UiTheme.Radii(tokens[0], tokens[1], tokens[2], tokens[3]);
    }

    private static UiTheme.Radii mergeRadii(UiTheme.Radii base, Map<String, Object> values) {
        float[] defaults = {base.sm(), base.md(), base.lg(), base.pill()};
        for (int index = 0; index < RADII_KEYS.length; index++) {
            defaults[index] = number(values, RADII_KEYS[index], defaults[index], "radii");
        }
        return new UiTheme.Radii(defaults[0], defaults[1], defaults[2], defaults[3]);
    }

    private static UiTheme.Borders readBorders(Map<String, Object> values) {
        float[] tokens = new float[BORDER_KEYS.length];
        for (int index = 0; index < BORDER_KEYS.length; index++) {
            tokens[index] = requiredNumber(values, BORDER_KEYS[index], "borders");
        }
        return new UiTheme.Borders(tokens[0], tokens[1], tokens[2]);
    }

    private static UiTheme.Borders mergeBorders(UiTheme.Borders base, Map<String, Object> values) {
        float[] defaults = {base.hairline(), base.regular(), base.strong()};
        for (int index = 0; index < BORDER_KEYS.length; index++) {
            defaults[index] = number(values, BORDER_KEYS[index], defaults[index], "borders");
        }
        return new UiTheme.Borders(defaults[0], defaults[1], defaults[2]);
    }

    private static UiTheme.Elevation readElevation(Map<String, Object> values) {
        return new UiTheme.Elevation(
                requiredNumber(values, "shadowOffset", "elevation"),
                requiredNumber(values, "shadowAlpha", "elevation"),
                requiredNumber(values, "scrimAlpha", "elevation"),
                requiredInteger(values, "shadowLayers", "elevation"));
    }

    private static UiTheme.Elevation mergeElevation(UiTheme.Elevation base, Map<String, Object> values) {
        return new UiTheme.Elevation(
                number(values, "shadowOffset", base.shadowOffset(), "elevation"),
                number(values, "shadowAlpha", base.shadowAlpha(), "elevation"),
                number(values, "scrimAlpha", base.scrimAlpha(), "elevation"),
                integer(values, "shadowLayers", base.shadowLayers(), "elevation"));
    }

    private static UiTheme.Motion readMotion(Map<String, Object> values) {
        return new UiTheme.Motion(
                requiredInteger(values, "fastMs", "motion"),
                requiredInteger(values, "normalMs", "motion"),
                requiredInteger(values, "slowMs", "motion"),
                requiredInteger(values, "toastMs", "motion"),
                requiredInteger(values, "tooltipDelayMs", "motion"),
                requiredEasing(values, "easing", "motion"));
    }

    private static UiTheme.Motion mergeMotion(UiTheme.Motion base, Map<String, Object> values) {
        UiTheme.Easing easing = values.containsKey("easing")
                ? easing(values.get("easing"), "motion.easing") : base.easing();
        return new UiTheme.Motion(
                integer(values, "fastMs", base.fastMs(), "motion"),
                integer(values, "normalMs", base.normalMs(), "motion"),
                integer(values, "slowMs", base.slowMs(), "motion"),
                integer(values, "toastMs", base.toastMs(), "motion"),
                integer(values, "tooltipDelayMs", base.tooltipDelayMs(), "motion"),
                easing);
    }

    private static UiTheme.Controls readControls(Map<String, Object> values) {
        return new UiTheme.Controls(
                requiredNumber(values, "buttonHeight", "controls"),
                requiredNumber(values, "fieldHeight", "controls"),
                requiredNumber(values, "rowHeight", "controls"),
                requiredNumber(values, "scrollbarWidth", "controls"),
                requiredNumber(values, "focusRingWidth", "controls"),
                requiredNumber(values, "minTouchTarget", "controls"),
                requiredNumber(values, "iconSize", "controls"));
    }

    private static UiTheme.Controls mergeControls(UiTheme.Controls base, Map<String, Object> values) {
        return new UiTheme.Controls(
                number(values, "buttonHeight", base.buttonHeight(), "controls"),
                number(values, "fieldHeight", base.fieldHeight(), "controls"),
                number(values, "rowHeight", base.rowHeight(), "controls"),
                number(values, "scrollbarWidth", base.scrollbarWidth(), "controls"),
                number(values, "focusRingWidth", base.focusRingWidth(), "controls"),
                number(values, "minTouchTarget", base.minTouchTarget(), "controls"),
                number(values, "iconSize", base.iconSize(), "controls"));
    }

    private static int color(Object raw, String path) {
        long value;
        if (raw instanceof Number number) {
            double asDouble = number.doubleValue();
            if (!Double.isFinite(asDouble) || asDouble != Math.rint(asDouble)) {
                throw new IllegalArgumentException(path + " must be a 24-bit integer or hex colour");
            }
            value = number.longValue();
        } else if (raw instanceof String text) {
            String trimmed = text.trim();
            if (trimmed.startsWith("#")) {
                trimmed = trimmed.substring(1);
            } else if (trimmed.toLowerCase(Locale.ROOT).startsWith("0x")) {
                trimmed = trimmed.substring(2);
            }
            if (trimmed.length() != 6) {
                throw new IllegalArgumentException(path + " must be a 6-digit hex colour, got " + text);
            }
            try {
                value = Long.parseLong(trimmed, 16);
            } catch (NumberFormatException invalid) {
                throw new IllegalArgumentException(path + " is not a valid hex colour: " + text);
            }
        } else {
            throw new IllegalArgumentException(path + " must be a 24-bit integer or hex colour");
        }
        if (value < 0 || value > 0xFFFFFFL) {
            throw new IllegalArgumentException(path + " must be a 24-bit colour, got " + value);
        }
        return (int) value;
    }

    private static Object requiredValue(Map<String, Object> values, String key, String section) {
        if (!values.containsKey(key) || values.get(key) == null) {
            throw new IllegalArgumentException("Missing required theme token " + section + "." + key);
        }
        return values.get(key);
    }

    private static String requiredString(Map<String, Object> values, String key) {
        Object raw = requiredValue(values, key, "root");
        if (!(raw instanceof String text)) {
            throw new IllegalArgumentException("root." + key + " must be a string");
        }
        return text;
    }

    private static String optionalString(Map<String, Object> values, String key) {
        if (!values.containsKey(key)) {
            return null;
        }
        if (!(values.get(key) instanceof String text)) {
            throw new IllegalArgumentException("root." + key + " must be a string");
        }
        return text;
    }

    private static boolean bool(Map<String, Object> values, String key, boolean fallback, String section) {
        if (!values.containsKey(key)) {
            return fallback;
        }
        if (!(values.get(key) instanceof Boolean flag)) {
            throw new IllegalArgumentException(section + "." + key + " must be a boolean");
        }
        return flag;
    }

    private static boolean requiredBool(Map<String, Object> values, String key, String section) {
        Object raw = requiredValue(values, key, section);
        if (!(raw instanceof Boolean flag)) {
            throw new IllegalArgumentException(section + "." + key + " must be a boolean");
        }
        return flag;
    }

    private static float number(Map<String, Object> values, String key, float fallback, String section) {
        if (!values.containsKey(key)) {
            return fallback;
        }
        if (!(values.get(key) instanceof Number number)) {
            throw new IllegalArgumentException(section + "." + key + " must be a number");
        }
        float value = number.floatValue();
        if (!Float.isFinite(value)) {
            throw new IllegalArgumentException(section + "." + key + " must be finite");
        }
        return value;
    }

    private static float requiredNumber(Map<String, Object> values, String key, String section) {
        Object raw = requiredValue(values, key, section);
        if (!(raw instanceof Number number)) {
            throw new IllegalArgumentException(section + "." + key + " must be a number");
        }
        float value = number.floatValue();
        if (!Float.isFinite(value)) {
            throw new IllegalArgumentException(section + "." + key + " must be finite");
        }
        return value;
    }

    private static int integer(Map<String, Object> values, String key, int fallback, String section) {
        if (!values.containsKey(key)) {
            return fallback;
        }
        return integerValue(values.get(key), section + "." + key);
    }

    private static int requiredInteger(Map<String, Object> values, String key, String section) {
        return integerValue(requiredValue(values, key, section), section + "." + key);
    }

    private static int integerValue(Object raw, String path) {
        if (!(raw instanceof Number number)) {
            throw new IllegalArgumentException(path + " must be an integer");
        }
        double value = number.doubleValue();
        if (!Double.isFinite(value) || value != Math.rint(value)) {
            throw new IllegalArgumentException(path + " must be an integer");
        }
        if (value < Integer.MIN_VALUE || value > Integer.MAX_VALUE) {
            throw new IllegalArgumentException(path + " must be a 32-bit integer");
        }
        return (int) value;
    }

    private static int requiredColor(Map<String, Object> values, String key, String section) {
        return color(requiredValue(values, key, section), section + "." + key);
    }

    private static UiTheme.Easing requiredEasing(Map<String, Object> values, String key, String section) {
        return easing(requiredValue(values, key, section), section + "." + key);
    }

    private static UiTheme.Easing easing(Object raw, String path) {
        if (!(raw instanceof String text)) {
            throw new IllegalArgumentException(path + " must be a string");
        }
        try {
            return UiTheme.Easing.valueOf(text.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException invalid) {
            throw new IllegalArgumentException("Unknown " + path + ": " + text);
        }
    }
}
