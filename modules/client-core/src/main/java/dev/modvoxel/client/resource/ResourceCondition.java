package dev.modvoxel.client.resource;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.Predicate;

/**
 * 由 JSON 对象构造的严格路径条件。
 *
 * <p>支持令牌集合、路径片段判断、{@code all}/{@code any}/{@code not} 组合以及调用方声明的命名谓词。
 * 每个条件对象必须恰好声明一个操作符，未知操作符或非法类型快速失败。</p>
 */
public final class ResourceCondition {

    private final Node root;

    private ResourceCondition(Node root) {
        this.root = root;
    }

    /** 解析条件对象；{@code namedPredicates} 列出该资源允许使用的命名布尔谓词。 */
    public static ResourceCondition parse(
            StrictJson.JsonValue value,
            Set<String> namedPredicates) {
        Objects.requireNonNull(value, "value");
        Objects.requireNonNull(namedPredicates, "namedPredicates");
        return new ResourceCondition(parseNode(value, Set.copyOf(namedPredicates)));
    }

    /** 使用路径、令牌集合和命名谓词求值。 */
    public boolean matches(
            String path,
            Set<String> tokens,
            Predicate<String> namedPredicate) {
        Objects.requireNonNull(path, "path");
        Objects.requireNonNull(tokens, "tokens");
        Objects.requireNonNull(namedPredicate, "namedPredicate");
        return root.test(path, tokens, namedPredicate);
    }

    private static Node parseNode(StrictJson.JsonValue value, Set<String> namedPredicates) {
        var fields = value.object();
        if (fields.size() != 1) {
            throw error(value, "condition object must contain exactly one operator");
        }
        var entry = fields.entrySet().iterator().next();
        String operator = entry.getKey();
        StrictJson.JsonValue operand = entry.getValue();
        return switch (operator) {
            case "all" -> {
                List<Node> children = parseChildren(operand, namedPredicates, "all");
                yield (path, tokens, named) -> {
                    for (Node child : children) {
                        if (!child.test(path, tokens, named)) {
                            return false;
                        }
                    }
                    return true;
                };
            }
            case "any" -> {
                List<Node> children = parseChildren(operand, namedPredicates, "any");
                yield (path, tokens, named) -> {
                    for (Node child : children) {
                        if (child.test(path, tokens, named)) {
                            return true;
                        }
                    }
                    return false;
                };
            }
            case "not" -> {
                Node child = parseNode(operand, namedPredicates);
                yield (path, tokens, named) -> !child.test(path, tokens, named);
            }
            case "token" -> {
                String token = operand.string();
                yield (path, tokens, named) -> tokens.contains(token);
            }
            case "tokens" -> {
                List<String> allowed = parseStrings(operand, "tokens");
                yield (path, tokens, named) -> {
                    for (String token : allowed) {
                        if (tokens.contains(token)) {
                            return true;
                        }
                    }
                    return false;
                };
            }
            case "allTokens" -> {
                List<String> required = parseStrings(operand, "allTokens");
                yield (path, tokens, named) -> tokens.containsAll(required);
            }
            case "pathContains" -> {
                String fragment = operand.string();
                yield (path, tokens, named) -> path.contains(fragment);
            }
            case "pathContainsAny" -> {
                List<String> fragments = parseStrings(operand, "pathContainsAny");
                yield (path, tokens, named) -> {
                    for (String fragment : fragments) {
                        if (path.contains(fragment)) {
                            return true;
                        }
                    }
                    return false;
                };
            }
            case "pathEquals" -> {
                String expected = operand.string();
                yield (path, tokens, named) -> path.equals(expected);
            }
            case "pathStartsWith" -> {
                String prefix = operand.string();
                yield (path, tokens, named) -> path.startsWith(prefix);
            }
            case "pathEndsWith" -> {
                String suffix = operand.string();
                yield (path, tokens, named) -> path.endsWith(suffix);
            }
            default -> {
                if (!namedPredicates.contains(operator)) {
                    throw error(value, "unknown condition operator '" + operator + "'");
                }
                boolean expected = operand.bool();
                yield (path, tokens, named) -> named.test(operator) == expected;
            }
        };
    }

    private static List<Node> parseChildren(
            StrictJson.JsonValue value,
            Set<String> namedPredicates,
            String operator) {
        List<Node> children = new ArrayList<>();
        for (StrictJson.JsonValue child : value.array()) {
            children.add(parseNode(child, namedPredicates));
        }
        if (children.isEmpty()) {
            throw error(value, "'" + operator + "' must not be empty");
        }
        return List.copyOf(children);
    }

    private static List<String> parseStrings(StrictJson.JsonValue value, String operator) {
        List<String> result = new ArrayList<>();
        Set<String> unique = new LinkedHashSet<>();
        for (StrictJson.JsonValue child : value.array()) {
            String item = child.string();
            if (item.isEmpty()) {
                throw error(child, "'" + operator + "' entries must not be empty");
            }
            if (!unique.add(item)) {
                throw error(child, "'" + operator + "' contains duplicate entry '" + item + "'");
            }
            result.add(item);
        }
        if (result.isEmpty()) {
            throw error(value, "'" + operator + "' must not be empty");
        }
        return List.copyOf(result);
    }

    private static IllegalStateException error(StrictJson.JsonValue value, String detail) {
        return new IllegalStateException(
                "Invalid resource '" + value.resourceId() + "' at " + value.path() + ": " + detail);
    }

    @FunctionalInterface
    private interface Node {
        boolean test(String path, Set<String> tokens, Predicate<String> namedPredicate);
    }
}
