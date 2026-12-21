package dev.modvoxel.client.ui;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 依赖无关的严格 RFC 8259 JSON 解析器，供 UI 主题、默认设置、布局与字形资源共用。
 *
 * <p>解析对象、数组、字符串、数字、布尔值与 null；拒绝重复对象键、尾随内容、非法转义、
 * 未转义控制字符、非标准数字写法（前导加号、前导零、缺失整数位、NaN/Infinity）与非法字面量。
 * 所有错误信息均携带资源标识与字段路径。返回的 Map 保留源文件键顺序，数组返回不可变原始元素列表。</p>
 */
final class UiJson {

    private UiJson() {
    }

    /** 严格解析 {@code source}，语法与结构错误统一携带 {@code resourceId}。 */
    static Object parse(String resourceId, String source) {
        Objects.requireNonNull(resourceId, "resourceId");
        if (resourceId.isBlank()) {
            throw new IllegalArgumentException("JSON resource id must not be blank");
        }
        Objects.requireNonNull(source, "source");
        return new Parser(resourceId, source).parseDocument();
    }

    /** 将解析结果转换为字段顺序稳定的字符串键 Map；非对象快速失败。 */
    static Map<String, Object> object(String resourceId, Object value, String path) {
        if (!(value instanceof Map<?, ?> raw)) {
            throw error(resourceId, path, "must be an object");
        }
        Map<String, Object> result = new LinkedHashMap<>();
        for (Map.Entry<?, ?> entry : raw.entrySet()) {
            if (!(entry.getKey() instanceof String key)) {
                throw error(resourceId, path, "keys must be strings");
            }
            result.put(key, entry.getValue());
        }
        return result;
    }

    /** 解析字符串键对象并拒绝未知字段。 */
    static Map<String, Object> objectWithKnownKeys(
            String resourceId, Map<String, Object> root, String key, String section, String[] allowed) {
        if (!root.containsKey(key)) {
            throw error(resourceId, section, "Missing required section '" + key + "'");
        }
        Map<String, Object> values = object(resourceId, root.get(key), section);
        validateKeys(resourceId, values, section, allowed);
        return values;
    }

    /** 可选对象字段；仅缺失返回空 Map；显式 null 或非对象快速失败；仍校验已知字段。 */
    static Map<String, Object> optionalObject(
            String resourceId, Map<String, Object> root, String key, String section, String[] allowed) {
        if (!root.containsKey(key)) {
            return Map.of();
        }
        Map<String, Object> values = object(resourceId, root.get(key), section);
        validateKeys(resourceId, values, section, allowed);
        return values;
    }

    static void validateKeys(
            String resourceId, Map<String, Object> values, String section, String[] allowed) {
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
                throw error(resourceId, path, "Unknown UI resource token");
            }
        }
    }

    /** 构造统一格式的资源错误：{@code resourceId: field.path: message}。 */
    static IllegalArgumentException error(String resourceId, String path, String message) {
        Objects.requireNonNull(resourceId, "resourceId");
        Objects.requireNonNull(message, "message");
        String label = path == null || path.isBlank() ? "$" : (path.startsWith("$") ? path : "$." + path);
        return new IllegalArgumentException(resourceId + ": " + label + ": " + message);
    }

    private static final class Parser {
        private final String resourceId;
        private final String source;
        private final List<String> path = new ArrayList<>();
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
                if (result.containsKey(key)) {
                    throw errorAt(childPath(key), "Duplicate object key '" + key + "'");
                }
                skipWhitespace();
                expect(':');
                path.add(childSegment(key));
                try {
                    result.put(key, parseValue());
                } finally {
                    path.remove(path.size() - 1);
                }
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
                return List.copyOf(result);
            }
            while (true) {
                int element = result.size();
                path.add("[" + element + "]");
                try {
                    result.add(parseValue());
                } finally {
                    path.remove(path.size() - 1);
                }
                skipWhitespace();
                if (peek(',')) {
                    index++;
                    continue;
                }
                expect(']');
                return java.util.Collections.unmodifiableList(new ArrayList<>(result));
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
                            for (int offset = 0; offset < 4; offset++) {
                                if (!isHexDigit(source.charAt(index + offset))) {
                                    throw error("Invalid unicode escape");
                                }
                            }
                            builder.append((char) Integer.parseInt(source.substring(index, index + 4), 16));
                            index += 4;
                        }
                        default -> throw error("Invalid escape \\" + escape);
                    }
                } else if (c < 0x20) {
                    throw error(String.format("Unescaped control character U+%04X in string", (int) c));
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
            if (index >= source.length()) {
                throw error("Invalid number");
            }
            char first = source.charAt(index);
            if (first == '0') {
                index++;
                if (index < source.length() && isDigit(source.charAt(index))) {
                    throw error("Leading zero in number");
                }
            } else if (first >= '1' && first <= '9') {
                index++;
                while (index < source.length() && isDigit(source.charAt(index))) {
                    index++;
                }
            } else {
                throw error("Invalid number");
            }
            boolean decimal = false;
            if (index < source.length() && source.charAt(index) == '.') {
                decimal = true;
                index++;
                if (index >= source.length() || !isDigit(source.charAt(index))) {
                    throw error("Expected digits after decimal point");
                }
                while (index < source.length() && isDigit(source.charAt(index))) {
                    index++;
                }
            }
            if (index < source.length() && (source.charAt(index) == 'e' || source.charAt(index) == 'E')) {
                decimal = true;
                index++;
                if (index < source.length() && (source.charAt(index) == '+' || source.charAt(index) == '-')) {
                    index++;
                }
                if (index >= source.length() || !isDigit(source.charAt(index))) {
                    throw error("Expected digits in exponent");
                }
                while (index < source.length() && isDigit(source.charAt(index))) {
                    index++;
                }
            }
            String token = source.substring(start, index);
            if (decimal) {
                double value = Double.parseDouble(token);
                if (!Double.isFinite(value)) {
                    throw error("Number out of range");
                }
                return value;
            }
            try {
                return Long.parseLong(token);
            } catch (NumberFormatException overflow) {
                throw error("Number out of range");
            }
        }

        private void skipWhitespace() {
            while (index < source.length() && isJsonWhitespace(source.charAt(index))) {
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

        private String currentPath() {
            if (path.isEmpty()) {
                return "$";
            }
            StringBuilder builder = new StringBuilder("$");
            for (String segment : path) {
                builder.append(segment);
            }
            return builder.toString();
        }

        private String childPath(String key) {
            return currentPath() + childSegment(key);
        }

        private String childSegment(String key) {
            boolean simple = !key.isEmpty();
            for (int offset = 0; offset < key.length() && simple; offset++) {
                char c = key.charAt(offset);
                if (!(c == '_' || c == '$' || c == '-' || c >= '0' && c <= '9'
                        || c >= 'A' && c <= 'Z' || c >= 'a' && c <= 'z')) {
                    simple = false;
                }
            }
            if (simple) {
                return "." + key;
            }
            return "['" + key.replace("\\", "\\\\").replace("'", "\\'") + "']";
        }

        private IllegalArgumentException error(String message) {
            return errorAt(currentPath(), message);
        }

        private IllegalArgumentException errorAt(String pathText, String message) {
            return UiJson.error(resourceId, pathText,
                    "JSON error at offset " + index + ": " + message);
        }

        private static boolean isDigit(char c) {
            return c >= '0' && c <= '9';
        }

        private static boolean isHexDigit(char c) {
            return c >= '0' && c <= '9' || c >= 'a' && c <= 'f' || c >= 'A' && c <= 'F';
        }

        private static boolean isJsonWhitespace(char c) {
            return c == ' ' || c == '\t' || c == '\n' || c == '\r';
        }
    }
}
