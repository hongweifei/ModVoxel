package dev.modvoxel.api.content;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 最小严格 JSON 解析器，支持重复字段拒绝、尾随内容拒绝与字段路径错误。
 */
final class StrictJsonReader {

    record NumberValue(String text) {
    }

    private final String origin;
    private final String text;
    private int index;
    private int line = 1;
    private int column = 1;

    private StrictJsonReader(String origin, String text) {
        this.origin = origin;
        this.text = text;
    }

    static Object parse(String text, String origin) {
        StrictJsonReader reader = new StrictJsonReader(origin, text);
        reader.skipWhitespace();
        Object value = reader.parseValue("/");
        reader.skipWhitespace();
        if (!reader.atEnd()) {
            throw reader.error("/", "trailing content after top-level value");
        }
        return value;
    }

    private Object parseValue(String path) {
        skipWhitespace();
        if (atEnd()) {
            throw error(path, "unexpected end of JSON input");
        }
        char current = peek();
        return switch (current) {
            case '{' -> parseObject(path);
            case '[' -> parseArray(path);
            case '"' -> parseString();
            case 't' -> parseLiteral("true", Boolean.TRUE, path);
            case 'f' -> parseLiteral("false", Boolean.FALSE, path);
            case 'n' -> parseLiteral("null", null, path);
            default -> {
                if (current == '-' || (current >= '0' && current <= '9')) {
                    yield parseNumber(path);
                }
                throw error(path, "unexpected character '" + current + "'");
            }
        };
    }

    private Map<String, Object> parseObject(String path) {
        expect('{');
        Map<String, Object> values = new LinkedHashMap<>();
        skipWhitespace();
        if (peekOrZero() == '}') {
            next();
            return values;
        }
        while (true) {
            skipWhitespace();
            if (peekOrZero() != '"') {
                throw error(path, "expected object field name string");
            }
            String name = parseString();
            String childPath = pointer(path, name);
            if (values.containsKey(name)) {
                throw error(childPath, "duplicate field '" + name + "'");
            }
            skipWhitespace();
            expect(':');
            Object value = parseValue(childPath);
            values.put(name, value);
            skipWhitespace();
            char separator = nextOrFail(path, "expected ',' or '}'");
            if (separator == ',') {
                skipWhitespace();
                if (peekOrZero() == '}') {
                    throw error(path, "trailing comma in object");
                }
                continue;
            }
            if (separator == '}') {
                return values;
            }
            throw error(path, "expected ',' or '}'");
        }
    }

    private List<Object> parseArray(String path) {
        expect('[');
        List<Object> values = new ArrayList<>();
        skipWhitespace();
        if (peekOrZero() == ']') {
            next();
            return values;
        }
        int index = 0;
        while (true) {
            values.add(parseValue(pointer(path, Integer.toString(index))));
            index++;
            skipWhitespace();
            char separator = nextOrFail(path, "expected ',' or ']'");
            if (separator == ',') {
                skipWhitespace();
                if (peekOrZero() == ']') {
                    throw error(path, "trailing comma in array");
                }
                continue;
            }
            if (separator == ']') {
                return values;
            }
            throw error(path, "expected ',' or ']'");
        }
    }

    private String parseString() {
        expect('"');
        StringBuilder builder = new StringBuilder();
        while (!atEnd()) {
            char current = next();
            if (current == '"') {
                return builder.toString();
            }
            if (current < 0x20) {
                throw error("/", "unescaped control character in string");
            }
            if (current != '\\') {
                builder.append(current);
                continue;
            }
            char escape = nextOrFail("/", "unterminated escape sequence");
            switch (escape) {
                case '"' -> builder.append('"');
                case '\\' -> builder.append('\\');
                case '/' -> builder.append('/');
                case 'b' -> builder.append('\b');
                case 'f' -> builder.append('\f');
                case 'n' -> builder.append('\n');
                case 'r' -> builder.append('\r');
                case 't' -> builder.append('\t');
                case 'u' -> builder.append(parseUnicodeEscape());
                default -> throw error("/", "invalid escape sequence '\\" + escape + "'");
            }
        }
        throw error("/", "unterminated string");
    }

    private char parseUnicodeEscape() {
        int value = 0;
        for (int count = 0; count < 4; count++) {
            if (atEnd()) {
                throw error("/", "unterminated unicode escape");
            }
            char hex = next();
            int digit = Character.digit(hex, 16);
            if (digit < 0) {
                throw error("/", "invalid unicode escape digit '" + hex + "'");
            }
            value = (value << 4) | digit;
        }
        return (char) value;
    }

    private NumberValue parseNumber(String path) {
        int start = index;
        if (peekOrZero() == '-') {
            next();
        }
        if (atEnd()) {
            throw error(path, "incomplete number");
        }
        char first = peek();
        if (first == '0') {
            next();
            if (!atEnd() && Character.isDigit(peek())) {
                throw error(path, "leading zero in number");
            }
        } else if (first >= '1' && first <= '9') {
            next();
            while (!atEnd() && Character.isDigit(peek())) {
                next();
            }
        } else {
            throw error(path, "invalid number");
        }
        if (!atEnd() && peek() == '.') {
            next();
            if (atEnd() || !Character.isDigit(peek())) {
                throw error(path, "expected digit after decimal point");
            }
            while (!atEnd() && Character.isDigit(peek())) {
                next();
            }
        }
        if (!atEnd() && (peek() == 'e' || peek() == 'E')) {
            next();
            if (!atEnd() && (peek() == '+' || peek() == '-')) {
                next();
            }
            if (atEnd() || !Character.isDigit(peek())) {
                throw error(path, "expected digit in exponent");
            }
            while (!atEnd() && Character.isDigit(peek())) {
                next();
            }
        }
        return new NumberValue(text.substring(start, index));
    }

    private Object parseLiteral(String literal, Object value, String path) {
        if (!text.startsWith(literal, index)) {
            throw error(path, "invalid literal");
        }
        for (int count = 0; count < literal.length(); count++) {
            next();
        }
        return value;
    }

    private void expect(char expected) {
        if (atEnd() || next() != expected) {
            throw error("/", "expected '" + expected + "'");
        }
    }

    private char nextOrFail(String path, String detail) {
        if (atEnd()) {
            throw error(path, detail);
        }
        return next();
    }

    private void skipWhitespace() {
        while (!atEnd()) {
            char current = peek();
            if (current == ' ' || current == '\t' || current == '\n' || current == '\r') {
                next();
            } else {
                return;
            }
        }
    }

    private boolean atEnd() {
        return index >= text.length();
    }

    private char peek() {
        return text.charAt(index);
    }

    private char peekOrZero() {
        return atEnd() ? '\0' : text.charAt(index);
    }

    private char next() {
        char current = text.charAt(index++);
        if (current == '\n') {
            line++;
            column = 1;
        } else {
            column++;
        }
        return current;
    }

    private IllegalStateException error(String path, String detail) {
        String shown = path == null || path.isEmpty() ? "/" : path;
        return new IllegalStateException(
                origin + ": " + shown + ": " + detail + " at line " + line + ", column " + column);
    }

    private static String pointer(String parent, String token) {
        String escaped = token.replace("~", "~0").replace("/", "~1");
        return parent + "/" + escaped;
    }
}
