package dev.modvoxel.api.version;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * {@code major.minor.patch[-prerelease]} 形式的不可变语义版本。
 *
 * <p>排序遵循语义版本控制 2.0.0 优先级：首先比较数字核心组件，然后比较预发布标识符（发布版本比同一核心的预发布版本具有更高的优先级）。故意不接受构建元数据，以便 {@link #compareTo} 和 {@link #equals}
 * 保持一致。</p>
 */
public final class SemanticVersion implements Comparable<SemanticVersion> {

    private static final Pattern PATTERN = Pattern.compile(
            "(0|[1-9][0-9]*)\\.(0|[1-9][0-9]*)\\.(0|[1-9][0-9]*)(?:-([0-9A-Za-z-]+(?:\\.[0-9A-Za-z-]+)*))?");

    private final int major;
    private final int minor;
    private final int patch;
    private final List<String> prerelease;
    private final String text;

    private SemanticVersion(int major, int minor, int patch, List<String> prerelease) {
        this.major = major;
        this.minor = minor;
        this.patch = patch;
        this.prerelease = List.copyOf(prerelease);
        StringBuilder builder = new StringBuilder()
                .append(major).append('.').append(minor).append('.').append(patch);
        if (!this.prerelease.isEmpty()) {
            builder.append('-').append(String.join(".", this.prerelease));
        }
        this.text = builder.toString();
    }

    /** 创建没有预发布标识符的发布版本。 */
    public static SemanticVersion of(int major, int minor, int patch) {
        if (major < 0 || minor < 0 || patch < 0) {
            throw new IllegalArgumentException("Version components must be non-negative");
        }
        return new SemanticVersion(major, minor, patch, List.of());
    }

    /**
     * 解析语义版本。
     *
     * @throws IllegalArgumentException 如果文本不是有效的语义版本
     */
    public static SemanticVersion parse(String value) {
        if (value == null) {
            throw new IllegalArgumentException("Version must not be null");
        }
        Matcher matcher = PATTERN.matcher(value);
        if (!matcher.matches()) {
            throw new IllegalArgumentException(
                    "Invalid semantic version '" + value + "': expected major.minor.patch[-prerelease]");
        }
        int major = parseCore(matcher.group(1), value);
        int minor = parseCore(matcher.group(2), value);
        int patch = parseCore(matcher.group(3), value);
        String prereleaseText = matcher.group(4);
        List<String> prerelease = new ArrayList<>();
        if (prereleaseText != null) {
            for (String identifier : prereleaseText.split("\\.")) {
                if (identifier.isEmpty()
                        || (identifier.length() > 1 && identifier.charAt(0) == '0' && isNumeric(identifier))) {
                    throw new IllegalArgumentException("Invalid prerelease identifier in version '" + value + "'");
                }
                prerelease.add(identifier);
            }
        }
        return new SemanticVersion(major, minor, patch, prerelease);
    }

    private static int parseCore(String digits, String fullText) {
        try {
            return Integer.parseInt(digits);
        } catch (NumberFormatException overflow) {
            throw new IllegalArgumentException("Version component is too large in '" + fullText + "'", overflow);
        }
    }

    public int major() {
        return major;
    }

    public int minor() {
        return minor;
    }

    public int patch() {
        return patch;
    }

    public List<String> prerelease() {
        return prerelease;
    }

    public boolean isPrerelease() {
        return !prerelease.isEmpty();
    }

    @Override
    public int compareTo(SemanticVersion other) {
        Objects.requireNonNull(other, "other");
        int core = Integer.compare(major, other.major);
        if (core != 0) {
            return core;
        }
        core = Integer.compare(minor, other.minor);
        if (core != 0) {
            return core;
        }
        core = Integer.compare(patch, other.patch);
        if (core != 0) {
            return core;
        }
        if (prerelease.isEmpty() && other.prerelease.isEmpty()) {
            return 0;
        }
        if (prerelease.isEmpty()) {
            return 1;
        }
        if (other.prerelease.isEmpty()) {
            return -1;
        }
        int common = Math.min(prerelease.size(), other.prerelease.size());
        for (int index = 0; index < common; index++) {
            int compared = comparePrereleaseIdentifier(prerelease.get(index), other.prerelease.get(index));
            if (compared != 0) {
                return compared;
            }
        }
        return Integer.compare(prerelease.size(), other.prerelease.size());
    }

    private static int comparePrereleaseIdentifier(String left, String right) {
        boolean leftNumeric = isNumeric(left);
        boolean rightNumeric = isNumeric(right);
        if (leftNumeric && rightNumeric) {
            int byLength = Integer.compare(left.length(), right.length());
            return byLength != 0 ? byLength : left.compareTo(right);
        }
        if (leftNumeric) {
            return -1;
        }
        if (rightNumeric) {
            return 1;
        }
        return left.compareTo(right);
    }

    private static boolean isNumeric(String value) {
        for (int index = 0; index < value.length(); index++) {
            if (!Character.isDigit(value.charAt(index))) {
                return false;
            }
        }
        return true;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof SemanticVersion version && text.equals(version.text);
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
