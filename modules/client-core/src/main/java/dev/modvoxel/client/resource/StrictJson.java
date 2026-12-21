package dev.modvoxel.client.resource;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 严格 JSON 资源解析器：拒绝重复键、尾随内容、非规范数字、非法转义以及未加引号的字段。
 *
 * <p>所有视觉、环境和图标资源都通过本类读取一次并构建不可变配置。读取失败保留资源标识与
 * 字段路径，便于直接定位资源中的错误。</p>
 */
public final class StrictJson {

    private StrictJson() {
    }

    /** 读取核心 UTF-8 JSON 资源并解析根值。 */
    public static JsonValue load(String resourceId) {
        Objects.requireNonNull(resourceId, "resourceId");
        return parse(resourceId, ClientResources.readUtf8(resourceId));
    }

    /** 解析已读取的 JSON 文本并返回带资源路径的不可变值视图。 */
    public static JsonValue parse(String resourceId, String source) {
        Objects.requireNonNull(resourceId, "resourceId");
        Objects.requireNonNull(source, "source");
        String text = source.startsWith("\uFEFF") ? source.substring(1) : source;
        Object root = new Parser(resourceId, text).parseDocument();
        return new JsonValue(resourceId, "$", root);
    }

    /** JSON 值的严格只读视图。 */
    public static final class JsonValue {
        private final String resourceId;
        private final String path;
        private final Object raw;

        private JsonValue(String resourceId, String path, Object raw) {
            this.resourceId = resourceId;
            this.path = path;
            this.raw = raw;
        }

        public String resourceId() {
            return resourceId;
        }

        public String path() {
            return path;
        }

        public boolean isObject() {
            return raw instanceof Map<?, ?>;
        }

        public boolean isArray() {
            return raw instanceof List<?>;
        }

        /** 返回对象字段的只读映射；非对象时快速失败。 */
        @SuppressWarnings("unchecked")
        public Map<String, JsonValue> object() {
            if (!(raw instanceof Map<?, ?> map)) {
                throw error("expected object");
            }
            Map<String, JsonValue> result = new LinkedHashMap<>();
            for (Map.Entry<String, Object> entry : ((Map<String, Object>) map).entrySet()) {
                result.put(entry.getKey(),
                        new JsonValue(resourceId, path + "." + entry.getKey(), entry.getValue()));
            }
            return Collections.unmodifiableMap(result);
        }

        /** 返回数组元素的只读列表；非数组时快速失败。 */
        @SuppressWarnings("unchecked")
        public List<JsonValue> array() {
            if (!(raw instanceof List<?> list)) {
                throw error("expected array");
            }
            List<JsonValue> result = new ArrayList<>(list.size());
            for (int index = 0; index < list.size(); index++) {
                result.add(new JsonValue(resourceId, path + "[" + index + "]", ((List<Object>) list).get(index)));
            }
            return Collections.unmodifiableList(result);
        }

        /** 返回必填字段；字段缺失时快速失败并报告资源路径。 */
        public JsonValue field(String key) {
            Objects.requireNonNull(key, "key");
            Map<String, JsonValue> values = object();
            JsonValue value = values.get(key);
            if (value == null) {
                throw error("missing field '" + key + "'");
            }
            return value;
        }

        /** 校验对象仅包含给定字段，拒绝任何未知字段。 */
        public JsonValue requireOnly(String... allowedKeys) {
            Map<String, JsonValue> values = object();
            for (String key : values.keySet()) {
                boolean allowed = false;
                for (String candidate : allowedKeys) {
                    if (candidate.equals(key)) {
                        allowed = true;
                        break;
                    }
                }
                if (!allowed) {
                    throw error("unknown field '" + key + "'");
                }
            }
            return this;
        }

        public String string() {
            if (!(raw instanceof String value)) {
                throw error("expected string");
            }
            return value;
        }

        public boolean bool() {
            if (!(raw instanceof Boolean value)) {
                throw error("expected boolean");
            }
            return value;
        }

        public int integer() {
            if (!(raw instanceof Long value) || value < Integer.MIN_VALUE || value > Integer.MAX_VALUE) {
                throw error("expected 32-bit integer");
            }
            return value.intValue();
        }

        public long longValue() {
            if (!(raw instanceof Long value)) {
                throw error("expected integer");
            }
            return value;
        }

        public float decimal() {
            if (!(raw instanceof Number number)) {
                throw error("expected number");
            }
            float value = number.floatValue();
            if (!Float.isFinite(value)) {
                throw error("expected finite number");
            }
            return value;
        }

        /** 解析 {@code #RRGGBB} 形式的 24 位颜色。 */
        public int color() {
            String value = string();
            if (value.length() != 7 || value.charAt(0) != '#') {
                throw error("expected colour in #RRGGBB form");
            }
            for (int index = 1; index < value.length(); index++) {
                char digit = value.charAt(index);
                boolean hex = digit >= '0' && digit <= '9'
                        || digit >= 'a' && digit <= 'f'
                        || digit >= 'A' && digit <= 'F';
                if (!hex) {
                    throw error("expected colour in #RRGGBB form");
                }
            }
            return Integer.parseInt(value.substring(1), 16);
        }

        private IllegalStateException error(String message) {
            return new IllegalStateException(
                    "Invalid resource '" + resourceId + "' at " + path + ": " + message);
        }
    }

    private static final class Parser {
        private final String resourceId;
        private final String source;
        private int index;

        Parser(String resourceId, String source) {
            this.resourceId = resourceId;
            this.source = source;
        }

        Object parseDocument() {
            skipWhitespace();
            Object value = parseValue();
            skipWhitespace();
            if (index != source.length()) {
                throw error("unexpected trailing content");
            }
            return value;
        }

        private Object parseValue() {
            skipWhitespace();
            if (index >= source.length()) {
                throw error("unexpected end of input");
            }
            char current = source.charAt(index);
            return switch (current) {
                case '{' -> parseObject();
                case '[' -> parseArray();
                case '"' -> parseString();
                case 't' -> parseLiteral("true", Boolean.TRUE);
                case 'f' -> parseLiteral("false", Boolean.FALSE);
                case 'n' -> parseLiteral("null", null);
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
                if (!peek('"')) {
                    throw error("expected string field name");
                }
                String key = parseString();
                if (result.containsKey(key)) {
                    throw error("duplicate field '" + key + "'");
                }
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
                char current = source.charAt(index++);
                if (current == '"') {
                    return builder.toString();
                }
                if (current < 0x20) {
                    throw error("unescaped control character in string");
                }
                if (current != '\\') {
                    builder.append(current);
                    continue;
                }
                if (index >= source.length()) {
                    throw error("unterminated escape sequence");
                }
                char escape = source.charAt(index++);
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
                        if (index + 4 > source.length()) {
                            throw error("incomplete unicode escape");
                        }
                        int codeUnit = 0;
                        for (int digit = 0; digit < 4; digit++) {
                            int value = Character.digit(source.charAt(index++), 16);
                            if (value < 0) {
                                throw error("invalid unicode escape");
                            }
                            codeUnit = (codeUnit << 4) | value;
                        }
                        builder.append((char) codeUnit);
                    }
                    default -> throw error("invalid escape sequence '\\" + escape + "'");
                }
            }
            throw error("unterminated string");
        }

        private Object parseLiteral(String literal, Object value) {
            if (!source.startsWith(literal, index)) {
                throw error("invalid literal");
            }
            index += literal.length();
            return value;
        }

        private Object parseNumber() {
            int start = index;
            if (peek('-')) {
                index++;
            }
            if (index >= source.length()) {
                throw error("incomplete number");
            }
            char leading = source.charAt(index);
            if (leading == '0') {
                index++;
                if (index < source.length() && isDigit(source.charAt(index))) {
                    throw error("leading zero in number");
                }
            } else if (leading >= '1' && leading <= '9') {
                index++;
                while (index < source.length() && isDigit(source.charAt(index))) {
                    index++;
                }
            } else {
                throw error("expected value");
            }
            boolean fractional = false;
            if (peek('.')) {
                fractional = true;
                index++;
                if (index >= source.length() || !isDigit(source.charAt(index))) {
                    throw error("missing fraction digits");
                }
                while (index < source.length() && isDigit(source.charAt(index))) {
                    index++;
                }
            }
            if (peek('e') || peek('E')) {
                fractional = true;
                index++;
                if (peek('+') || peek('-')) {
                    index++;
                }
                if (index >= source.length() || !isDigit(source.charAt(index))) {
                    throw error("missing exponent digits");
                }
                while (index < source.length() && isDigit(source.charAt(index))) {
                    index++;
                }
            }
            String token = source.substring(start, index);
            try {
                if (!fractional) {
                    return Long.parseLong(token);
                }
                double value = Double.parseDouble(token);
                if (!Double.isFinite(value)) {
                    throw error("non-finite number");
                }
                return value;
            } catch (NumberFormatException invalid) {
                throw error("invalid number '" + token + "'");
            }
        }

        private void skipWhitespace() {
            while (index < source.length()) {
                char current = source.charAt(index);
                if (current == ' ' || current == '\t' || current == '\n' || current == '\r') {
                    index++;
                } else {
                    return;
                }
            }
        }

        private boolean peek(char expected) {
            return index < source.length() && source.charAt(index) == expected;
        }

        private void expect(char expected) {
            if (!peek(expected)) {
                throw error("expected '" + expected + "'");
            }
            index++;
        }

        private static boolean isDigit(char value) {
            return value >= '0' && value <= '9';
        }

        private IllegalStateException error(String message) {
            return new IllegalStateException(
                    "Invalid resource '" + resourceId + "' at offset " + index + ": " + message);
        }
    }
}
