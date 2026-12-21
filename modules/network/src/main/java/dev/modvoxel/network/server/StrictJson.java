package dev.modvoxel.network.server;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 服务端配置资源使用的严格 JSON 解析器。
 *
 * <p>仅接受标准 JSON 语法，拒绝重复键、前导零、缺少小数或指数数字、字符串控制字符、
 * 畸形转义、非有限数字以及根值后的尾随内容。解析结果使用本地集合表示，
 * 由调用方在构建不可变配置时完成字段类型与范围校验。</p>
 */
final class StrictJson {

    private StrictJson() {
    }

    static Object parse(String text) {
        return new Parser(Objects.requireNonNull(text, "text")).parseDocument();
    }

    private static final class Parser {
        private final String source;
        private int index;

        Parser(String source) {
            this.source = source;
        }

        Object parseDocument() {
            skipWhitespace();
            if (index >= source.length()) {
                throw error("expected a JSON value");
            }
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
                if (!peek('"')) {
                    throw error("expected a string field name");
                }
                String key = parseString();
                skipWhitespace();
                expect(':');
                Object value = parseValue();
                if (result.containsKey(key)) {
                    throw error("duplicate field '" + key + "'");
                }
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
                if (current == '\\') {
                    if (index >= source.length()) {
                        throw error("unterminated escape sequence");
                    }
                    char escaped = source.charAt(index++);
                    switch (escaped) {
                        case '"', '\\', '/' -> builder.append(escaped);
                        case 'b' -> builder.append('\b');
                        case 'f' -> builder.append('\f');
                        case 'n' -> builder.append('\n');
                        case 'r' -> builder.append('\r');
                        case 't' -> builder.append('\t');
                        case 'u' -> builder.append(parseUnicodeEscape());
                        default -> throw error("invalid escape '\\" + escaped + "'");
                    }
                } else {
                    if (current < 0x20) {
                        throw error("unescaped control character in string");
                    }
                    builder.append(current);
                }
            }
            throw error("unterminated string");
        }

        private char parseUnicodeEscape() {
            if (index + 4 > source.length()) {
                throw error("incomplete unicode escape");
            }
            int value = 0;
            for (int digit = 0; digit < 4; digit++) {
                int hex = Character.digit(source.charAt(index++), 16);
                if (hex < 0) {
                    throw error("invalid unicode escape");
                }
                value = (value << 4) | hex;
            }
            return (char) value;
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
            throw error("invalid boolean literal");
        }

        private Object parseNull() {
            if (source.startsWith("null", index)) {
                index += 4;
                return null;
            }
            throw error("invalid null literal");
        }

        private Object parseNumber() {
            int start = index;
            if (peek('-')) {
                index++;
            }
            if (index >= source.length()) {
                throw error("incomplete number");
            }
            char first = source.charAt(index);
            if (first == '0') {
                index++;
                if (index < source.length() && Character.isDigit(source.charAt(index))) {
                    throw error("leading zero in number");
                }
            } else if (first >= '1' && first <= '9') {
                index++;
                while (index < source.length() && Character.isDigit(source.charAt(index))) {
                    index++;
                }
            } else {
                throw error("expected a value");
            }
            boolean integer = true;
            if (peek('.')) {
                integer = false;
                index++;
                if (index >= source.length() || !Character.isDigit(source.charAt(index))) {
                    throw error("missing fraction digits");
                }
                while (index < source.length() && Character.isDigit(source.charAt(index))) {
                    index++;
                }
            }
            if (index < source.length()
                    && (source.charAt(index) == 'e' || source.charAt(index) == 'E')) {
                integer = false;
                index++;
                if (peek('+') || peek('-')) {
                    index++;
                }
                if (index >= source.length() || !Character.isDigit(source.charAt(index))) {
                    throw error("missing exponent digits");
                }
                while (index < source.length() && Character.isDigit(source.charAt(index))) {
                    index++;
                }
            }
            String token = source.substring(start, index);
            try {
                if (integer) {
                    return Long.parseLong(token);
                }
                double value = Double.parseDouble(token);
                if (!Double.isFinite(value)) {
                    throw error("number out of range");
                }
                return value;
            } catch (NumberFormatException invalid) {
                throw error("invalid number '" + token + "'");
            }
        }

        private void skipWhitespace() {
            while (index < source.length()) {
                char current = source.charAt(index);
                if (current != ' ' && current != '\t' && current != '\n' && current != '\r') {
                    return;
                }
                index++;
            }
        }

        private boolean peek(char expected) {
            return index < source.length() && source.charAt(index) == expected;
        }

        private void expect(char expected) {
            skipWhitespace();
            if (!peek(expected)) {
                throw error("expected '" + expected + "'");
            }
            index++;
        }

        private IllegalArgumentException error(String detail) {
            return new IllegalArgumentException("JSON error at offset " + index + ": " + detail);
        }
    }
}
