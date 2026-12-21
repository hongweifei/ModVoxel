package dev.modvoxel.client.ui;

import dev.modvoxel.api.resource.ResourceManager;
import dev.modvoxel.client.resource.ClientResources;

import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * {@code modvoxel:ui/glyphs.json} 的严格解析结果：声明式字形命令与坐标系尺寸。
 *
 * <p>资源必须声明 {@code coordinateSize} 与全部 {@link UiGlyph} 标识符；每个字形包含非空
 * {@code commands} 数组。命令为 {@code [操作名, 数值参数...]}，支持 {@code rect}、{@code outline}、
 * {@code circle}、{@code ring}、{@code line} 与 {@code polygon}。缺失字形、未知字形、未知操作、
 * 参数数量或类型错误、非法几何尺寸、重复键与畸形 JSON 均在加载时快速失败；错误信息携带资源标识
 * 与字段路径。解析结果不可变并按枚举序缓存。</p>
 */
final class UiGlyphCatalog {

    static final String RESOURCE = "modvoxel:ui/glyphs.json";

    enum Op {
        RECT,
        OUTLINE,
        CIRCLE,
        RING,
        LINE,
        POLYGON
    }

    static final class Command {
        private final Op op;
        private final float[] args;

        Command(Op op, float[] args) {
            this.op = op;
            this.args = Objects.requireNonNull(args, "args").clone();
        }

        Op op() {
            return op;
        }

        int argCount() {
            return args.length;
        }

        float arg(int index) {
            return args[index];
        }

        float[] args() {
            return args;
        }
    }

    static final class Definition {
        private final Command[] commands;

        Definition(Command[] commands) {
            this.commands = Objects.requireNonNull(commands, "commands").clone();
        }

        int commandCount() {
            return commands.length;
        }

        Command command(int index) {
            return commands[index];
        }
    }

    private static final String[] ROOT_KEYS = {"coordinateSize", "glyphs"};
    private static final String[] GLYPH_KEYS = {"commands"};
    private static final String[] GLYPH_NAMES = glyphNames();

    private static final UiGlyphCatalog CORE = load(ClientResources.manager());

    private final float coordinateSize;
    private final Definition[] definitions;

    private UiGlyphCatalog(float coordinateSize, Definition[] definitions) {
        this.coordinateSize = coordinateSize;
        this.definitions = definitions.clone();
    }

    static UiGlyphCatalog data() {
        return CORE;
    }

    static UiGlyphCatalog load(ResourceManager resources) {
        Objects.requireNonNull(resources, "resources");
        return parse(RESOURCE, resources.readUtf8(RESOURCE));
    }

    static UiGlyphCatalog parse(String text) {
        return parse(RESOURCE, text);
    }

    static UiGlyphCatalog parse(String resourceId, String text) {
        Objects.requireNonNull(resourceId, "resourceId");
        Map<String, Object> root = UiJson.object(resourceId, UiJson.parse(resourceId, text), "$");
        UiJson.validateKeys(resourceId, root, "", ROOT_KEYS);
        float coordinateSize = requiredPositiveNumber(resourceId, root, "coordinateSize", "$");
        if (!root.containsKey("glyphs")) {
            throw UiJson.error(resourceId, "$.glyphs", "Missing required object field 'glyphs'");
        }
        Map<String, Object> glyphValues = UiJson.object(resourceId, root.get("glyphs"), "$.glyphs");
        UiJson.validateKeys(resourceId, glyphValues, "glyphs", GLYPH_NAMES);
        UiGlyph[] glyphs = UiGlyph.values();
        Definition[] definitions = new Definition[glyphs.length];
        for (UiGlyph glyph : glyphs) {
            String name = glyph.name();
            String path = "$.glyphs." + name;
            if (!glyphValues.containsKey(name)) {
                throw UiJson.error(resourceId, path, "Missing required glyph definition");
            }
            Map<String, Object> definition = UiJson.object(resourceId, glyphValues.get(name), path);
            UiJson.validateKeys(resourceId, definition, "glyphs." + name, GLYPH_KEYS);
            if (!definition.containsKey("commands")) {
                throw UiJson.error(resourceId, path + ".commands", "Missing required command list");
            }
            Object rawCommands = definition.get("commands");
            if (!(rawCommands instanceof List<?> commands) || commands.isEmpty()) {
                throw UiJson.error(resourceId, path + ".commands",
                        "must be a non-empty array of glyph commands");
            }
            Command[] parsed = new Command[commands.size()];
            for (int index = 0; index < commands.size(); index++) {
                parsed[index] = parseCommand(resourceId, path + ".commands[" + index + "]", commands.get(index));
            }
            definitions[glyph.ordinal()] = new Definition(parsed);
        }
        return new UiGlyphCatalog(coordinateSize, definitions);
    }

    private static Command parseCommand(String resourceId, String path, Object raw) {
        if (!(raw instanceof List<?> elements) || elements.isEmpty()) {
            throw UiJson.error(resourceId, path, "Glyph command must be a non-empty array");
        }
        if (!(elements.get(0) instanceof String opName)) {
            throw UiJson.error(resourceId, path, "Glyph command name must be a string");
        }
        Op op = switch (opName) {
            case "rect" -> Op.RECT;
            case "outline" -> Op.OUTLINE;
            case "circle" -> Op.CIRCLE;
            case "ring" -> Op.RING;
            case "line" -> Op.LINE;
            case "polygon" -> Op.POLYGON;
            default -> throw UiJson.error(resourceId, path, "Unknown glyph command '" + opName + "'");
        };
        int count = elements.size() - 1;
        int expected = switch (op) {
            case RECT -> 4;
            case OUTLINE, LINE -> 5;
            case CIRCLE -> 3;
            case RING -> count == 4 || count == 6 ? count : -1;
            case POLYGON -> count >= 6 && count % 2 == 0 ? count : -1;
        };
        if (expected < 0 || count != expected) {
            throw UiJson.error(resourceId, path, opName + " expects "
                    + switch (op) {
                        case RECT -> "4";
                        case OUTLINE, LINE -> "5";
                        case CIRCLE -> "3";
                        case RING -> "4 or 6";
                        case POLYGON -> "an even number of at least 6";
                    } + " numeric arguments, got " + count);
        }
        float[] args = new float[count];
        for (int index = 0; index < count; index++) {
            args[index] = numberArgument(resourceId, path + "[" + (index + 1) + "]", elements.get(index + 1));
        }
        validateGeometry(resourceId, path, op, args);
        return new Command(op, args);
    }

    private static float numberArgument(String resourceId, String path, Object raw) {
        if (!(raw instanceof Number number)) {
            throw UiJson.error(resourceId, path, "Expected a finite number");
        }
        double value = number.doubleValue();
        if (!Double.isFinite(value) || !Float.isFinite(number.floatValue())) {
            throw UiJson.error(resourceId, path, "Number is outside the supported finite float range");
        }
        return number.floatValue();
    }

    private static void validateGeometry(String resourceId, String path, Op op, float[] args) {
        switch (op) {
            case RECT -> requireBox(resourceId, path, args[0], args[1], args[2], args[3]);
            case OUTLINE -> {
                requireBox(resourceId, path, args[0], args[1], args[2], args[3]);
                requirePositive(resourceId, path, "thickness", args[4]);
            }
            case CIRCLE -> requirePositive(resourceId, path, "radius", args[2]);
            case RING -> {
                requirePositive(resourceId, path, "radius", args[2]);
                requirePositive(resourceId, path, "thickness", args[3]);
            }
            case LINE -> requirePositive(resourceId, path, "thickness", args[4]);
            case POLYGON -> {
                // 坐标已在 numberArgument 中完成有限性校验。
            }
        }
    }

    private static void requireBox(String resourceId, String path, float x0, float y0, float x1, float y1) {
        if (x1 <= x0 || y1 <= y0) {
            throw UiJson.error(resourceId, path, "Rectangle bounds must increase from top-left to bottom-right");
        }
    }

    private static void requirePositive(String resourceId, String path, String name, float value) {
        if (value <= 0.0f) {
            throw UiJson.error(resourceId, path, name + " must be positive");
        }
    }

    private static float requiredPositiveNumber(
            String resourceId, Map<String, Object> values, String key, String section) {
        String path = "$." + (section.equals("$") ? key : section + "." + key);
        Object raw = values.get(key);
        if (raw == null) {
            throw UiJson.error(resourceId, path, "Missing required numeric field");
        }
        float value = numberArgument(resourceId, path, raw);
        if (value <= 0.0f) {
            throw UiJson.error(resourceId, path, "Coordinate size must be positive");
        }
        return value;
    }

    private static String[] glyphNames() {
        UiGlyph[] glyphs = UiGlyph.values();
        String[] names = new String[glyphs.length];
        for (int index = 0; index < glyphs.length; index++) {
            names[index] = glyphs[index].name();
        }
        return names;
    }

    float coordinateSize() {
        return coordinateSize;
    }

    Definition definition(UiGlyph glyph) {
        Objects.requireNonNull(glyph, "glyph");
        return definitions[glyph.ordinal()];
    }
}
