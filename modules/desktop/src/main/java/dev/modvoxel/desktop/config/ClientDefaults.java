package dev.modvoxel.desktop.config;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.resource.ResourceManager;
import dev.modvoxel.client.resource.ClientResources;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * 桌面客户端默认配置与取值范围元数据，唯一数据源为
 * {@code modvoxel:config/client-defaults.tsv}。
 *
 * <p>资源通过 {@link ClientResources} 严格 UTF-8 读取并按需缓存为不可变对象。解析拒绝未知表头、
 * 未知键、缺失键、重复键、未知类型和越界或类型不符的默认值；资源缺失、UTF-8 损坏或内容非法均快速失败。
 * 配置键按前缀分为 {@code setting.}（属性文件设置）、{@code cli.}（命令行默认值）与
 * {@code window.}（窗口初始参数）。</p>
 */
public final class ClientDefaults {

    /** 默认配置文件资源标识。 */
    public static final ResourceLocation RESOURCE = ResourceLocation.of("modvoxel", "config/client-defaults.tsv");

    private static final String HEADER = "key\ttype\tdefault\tmin\tmax\tallowed\tauto";
    private static final Pattern NAME = Pattern.compile("[a-z][A-Za-z0-9]*");
    private static final Set<String> SCOPES = Set.of("setting", "cli", "window");
    private static final Set<String> REQUIRED_KEYS = Set.of(
            "setting.theme", "setting.language", "setting.uiScale", "setting.renderDistance",
            "setting.fov", "setting.vsync", "setting.windowMode", "setting.resolutionWidth",
            "setting.resolutionHeight", "setting.particleLevel", "setting.smoothLighting",
            "setting.reducedMotion", "setting.subtitles", "setting.mouseSensitivity",
            "setting.invertY", "setting.touchControls", "setting.masterVolume",
            "setting.musicVolume", "setting.effectsVolume", "setting.ambientVolume",
            "setting.audioMuted", "setting.audioDevice",
            "cli.backend", "cli.mods", "cli.frames", "cli.seed", "cli.timeOfDay", "cli.fly",
            "cli.demo", "cli.screen", "cli.benchmark", "cli.vsync", "cli.underwater", "cli.waterView",
            "cli.imeDebug", "cli.noConfig", "cli.resizeTest", "cli.noAudio", "cli.audioTest",
            "cli.audioDevice", "cli.resizeTestWidth", "cli.resizeTestHeight",
            "cli.resizeTestMinFrames",
            "window.width", "window.height");

    /** 字段类型。 */
    public enum Kind {
        STRING,
        INT,
        LONG,
        FLOAT,
        BOOL,
        ENUM
    }

    /**
     * 单个配置项的不可变规范。
     *
     * @param key 完整键名（{@code scope.name}）
     * @param scope 作用域（{@code setting}/{@code cli}/{@code window}）
     * @param name 作用域内名称
     * @param kind 字段类型
     * @param defaultValue 资源中的默认值文本
     * @param min 数值下限，非数值字段为 {@code null}
     * @param max 数值上限，非数值字段为 {@code null}
     * @param allowed 枚举允许值，非枚举字段为空列表
     * @param auto 自动值（例如 UI 缩放 {@code auto}），未声明时为 {@code null}
     */
    public record Spec(String key, String scope, String name, Kind kind, String defaultValue,
            Double min, Double max, List<String> allowed, Double auto) {

        public Spec {
            Objects.requireNonNull(key, "key");
            Objects.requireNonNull(scope, "scope");
            Objects.requireNonNull(name, "name");
            Objects.requireNonNull(kind, "kind");
            Objects.requireNonNull(defaultValue, "defaultValue");
            allowed = List.copyOf(allowed);
        }

        public int intDefault() {
            return Integer.parseInt(defaultValue);
        }

        public long longDefault() {
            return Long.parseLong(defaultValue);
        }

        public float floatDefault() {
            return Float.parseFloat(defaultValue);
        }

        public boolean boolDefault() {
            return Boolean.parseBoolean(defaultValue);
        }

        public int minInt() {
            if (min == null) {
                throw new IllegalStateException("Config key '" + key + "' has no minimum");
            }
            return (int) min.doubleValue();
        }

        public int maxInt() {
            if (max == null) {
                throw new IllegalStateException("Config key '" + key + "' has no maximum");
            }
            return (int) max.doubleValue();
        }

        public double requireAuto() {
            if (auto == null) {
                throw new IllegalStateException("Config key '" + key + "' has no auto value");
            }
            return auto;
        }
    }

    private final List<Spec> settingSpecs;
    private final List<Spec> cliSpecs;
    private final List<Spec> windowSpecs;
    private final Map<String, Spec> settings;
    private final Map<String, Spec> cli;
    private final Map<String, Spec> window;

    private ClientDefaults(List<Spec> settingSpecs, List<Spec> cliSpecs, List<Spec> windowSpecs) {
        this.settingSpecs = List.copyOf(settingSpecs);
        this.cliSpecs = List.copyOf(cliSpecs);
        this.windowSpecs = List.copyOf(windowSpecs);
        this.settings = index(settingSpecs, "setting");
        this.cli = index(cliSpecs, "cli");
        this.window = index(windowSpecs, "window");
    }

    /** 返回已加载并缓存的核心默认配置。 */
    public static ClientDefaults get() {
        return Holder.INSTANCE;
    }

    /** 从指定资源管理器读取默认配置；资源缺失、UTF-8 损坏或内容非法时抛出异常。 */
    public static ClientDefaults load(ResourceManager resources, ResourceLocation location) {
        Objects.requireNonNull(resources, "resources");
        Objects.requireNonNull(location, "location");
        return parse(location.toString(), resources.readUtf8(location));
    }

    /** 解析默认配置文本；格式、键集合、类型、范围或枚举非法时快速失败。 */
    public static ClientDefaults parse(String origin, String text) {
        Objects.requireNonNull(origin, "origin");
        Objects.requireNonNull(text, "text");
        String normalized = text.startsWith("\uFEFF") ? text.substring(1) : text;
        String[] lines = normalized.split("\\r\\n|\\n|\\r", -1);
        Map<String, Spec> parsed = new LinkedHashMap<>();
        boolean headerSeen = false;
        for (int index = 0; index < lines.length; index++) {
            int lineNumber = index + 1;
            String line = lines[index];
            if (line.isBlank() || line.startsWith("#")) {
                continue;
            }
            if (!headerSeen) {
                if (!line.equals(HEADER)) {
                    throw error(origin, lineNumber, "expected header '" + HEADER + "'");
                }
                headerSeen = true;
                continue;
            }
            String[] fields = line.split("\t", -1);
            if (fields.length != 7) {
                throw error(origin, lineNumber, "expected 7 tab-separated columns, got " + fields.length);
            }
            String key = fields[0];
            int dot = key.indexOf('.');
            if (dot <= 0 || dot == key.length() - 1 || key.indexOf('.', dot + 1) >= 0) {
                throw error(origin, lineNumber, "key '" + key + "' must use '<scope>.<name>'");
            }
            String scope = key.substring(0, dot);
            String name = key.substring(dot + 1);
            if (!SCOPES.contains(scope)) {
                throw error(origin, lineNumber, "unknown scope '" + scope + "' in key '" + key + "'");
            }
            if (!NAME.matcher(name).matches()) {
                throw error(origin, lineNumber, "invalid name '" + name + "' in key '" + key + "'");
            }
            if (!REQUIRED_KEYS.contains(key)) {
                throw error(origin, lineNumber, "unknown key '" + key + "'");
            }
            if (parsed.containsKey(key)) {
                throw error(origin, lineNumber, "duplicate key '" + key + "'");
            }
            Kind kind = parseKind(origin, lineNumber, fields[1]);
            String defaultText = fields[2];
            Double min = parseBound(origin, lineNumber, key, "min", fields[3], kind);
            Double max = parseBound(origin, lineNumber, key, "max", fields[4], kind);
            List<String> allowed = parseAllowed(origin, lineNumber, key, fields[5], kind);
            Double auto = parseAuto(origin, lineNumber, key, fields[6], kind);
            validateDefault(origin, lineNumber, key, kind, defaultText, min, max, allowed, auto);
            parsed.put(key, new Spec(key, scope, name, kind, defaultText, min, max, allowed, auto));
        }
        if (!headerSeen) {
            throw new IllegalArgumentException(origin + ": missing defaults header");
        }
        for (String key : REQUIRED_KEYS) {
            if (!parsed.containsKey(key)) {
                throw new IllegalArgumentException(origin + ": missing required key '" + key + "'");
            }
        }
        List<Spec> settingList = new ArrayList<>();
        List<Spec> cliList = new ArrayList<>();
        List<Spec> windowList = new ArrayList<>();
        for (Spec spec : parsed.values()) {
            switch (spec.scope()) {
                case "setting" -> settingList.add(spec);
                case "cli" -> cliList.add(spec);
                case "window" -> windowList.add(spec);
                default -> throw new IllegalStateException("Unsupported scope " + spec.scope());
            }
        }
        return new ClientDefaults(settingList, cliList, windowList);
    }

    /** 返回属性持久化设置规范（不可变、按资源声明顺序）。 */
    public List<Spec> settingSpecs() {
        return settingSpecs;
    }

    /** 返回命令行默认值规范（不可变、按资源声明顺序）。 */
    public List<Spec> cliSpecs() {
        return cliSpecs;
    }

    /** 返回窗口默认参数规范（不可变、按资源声明顺序）。 */
    public List<Spec> windowSpecs() {
        return windowSpecs;
    }

    /** 按属性字段名查询设置规范。 */
    public Spec setting(String name) {
        return require(settings, "setting", name);
    }

    /** 按命令行字段名查询默认值规范。 */
    public Spec cli(String name) {
        return require(cli, "cli", name);
    }

    /** 按窗口字段名查询默认值规范。 */
    public Spec window(String name) {
        return require(window, "window", name);
    }

    public String settingString(String name) {
        return setting(name).defaultValue();
    }

    public int settingInt(String name) {
        return setting(name).intDefault();
    }

    public long settingLong(String name) {
        return setting(name).longDefault();
    }

    public float settingFloat(String name) {
        return setting(name).floatDefault();
    }

    public boolean settingBool(String name) {
        return setting(name).boolDefault();
    }

    public String cliString(String name) {
        return cli(name).defaultValue();
    }

    public int cliInt(String name) {
        return cli(name).intDefault();
    }

    public long cliLong(String name) {
        return cli(name).longDefault();
    }

    public float cliFloat(String name) {
        return cli(name).floatDefault();
    }

    public boolean cliBool(String name) {
        return cli(name).boolDefault();
    }

    public int windowWidth() {
        return window("width").intDefault();
    }

    public int windowHeight() {
        return window("height").intDefault();
    }

    public String defaultTheme() {
        return settingString("theme");
    }

    public String defaultLanguage() {
        return settingString("language");
    }

    public float defaultUiScale() {
        return settingFloat("uiScale");
    }

    public String defaultWindowMode() {
        return settingString("windowMode");
    }

    public boolean defaultVsync() {
        return settingBool("vsync");
    }

    public int resizeTestWidth() {
        return cliInt("resizeTestWidth");
    }

    public int resizeTestHeight() {
        return cliInt("resizeTestHeight");
    }

    public int resizeTestMinFrames() {
        return cliInt("resizeTestMinFrames");
    }

    private static Map<String, Spec> index(List<Spec> specs, String scope) {
        Map<String, Spec> indexed = new LinkedHashMap<>();
        for (Spec spec : specs) {
            if (!spec.scope().equals(scope)) {
                throw new IllegalStateException("Spec '" + spec.key() + "' does not belong to scope " + scope);
            }
            if (indexed.put(spec.name(), spec) != null) {
                throw new IllegalStateException("Duplicate config key '" + spec.key() + "'");
            }
        }
        return Collections.unmodifiableMap(indexed);
    }

    private static Spec require(Map<String, Spec> specs, String scope, String name) {
        Spec spec = specs.get(Objects.requireNonNull(name, "name"));
        if (spec == null) {
            throw new IllegalStateException("Missing client defaults entry '" + scope + "." + name + "'");
        }
        return spec;
    }

    private static Kind parseKind(String origin, int lineNumber, String value) {
        return switch (value) {
            case "string" -> Kind.STRING;
            case "int" -> Kind.INT;
            case "long" -> Kind.LONG;
            case "float" -> Kind.FLOAT;
            case "bool" -> Kind.BOOL;
            case "enum" -> Kind.ENUM;
            default -> throw error(origin, lineNumber, "unknown type '" + value + "'");
        };
    }

    private static Double parseBound(String origin, int lineNumber, String key, String column,
            String text, Kind kind) {
        if (text.isEmpty()) {
            return null;
        }
        if (kind != Kind.INT && kind != Kind.LONG && kind != Kind.FLOAT) {
            throw error(origin, lineNumber, key + ": column '" + column + "' is only valid for numeric types");
        }
        double value;
        try {
            value = Double.parseDouble(text);
        } catch (NumberFormatException invalid) {
            throw error(origin, lineNumber, key + ": invalid " + column + " '" + text + "'");
        }
        if (!Double.isFinite(value)) {
            throw error(origin, lineNumber, key + ": " + column + " must be finite");
        }
        return value;
    }

    private static List<String> parseAllowed(String origin, int lineNumber, String key,
            String text, Kind kind) {
        if (kind != Kind.ENUM) {
            if (!text.isEmpty()) {
                throw error(origin, lineNumber, key + ": allowed list is only valid for enum types");
            }
            return List.of();
        }
        if (text.isEmpty()) {
            throw error(origin, lineNumber, key + ": enum type requires non-empty allowed list");
        }
        String[] values = text.split("\\|", -1);
        LinkedHashSet<String> allowed = new LinkedHashSet<>();
        for (String value : values) {
            if (value.isBlank()) {
                throw error(origin, lineNumber, key + ": allowed value must not be blank");
            }
            if (!allowed.add(value)) {
                throw error(origin, lineNumber, key + ": duplicate allowed value '" + value + "'");
            }
        }
        return List.copyOf(allowed);
    }

    private static Double parseAuto(String origin, int lineNumber, String key, String text, Kind kind) {
        if (text.isEmpty()) {
            return null;
        }
        if (kind != Kind.INT && kind != Kind.LONG && kind != Kind.FLOAT) {
            throw error(origin, lineNumber, key + ": auto value is only valid for numeric types");
        }
        double value;
        try {
            value = Double.parseDouble(text);
        } catch (NumberFormatException invalid) {
            throw error(origin, lineNumber, key + ": invalid auto '" + text + "'");
        }
        if (!Double.isFinite(value)) {
            throw error(origin, lineNumber, key + ": auto must be finite");
        }
        return value;
    }

    private static void validateDefault(String origin, int lineNumber, String key, Kind kind,
            String defaultText, Double min, Double max, List<String> allowed, Double auto) {
        if (min != null && max != null && min > max) {
            throw error(origin, lineNumber, key + ": min must not exceed max");
        }
        switch (kind) {
            case STRING -> {
            }
            case BOOL -> {
                if (!defaultText.equals("true") && !defaultText.equals("false")) {
                    throw error(origin, lineNumber, key + ": bool default must be 'true' or 'false'");
                }
            }
            case ENUM -> {
                if (!allowed.contains(defaultText)) {
                    throw error(origin, lineNumber, key + ": default '" + defaultText
                            + "' is not in allowed values " + allowed);
                }
            }
            case INT -> {
                int value;
                try {
                    value = Integer.parseInt(defaultText);
                } catch (NumberFormatException invalid) {
                    throw error(origin, lineNumber, key + ": invalid int default '" + defaultText + "'");
                }
                if (auto == null || value != auto) {
                    validateNumericRange(origin, lineNumber, key, value, min, max);
                }
            }
            case LONG -> {
                long value;
                try {
                    value = Long.parseLong(defaultText);
                } catch (NumberFormatException invalid) {
                    throw error(origin, lineNumber, key + ": invalid long default '" + defaultText + "'");
                }
                if (auto == null || value != auto) {
                    validateNumericRange(origin, lineNumber, key, value, min, max);
                }
            }
            case FLOAT -> {
                float value;
                try {
                    value = Float.parseFloat(defaultText);
                } catch (NumberFormatException invalid) {
                    throw error(origin, lineNumber, key + ": invalid float default '" + defaultText + "'");
                }
                if (!Float.isFinite(value)) {
                    throw error(origin, lineNumber, key + ": float default must be finite");
                }
                if (auto == null || value != auto.floatValue()) {
                    validateNumericRange(origin, lineNumber, key, value, min, max);
                }
            }
            default -> throw new IllegalStateException("Unsupported kind " + kind);
        }
    }

    private static void validateNumericRange(String origin, int lineNumber, String key,
            double value, Double min, Double max) {
        if (min != null && value < min) {
            throw error(origin, lineNumber, key + ": default " + value + " is below min " + min);
        }
        if (max != null && value > max) {
            throw error(origin, lineNumber, key + ": default " + value + " is above max " + max);
        }
    }

    private static IllegalArgumentException error(String origin, int lineNumber, String detail) {
        return new IllegalArgumentException(origin + ":" + lineNumber + ": " + detail);
    }

    private static final class Holder {
        static final ClientDefaults INSTANCE = load(ClientResources.manager(), RESOURCE);
    }
}
