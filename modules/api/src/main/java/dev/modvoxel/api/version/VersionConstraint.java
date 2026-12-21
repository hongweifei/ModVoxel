package dev.modvoxel.api.version;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * 模组依赖声明使用的不可变版本约束。
 *
 * <p>支持的语法：</p>
 * <ul>
 * <li>{@code *} 匹配每个版本。</li>
 * <li>{@code =1.2.3}、{@code >1.2.3}、{@code >=1.2.3}、{@code <1.2.3}、{@code <=1.2.3} 和裸露的 {@code 1.2.3}（相当于 {@code =1.2.3}）。</li>
 * <li>{@code ^1.2.3} 表示 {@code >=1.2.3 <2.0.0}；对于大调零，它缩小到下一个突破组件（{@code ^0.2.3} 是 {@code >=0.2.3 <0.3.0}）。</li>
 * <li>{@code ~1.2.3} 表示 {@code >=1.2.3 <1.3.0}。</li>
 * <li>多个子句可以用逗号或空格分隔，并用 AND 组合，例如 {@code >=1.0.0 <2.0.0}。</li>
 * </ul>
 */
public final class VersionConstraint {

    private enum Operator {
        EQUAL, GREATER, GREATER_OR_EQUAL, LESS, LESS_OR_EQUAL
    }

    private record Clause(Operator operator, SemanticVersion version) {
        boolean test(SemanticVersion candidate) {
            int compared = candidate.compareTo(version);
            return switch (operator) {
                case EQUAL -> compared == 0;
                case GREATER -> compared > 0;
                case GREATER_OR_EQUAL -> compared >= 0;
                case LESS -> compared < 0;
                case LESS_OR_EQUAL -> compared <= 0;
            };
        }
    }

    private static final VersionConstraint ANY = new VersionConstraint("*", List.of());

    private final String text;
    private final List<Clause> clauses;

    private VersionConstraint(String text, List<Clause> clauses) {
        this.text = text;
        this.clauses = List.copyOf(clauses);
    }

    /** 返回接受每个版本的约束。 */
    public static VersionConstraint any() {
        return ANY;
    }

    /**
     * 解析约束表达式。
     *
     * @throws IllegalArgumentException 如果表达式为空或格式错误
     */
    public static VersionConstraint parse(String expression) {
        if (expression == null) {
            throw new IllegalArgumentException("Version constraint must not be null");
        }
        String trimmed = expression.trim();
        if (trimmed.isEmpty()) {
            throw new IllegalArgumentException("Version constraint must not be empty");
        }
        if ("*".equals(trimmed)) {
            return ANY;
        }
        List<Clause> clauses = new ArrayList<>();
        String[] groups = trimmed.split(",", -1);
        for (String group : groups) {
            String trimmedGroup = group.trim();
            if (trimmedGroup.isEmpty()) {
                throw new IllegalArgumentException(
                        "Version constraint contains an empty comma-separated clause: '" + expression + "'");
            }
            for (String token : trimmedGroup.split("\\s+")) {
                if ("*".equals(token)) {
                    throw new IllegalArgumentException(
                            "'*' cannot be combined with other clauses in '" + expression + "'");
                }
                if (token.startsWith("^")) {
                    addCaret(clauses, semanticPart(token.substring(1), expression), expression);
                } else if (token.startsWith("~")) {
                    SemanticVersion minimum = semanticPart(token.substring(1), expression);
                    clauses.add(new Clause(Operator.GREATER_OR_EQUAL, minimum));
                    clauses.add(new Clause(
                            Operator.LESS, SemanticVersion.of(minimum.major(), minimum.minor() + 1, 0)));
                } else {
                    clauses.add(parseSimpleClause(token, expression));
                }
            }
        }
        if (clauses.isEmpty()) {
            throw new IllegalArgumentException("Version constraint has no clauses: '" + expression + "'");
        }
        return new VersionConstraint(trimmed, clauses);
    }

    private static void addCaret(List<Clause> clauses, SemanticVersion minimum, String expression) {
        clauses.add(new Clause(Operator.GREATER_OR_EQUAL, minimum));
        SemanticVersion upper;
        if (minimum.major() > 0) {
            upper = SemanticVersion.of(minimum.major() + 1, 0, 0);
        } else if (minimum.minor() > 0) {
            upper = SemanticVersion.of(0, minimum.minor() + 1, 0);
        } else {
            upper = SemanticVersion.of(0, 0, minimum.patch() + 1);
        }
        clauses.add(new Clause(Operator.LESS, upper));
    }

    private static Clause parseSimpleClause(String token, String expression) {
        Operator operator = Operator.EQUAL;
        String versionText = token;
        if (token.startsWith(">=")) {
            operator = Operator.GREATER_OR_EQUAL;
            versionText = token.substring(2);
        } else if (token.startsWith("<=")) {
            operator = Operator.LESS_OR_EQUAL;
            versionText = token.substring(2);
        } else if (token.startsWith(">")) {
            operator = Operator.GREATER;
            versionText = token.substring(1);
        } else if (token.startsWith("<")) {
            operator = Operator.LESS;
            versionText = token.substring(1);
        } else if (token.startsWith("=")) {
            versionText = token.substring(1);
        }
        return new Clause(operator, semanticPart(versionText, expression));
    }

    private static SemanticVersion semanticPart(String text, String expression) {
        if (text.isEmpty()) {
            throw new IllegalArgumentException("Missing version in constraint '" + expression + "'");
        }
        try {
            return SemanticVersion.parse(text);
        } catch (IllegalArgumentException invalid) {
            throw new IllegalArgumentException(
                    "Invalid version constraint '" + expression + "': " + invalid.getMessage(), invalid);
        }
    }

    /** 如果候选版本满足每个子句，则返回 true。 */
    public boolean test(SemanticVersion candidate) {
        Objects.requireNonNull(candidate, "candidate");
        for (Clause clause : clauses) {
            if (!clause.test(candidate)) {
                return false;
            }
        }
        return true;
    }

    public String expression() {
        return text;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof VersionConstraint constraint && text.equals(constraint.text);
    }

    @Override
    public int hashCode() {
        return text.hashCode();
    }

    @Override
    public String toString() {
        return text;
    }
}
