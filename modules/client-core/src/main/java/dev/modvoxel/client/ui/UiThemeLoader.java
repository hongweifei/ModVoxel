package dev.modvoxel.client.ui;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Stream;

/**
 * 从 JSON （{@link UiApi#THEME_JSON_SCHEMA}）加载并深度合并数据驱动的 UI 主题。
 *
 * <p>主题文档通过 {@code extends} （内置或先前加载的主题 ID）命名其基础，并仅覆盖它想要更改的标记：</p>
 * <pre>{@code
 * {
 *   "id": "midnight",
 *   "extends": "dark",
 *   "palette": { "accent": "#6EA8FF", "surface": 1579032 },
 *   "spacing": { "md": 14 },
 *   "radii": { "md": 10 },
 *   "typography": { "bodyPx": 15 },
 *   "motion": { "normalMs": 180, "easing": "IN_OUT_CUBIC" },
 *   "controls": { "buttonHeight": 44 }
 * }
 * }</pre>
 *
 * <p>颜色接受 {@code "#RRGGBB"}、{@code "0xRRGGBB"} 或 24 位整数。未知标记和无效值会失败并返回 {@link IllegalArgumentException}。{@link #loadDirectory(Path, UiRegistry)} 向 {@link UiRegistry#registerOrReplaceTheme(String, UiTheme)} 注册主题，因此编辑文件后再次调用它是确定性热重载。</p>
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

    /** 解析扩展内置主题或 {@code registry} 中已存在的主题的 JSON 主题。 */
    public static UiTheme parse(String json, UiRegistry registry) {
        Objects.requireNonNull(registry, "registry");
        return parse(json, name -> registry.theme(name).orElseThrow(
                () -> new IllegalArgumentException("Unknown base UI theme: " + name)));
    }

    /** 解析 JSON 主题，解析 {@code extends} 到 {@code resolver}。 */
    public static UiTheme parse(String json, Function<String, UiTheme> resolver) {
        Objects.requireNonNull(json, "json");
        Objects.requireNonNull(resolver, "resolver");
        Object rootValue = new Parser(json).parseDocument();
        if (!(rootValue instanceof Map<?, ?> rawRoot)) {
            throw new IllegalArgumentException("Theme JSON root must be an object");
        }
        Map<String, Object> root = stringMap(rawRoot, "root");
        requireKnownKeys(root, "", ROOT_KEYS);
        String id = string(root, "id", null);
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("Theme JSON requires a non-blank string 'id'");
        }
        String extendsId = string(root, "extends", null);
        UiTheme base;
        if (extendsId != null && !extendsId.isBlank()) {
            base = Objects.requireNonNull(resolver.apply(extendsId),
                    () -> "Unknown base UI theme: " + extendsId);
        } else {
            boolean dark = bool(root, "dark", true);
            base = dark ? UiTheme.DARK : UiTheme.LIGHT;
        }
        boolean dark = bool(root, "dark", base.dark());
        boolean highContrast = bool(root, "highContrast", base.highContrast());
        UiTheme.Palette palette = mergePalette(base.palette(), map(root, "palette"));
        UiTheme.Typography typography = mergeTypography(base.typography(), map(root, "typography"));
        UiTheme.Spacing spacing = mergeSpacing(base.spacing(), map(root, "spacing"));
        UiTheme.Radii radii = mergeRadii(base.radii(), map(root, "radii"));
        UiTheme.Borders borders = mergeBorders(base.borders(), map(root, "borders"));
        UiTheme.Elevation elevation = mergeElevation(base.elevation(), map(root, "elevation"));
        UiTheme.Motion motion = mergeMotion(base.motion(), map(root, "motion"));
        UiTheme.Controls controls = mergeControls(base.controls(), map(root, "controls"));
        return new UiTheme(id.trim(), dark, highContrast, palette, typography, spacing, radii, borders,
                elevation, motion, controls);
    }

    /**
     * 按确定的文件名顺序加载 {@code directory} 中的每个 {@code *.json} 文件，注册/替换 {@code registry} 中的主题。再次调用以热重载已编辑的文件。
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
                    UiTheme theme = parse(json, registry);
                    registry.registerOrReplaceTheme(theme.id(), theme);
                    loaded.add(theme);
                    pending.remove(index);
                    index--;
                    progress = true;
                } catch (IllegalArgumentException unresolvedBase) {
                    String message = unresolvedBase.getMessage() == null ? "" : unresolvedBase.getMessage();
                    if (!message.startsWith("Unknown base UI theme")) {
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

    private static UiTheme.Palette mergePalette(UiTheme.Palette base, Map<String, Object> values) {
        requireKnownKeys(values, "palette", PALETTE_KEYS);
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

    private static UiTheme.Typography mergeTypography(UiTheme.Typography base, Map<String, Object> values) {
        requireKnownKeys(values, "typography", TYPOGRAPHY_KEYS);
        return new UiTheme.Typography(
                number(values, "displayPx", base.displayPx(), "typography"),
                number(values, "titlePx", base.titlePx(), "typography"),
                number(values, "headingPx", base.headingPx(), "typography"),
                number(values, "bodyPx", base.bodyPx(), "typography"),
                number(values, "labelPx", base.labelPx(), "typography"),
                number(values, "captionPx", base.captionPx(), "typography"),
                bool(values, "boldHeadings", base.boldHeadings()),
                number(values, "lineGap", base.lineGap(), "typography"));
    }

    private static UiTheme.Spacing mergeSpacing(UiTheme.Spacing base, Map<String, Object> values) {
        requireKnownKeys(values, "spacing", SPACING_KEYS);
        float[] defaults = {base.xs(), base.sm(), base.md(), base.lg(), base.xl(), base.xxl()};
        for (int index = 0; index < SPACING_KEYS.length; index++) {
            defaults[index] = number(values, SPACING_KEYS[index], defaults[index], "spacing");
        }
        return new UiTheme.Spacing(defaults[0], defaults[1], defaults[2], defaults[3], defaults[4], defaults[5]);
    }

    private static UiTheme.Radii mergeRadii(UiTheme.Radii base, Map<String, Object> values) {
        requireKnownKeys(values, "radii", RADII_KEYS);
        float[] defaults = {base.sm(), base.md(), base.lg(), base.pill()};
        for (int index = 0; index < RADII_KEYS.length; index++) {
            defaults[index] = number(values, RADII_KEYS[index], defaults[index], "radii");
        }
        return new UiTheme.Radii(defaults[0], defaults[1], defaults[2], defaults[3]);
    }

    private static UiTheme.Borders mergeBorders(UiTheme.Borders base, Map<String, Object> values) {
        requireKnownKeys(values, "borders", BORDER_KEYS);
        float[] defaults = {base.hairline(), base.regular(), base.strong()};
        for (int index = 0; index < BORDER_KEYS.length; index++) {
            defaults[index] = number(values, BORDER_KEYS[index], defaults[index], "borders");
        }
        return new UiTheme.Borders(defaults[0], defaults[1], defaults[2]);
    }

    private static UiTheme.Elevation mergeElevation(UiTheme.Elevation base, Map<String, Object> values) {
        requireKnownKeys(values, "elevation", ELEVATION_KEYS);
        return new UiTheme.Elevation(
                number(values, "shadowOffset", base.shadowOffset(), "elevation"),
                number(values, "shadowAlpha", base.shadowAlpha(), "elevation"),
                number(values, "scrimAlpha", base.scrimAlpha(), "elevation"),
                integer(values, "shadowLayers", base.shadowLayers(), "elevation"));
    }

    private static UiTheme.Motion mergeMotion(UiTheme.Motion base, Map<String, Object> values) {
        requireKnownKeys(values, "motion", MOTION_KEYS);
        UiTheme.Easing easing = base.easing();
        if (values.containsKey("easing")) {
            Object raw = values.get("easing");
            if (!(raw instanceof String text)) {
                throw new IllegalArgumentException("motion.easing must be a string");
            }
            try {
                easing = UiTheme.Easing.valueOf(text.trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException invalid) {
                throw new IllegalArgumentException("Unknown motion.easing: " + text);
            }
        }
        return new UiTheme.Motion(
                integer(values, "fastMs", base.fastMs(), "motion"),
                integer(values, "normalMs", base.normalMs(), "motion"),
                integer(values, "slowMs", base.slowMs(), "motion"),
                integer(values, "toastMs", base.toastMs(), "motion"),
                integer(values, "tooltipDelayMs", base.tooltipDelayMs(), "motion"),
                easing);
    }

    private static UiTheme.Controls mergeControls(UiTheme.Controls base, Map<String, Object> values) {
        requireKnownKeys(values, "controls", CONTROLS_KEYS);
        return new UiTheme.Controls(
                number(values, "buttonHeight", base.buttonHeight(), "controls"),
                number(values, "fieldHeight", base.fieldHeight(), "controls"),
                number(values, "rowHeight", base.rowHeight(), "controls"),
                number(values, "scrollbarWidth", base.scrollbarWidth(), "controls"),
                number(values, "focusRingWidth", base.focusRingWidth(), "controls"),
                number(values, "minTouchTarget", base.minTouchTarget(), "controls"),
                number(values, "iconSize", base.iconSize(), "controls"));
    }

    private static void requireKnownKeys(Map<String, Object> values, String section, String[] allowed) {
        for (String key : values.keySet()) {
            boolean known = false;
            for (String candidate : allowed) {
                if (candidate.equals(key)) {
                    known = true;
                    break;
                }
            }
            if (!known) {
                String path = section.isEmpty() ? key : section + "." + key;
                throw new IllegalArgumentException("Unknown UI theme token: " + path);
            }
        }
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

    private static Map<String, Object> map(Map<String, Object> root, String key) {
        Object raw = root.get(key);
        if (raw == null) {
            return Map.of();
        }
        if (!(raw instanceof Map<?, ?> rawMap)) {
            throw new IllegalArgumentException("'" + key + "' must be an object");
        }
        return stringMap(rawMap, key);
    }

    private static Map<String, Object> stringMap(Map<?, ?> raw, String path) {
        Map<String, Object> result = new LinkedHashMap<>();
        for (Map.Entry<?, ?> entry : raw.entrySet()) {
            if (!(entry.getKey() instanceof String key)) {
                throw new IllegalArgumentException(path + " keys must be strings");
            }
            result.put(key, entry.getValue());
        }
        return result;
    }

    private static String string(Map<String, Object> values, String key, String fallback) {
        Object raw = values.get(key);
        if (raw == null) {
            return fallback;
        }
        if (!(raw instanceof String text)) {
            throw new IllegalArgumentException("'" + key + "' must be a string");
        }
        return text;
    }

    private static boolean bool(Map<String, Object> values, String key, boolean fallback) {
        Object raw = values.get(key);
        if (raw == null) {
            return fallback;
        }
        if (!(raw instanceof Boolean flag)) {
            throw new IllegalArgumentException("'" + key + "' must be a boolean");
        }
        return flag;
    }

    private static float number(Map<String, Object> values, String key, float fallback, String section) {
        Object raw = values.get(key);
        if (raw == null) {
            return fallback;
        }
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
        Object raw = values.get(key);
        if (raw == null) {
            return fallback;
        }
        if (!(raw instanceof Number number)) {
            throw new IllegalArgumentException(section + "." + key + " must be an integer");
        }
        double value = number.doubleValue();
        if (!Double.isFinite(value) || value != Math.rint(value)) {
            throw new IllegalArgumentException(section + "." + key + " must be an integer");
        }
        return (int) value;
    }

    /** 用于主题文档（对象、数组、字符串、数字、布尔值）的最小无依赖 JSON 解析器。 */
    private static final class Parser {
        private final String source;
        private int index;

        Parser(String source) {
            this.source = source;
        }

        Object parseDocument() {
            skipWhitespace();
            Object value = parseValue();
            skipWhitespace();
            if (index != source.length()) {
                throw error("Unexpected trailing content");
            }
            return value;
        }

        private Object parseValue() {
            skipWhitespace();
            if (index >= source.length()) {
                throw error("Unexpected end of input");
            }
            char c = source.charAt(index);
            return switch (c) {
                case '{' -> parseObject();
                case '[' -> parseArray();
                case '"' -> parseString();
                case 't', 'f' -> parseBoolean();
                case 'n' -> parseNull();
                default -> parseNumber();
            };
        }

        private Map<String, Object> parseObject() {
            expect('{');
            Map<String, Object> result = new LinkedHashMap<>();
            skipWhitespace();
            if (peek('}')) {
                index++;
                return result;
            }
            while (true) {
                skipWhitespace();
                String key = parseString();
                skipWhitespace();
                expect(':');
                Object value = parseValue();
                result.put(key, value);
                skipWhitespace();
                if (peek(',')) {
                    index++;
                    continue;
                }
                expect('}');
                return result;
            }
        }

        private List<Object> parseArray() {
            expect('[');
            List<Object> result = new ArrayList<>();
            skipWhitespace();
            if (peek(']')) {
                index++;
                return result;
            }
            while (true) {
                result.add(parseValue());
                skipWhitespace();
                if (peek(',')) {
                    index++;
                    continue;
                }
                expect(']');
                return result;
            }
        }

        private String parseString() {
            expect('"');
            StringBuilder builder = new StringBuilder();
            while (index < source.length()) {
                char c = source.charAt(index++);
                if (c == '"') {
                    return builder.toString();
                }
                if (c == '\\') {
                    if (index >= source.length()) {
                        throw error("Unterminated escape");
                    }
                    char escape = source.charAt(index++);
                    switch (escape) {
                        case '"', '\\', '/' -> builder.append(escape);
                        case 'b' -> builder.append('\b');
                        case 'f' -> builder.append('\f');
                        case 'n' -> builder.append('\n');
                        case 'r' -> builder.append('\r');
                        case 't' -> builder.append('\t');
                        case 'u' -> {
                            if (index + 4 > source.length()) {
                                throw error("Incomplete unicode escape");
                            }
                            try {
                                builder.append((char) Integer.parseInt(source.substring(index, index + 4), 16));
                            } catch (NumberFormatException invalid) {
                                throw error("Invalid unicode escape");
                            }
                            index += 4;
                        }
                        default -> throw error("Invalid escape \\" + escape);
                    }
                } else {
                    builder.append(c);
                }
            }
            throw error("Unterminated string");
        }

        private Boolean parseBoolean() {
            if (source.startsWith("true", index)) {
                index += 4;
                return Boolean.TRUE;
            }
            if (source.startsWith("false", index)) {
                index += 5;
                return Boolean.FALSE;
            }
            throw error("Invalid literal");
        }

        private Object parseNull() {
            if (source.startsWith("null", index)) {
                index += 4;
                return null;
            }
            throw error("Invalid literal");
        }

        private Number parseNumber() {
            int start = index;
            if (peek('-')) {
                index++;
            }
            boolean decimal = false;
            while (index < source.length()) {
                char c = source.charAt(index);
                if (Character.isDigit(c)) {
                    index++;
                } else if (c == '.' || c == 'e' || c == 'E' || c == '+' || c == '-') {
                    decimal = true;
                    index++;
                } else {
                    break;
                }
            }
            if (start == index) {
                throw error("Expected a value");
            }
            String token = source.substring(start, index);
            try {
                return decimal ? Double.parseDouble(token) : Long.parseLong(token);
            } catch (NumberFormatException invalid) {
                throw error("Invalid number '" + token + "'");
            }
        }

        private void skipWhitespace() {
            while (index < source.length() && Character.isWhitespace(source.charAt(index))) {
                index++;
            }
        }

        private boolean peek(char expected) {
            return index < source.length() && source.charAt(index) == expected;
        }

        private void expect(char expected) {
            skipWhitespace();
            if (!peek(expected)) {
                throw error("Expected '" + expected + "'");
            }
            index++;
        }

        private IllegalArgumentException error(String message) {
            return new IllegalArgumentException("Theme JSON error at offset " + index + ": " + message);
        }
    }
}
