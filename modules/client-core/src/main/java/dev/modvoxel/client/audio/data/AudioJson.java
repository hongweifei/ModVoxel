package dev.modvoxel.client.audio.data;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.resource.ResourceException;
import dev.modvoxel.client.resource.ClientResources;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 音频资源使用的严格 JSON 解析器与字段校验助手。
 *
 * <p>只接受 RFC 8259 JSON 语法：拒绝注释、尾随逗号、非有限数值、重复对象键、非法转义、
 * 文本尾部多余内容和过深嵌套。缺失或损坏资源通过 {@link ClientResources} 与解析器统一抛出
 * {@link ResourceException}；默认值和路径均由资源提供，缺失时快速失败。调用方必须对每个对象
 * 显式声明白名单字段并读取全部必填字段。</p>
 */
public final class AudioJson {

    private static final int MAX_DEPTH = 128;
    private static final String SOURCE = "client-core audio resource";

    private AudioJson() {
    }

    /** 解析后的 JSON 值。 */
    public sealed interface Value permits Obj, Arr, Str, Num, Bool, Nul {
    }

    /** JSON 对象，保留字段插入顺序。 */
    public record Obj(Map<String, Value> fields) implements Value {
        public Obj {
            fields = Collections.unmodifiableMap(new LinkedHashMap<>(fields));
        }
    }

    /** JSON 数组。 */
    public record Arr(List<Value> items) implements Value {
        public Arr {
            items = List.copyOf(items);
        }
    }

    /** JSON 字符串。 */
    public record Str(String value) implements Value {
    }

    /** JSON 数值。 */
    public record Num(double value) implements Value {
    }

    /** JSON 布尔值。 */
    public record Bool(boolean value) implements Value {
    }

    /** JSON null。 */
    public record Nul() implements Value {
    }

    /** 从核心资源读取并严格解析 JSON；资源缺失或非法立即抛出 {@link ResourceException}。 */
    public static Value read(String resourceId) {
        return parse(resourceId, ClientResources.readUtf8(resourceId));
    }

    /** 严格解析给定文本；解析错误立即抛出携带资源标识与位置的 {@link ResourceException}。 */
    public static Value parse(String resourceId, String text) {
        if (text == null) {
            throw failure(resourceId, "JSON text is null");
        }
        Parser parser = new Parser(resourceId, text.startsWith("\uFEFF") ? text.substring(1) : text);
        Value value = parser.parseDocument();
        return value;
    }

    /** 将已解析的根值限制为对象。 */
    public static Obj rootObject(Value value, String resourceId) {
        if (value instanceof Obj object) {
            return object;
        }
        throw failure(resourceId, "root value must be an object");
    }

    /** 断言对象仅包含白名单字段，否则以未知字段快速失败。 */
    public static void allowOnly(Obj object, String path, String resourceId, String... allowed) {
        Set<String> names = Set.of(allowed);
        for (String field : object.fields().keySet()) {
            if (!names.contains(field)) {
                throw failure(resourceId, path + ": unknown field '" + field + "'");
            }
        }
    }

    /** 读取必填对象字段。 */
    public static Obj objectField(Obj object, String field, String path, String resourceId) {
        Value value = requireField(object, field, path, resourceId);
        if (value instanceof Obj child) {
            return child;
        }
        throw failure(resourceId, childPath(path, field) + ": expected an object");
    }

    /** 读取必填数组字段。 */
    public static Arr arrayField(Obj object, String field, String path, String resourceId) {
        Value value = requireField(object, field, path, resourceId);
        if (value instanceof Arr child) {
            return child;
        }
        throw failure(resourceId, childPath(path, field) + ": expected an array");
    }

    /** 读取必填字符串字段。 */
    public static String stringField(Obj object, String field, String path, String resourceId) {
        Value value = requireField(object, field, path, resourceId);
        if (value instanceof Str child) {
            return child.value();
        }
        throw failure(resourceId, childPath(path, field) + ": expected a string");
    }

    /** 读取必填非空字符串字段。 */
    public static String nonEmptyStringField(Obj object, String field, String path, String resourceId) {
        String text = stringField(object, field, path, resourceId);
        if (text.isEmpty()) {
            throw failure(resourceId, childPath(path, field) + ": must not be empty");
        }
        return text;
    }

    /** 读取必填数值字段。 */
    public static double numberField(Obj object, String field, String path, String resourceId) {
        Value value = requireField(object, field, path, resourceId);
        if (value instanceof Num child) {
            return child.value();
        }
        throw failure(resourceId, childPath(path, field) + ": expected a number");
    }

    /** 读取必填数值并验证为整数。 */
    public static int intField(Obj object, String field, String path, String resourceId) {
        double value = numberField(object, field, path, resourceId);
        if (value != Math.rint(value) || value < Integer.MIN_VALUE || value > Integer.MAX_VALUE) {
            throw failure(resourceId, childPath(path, field) + ": expected a 32-bit integer");
        }
        return (int) value;
    }

    /** 读取必填布尔字段。 */
    public static boolean booleanField(Obj object, String field, String path, String resourceId) {
        Value value = requireField(object, field, path, resourceId);
        if (value instanceof Bool child) {
            return child.value();
        }
        throw failure(resourceId, childPath(path, field) + ": expected a boolean");
    }

    /** 判断对象是否包含指定字段。 */
    public static boolean hasField(Obj object, String field) {
        return object.fields().containsKey(field);
    }

    /** 读取必填字符串数组；空数组允许由调用方进一步验证。 */
    public static List<String> stringList(Obj object, String field, String path, String resourceId) {
        Arr array = arrayField(object, field, path, resourceId);
        List<String> values = new ArrayList<>(array.items().size());
        for (int index = 0; index < array.items().size(); index++) {
            Value item = array.items().get(index);
            if (!(item instanceof Str text) || text.value().isEmpty()) {
                throw failure(resourceId,
                        childPath(path, field) + "[" + index + "]: expected a non-empty string");
            }
            values.add(text.value());
        }
        return List.copyOf(values);
    }

    /** 读取必填整数数组。 */
    public static int[] intArray(Arr array, String path, String resourceId) {
        int[] values = new int[array.items().size()];
        for (int index = 0; index < values.length; index++) {
            Value item = array.items().get(index);
            if (!(item instanceof Num number) || number.value() != Math.rint(number.value())
                    || number.value() < Integer.MIN_VALUE || number.value() > Integer.MAX_VALUE) {
                throw failure(resourceId, path + "[" + index + "]: expected a 32-bit integer");
            }
            values[index] = (int) number.value();
        }
        return values;
    }

    /** 读取必填有限数值数组。 */
    public static double[] doubleArray(Arr array, String path, String resourceId) {
        double[] values = new double[array.items().size()];
        for (int index = 0; index < values.length; index++) {
            Value item = array.items().get(index);
            if (!(item instanceof Num number)) {
                throw failure(resourceId, path + "[" + index + "]: expected a number");
            }
            values[index] = number.value();
        }
        return values;
    }

    /** 验证数值位于闭区间，否则快速失败。 */
    public static double bounded(double value, double min, double max, String resourceId, String path) {
        if (!Double.isFinite(value) || value < min || value > max) {
            throw failure(resourceId, path + ": expected a number in [" + min + ", " + max + "], got " + value);
        }
        return value;
    }

    /** 验证数值严格大于零。 */
    public static double positive(double value, String resourceId, String path) {
        if (!Double.isFinite(value) || value <= 0.0) {
            throw failure(resourceId, path + ": expected a finite positive number, got " + value);
        }
        return value;
    }

    /** 验证名称属于给定枚举值列表。 */
    public static String enumValue(String value, List<String> allowed, String resourceId, String path) {
        if (!allowed.contains(value)) {
            throw failure(resourceId, path + ": expected one of " + allowed + ", got '" + value + "'");
        }
        return value;
    }

    /** 解析资源位置并验证引用；非法位置以资源异常失败。 */
    public static ResourceLocation location(String value, String resourceId, String path) {
        try {
            return ResourceLocation.parse(value);
        } catch (IllegalArgumentException invalid) {
            throw failure(resourceId, path + ": invalid resource location '" + value + "' ("
                    + invalid.getMessage() + ")");
        }
    }

    /** 为解析或模型校验失败构造统一资源异常。 */
    public static ResourceException failure(String resourceId, String detail) {
        try {
            return new ResourceException(ResourceLocation.parse(resourceId), SOURCE, detail);
        } catch (IllegalArgumentException invalidLocation) {
            return new ResourceException(resourceId, SOURCE, detail, invalidLocation);
        }
    }

    private static Value requireField(Obj object, String field, String path, String resourceId) {
        Value value = object.fields().get(field);
        if (value == null) {
            throw failure(resourceId, childPath(path, field) + ": missing required field '" + field + "'");
        }
        return value;
    }

    private static String childPath(String path, String field) {
        return path.isEmpty() ? field : path + "." + field;
    }

    private static final class Parser {
        private final String resourceId;
        private final String text;
        private int index;

        Parser(String resourceId, String text) {
            this.resourceId = resourceId;
            this.text = text;
        }

        Value parseDocument() {
            skipWhitespace();
            Value value = parseValue(0);
            skipWhitespace();
            if (index != text.length()) {
                throw error("unexpected trailing content");
            }
            return value;
        }

        private Value parseValue(int depth) {
            if (depth > MAX_DEPTH) {
                throw error("JSON nesting exceeds " + MAX_DEPTH + " levels");
            }
            if (index >= text.length()) {
                throw error("unexpected end of JSON");
            }
            char ch = text.charAt(index);
            return switch (ch) {
                case '{' -> parseObject(depth + 1);
                case '[' -> parseArray(depth + 1);
                case '"' -> new Str(parseString());
                case 't' -> parseLiteral("true", new Bool(true));
                case 'f' -> parseLiteral("false", new Bool(false));
                case 'n' -> parseLiteral("null", new Nul());
                default -> {
                    if (ch == '-' || (ch >= '0' && ch <= '9')) {
                        yield new Num(parseNumber());
                    }
                    throw error("unexpected character '" + ch + "'");
                }
            };
        }

        private Obj parseObject(int depth) {
            index++;
            skipWhitespace();
            Map<String, Value> fields = new LinkedHashMap<>();
            if (peek('}')) {
                index++;
                return new Obj(fields);
            }
            while (true) {
                if (!peek('"')) {
                    throw error("expected object key string");
                }
                String key = parseString();
                skipWhitespace();
                expect(':');
                skipWhitespace();
                Value value = parseValue(depth);
                if (fields.putIfAbsent(key, value) != null) {
                    throw error("duplicate object key '" + key + "'");
                }
                skipWhitespace();
                if (peek('}')) {
                    index++;
                    return new Obj(fields);
                }
                expect(',');
                skipWhitespace();
            }
        }

        private Arr parseArray(int depth) {
            index++;
            skipWhitespace();
            List<Value> items = new ArrayList<>();
            if (peek(']')) {
                index++;
                return new Arr(items);
            }
            while (true) {
                items.add(parseValue(depth));
                skipWhitespace();
                if (peek(']')) {
                    index++;
                    return new Arr(items);
                }
                expect(',');
                skipWhitespace();
            }
        }

        private String parseString() {
            expect('"');
            StringBuilder builder = new StringBuilder();
            while (index < text.length()) {
                char ch = text.charAt(index++);
                if (ch == '"') {
                    return builder.toString();
                }
                if (ch < 0x20) {
                    throw error("unescaped control character in string");
                }
                if (ch != '\\') {
                    builder.append(ch);
                    continue;
                }
                if (index >= text.length()) {
                    throw error("unfinished string escape");
                }
                char escape = text.charAt(index++);
                switch (escape) {
                    case '"' -> builder.append('"');
                    case '\\' -> builder.append('\\');
                    case '/' -> builder.append('/');
                    case 'b' -> builder.append('\b');
                    case 'f' -> builder.append('\f');
                    case 'n' -> builder.append('\n');
                    case 'r' -> builder.append('\r');
                    case 't' -> builder.append('\t');
                    case 'u' -> {
                        if (index + 4 > text.length()) {
                            throw error("incomplete unicode escape");
                        }
                        int codePoint = 0;
                        for (int offset = 0; offset < 4; offset++) {
                            char digit = text.charAt(index + offset);
                            int numeric = Character.digit(digit, 16);
                            if (numeric < 0) {
                                throw error("invalid unicode escape");
                            }
                            codePoint = (codePoint << 4) | numeric;
                        }
                        index += 4;
                        builder.append((char) codePoint);
                    }
                    default -> throw error("invalid escape '\\" + escape + "'");
                }
            }
            throw error("unterminated string");
        }

        private double parseNumber() {
            int start = index;
            if (peek('-')) {
                index++;
            }
            if (index >= text.length()) {
                throw error("incomplete number");
            }
            if (text.charAt(index) == '0') {
                index++;
                if (index < text.length() && isDigit(text.charAt(index))) {
                    throw error("leading zero in number");
                }
            } else if (isDigit(text.charAt(index))) {
                while (index < text.length() && isDigit(text.charAt(index))) {
                    index++;
                }
            } else {
                throw error("invalid number");
            }
            if (peek('.')) {
                index++;
                if (index >= text.length() || !isDigit(text.charAt(index))) {
                    throw error("missing digits after decimal point");
                }
                while (index < text.length() && isDigit(text.charAt(index))) {
                    index++;
                }
            }
            if (peek('e') || peek('E')) {
                index++;
                if (peek('+') || peek('-')) {
                    index++;
                }
                if (index >= text.length() || !isDigit(text.charAt(index))) {
                    throw error("missing exponent digits");
                }
                while (index < text.length() && isDigit(text.charAt(index))) {
                    index++;
                }
            }
            double value;
            try {
                value = Double.parseDouble(text.substring(start, index));
            } catch (NumberFormatException invalid) {
                throw error("number is out of range");
            }
            if (!Double.isFinite(value)) {
                throw error("number must be finite");
            }
            return value;
        }

        private Value parseLiteral(String literal, Value value) {
            if (!text.startsWith(literal, index)) {
                throw error("invalid literal");
            }
            index += literal.length();
            return value;
        }

        private void skipWhitespace() {
            while (index < text.length()) {
                char ch = text.charAt(index);
                if (ch == ' ' || ch == '\t' || ch == '\r' || ch == '\n') {
                    index++;
                } else {
                    break;
                }
            }
        }

        private boolean peek(char expected) {
            return index < text.length() && text.charAt(index) == expected;
        }

        private void expect(char expected) {
            if (!peek(expected)) {
                throw error("expected '" + expected + "'");
            }
            index++;
        }

        private boolean isDigit(char ch) {
            return ch >= '0' && ch <= '9';
        }

        private ResourceException error(String detail) {
            int line = 1;
            int column = 1;
            for (int position = 0; position < index && position < text.length(); position++) {
                if (text.charAt(position) == '\n') {
                    line++;
                    column = 1;
                } else {
                    column++;
                }
            }
            return failure(resourceId, "invalid JSON at line " + line + ", column " + column + ": " + detail);
        }
    }
}
