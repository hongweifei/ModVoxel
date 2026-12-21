package dev.modvoxel.api.content;

import dev.modvoxel.api.ResourceLocation;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * 形状工艺配方。
 *
 * <p>模式使用 {@code key} 字符表示成分，使用空格表示空单元格。图案最多为 3x3，每行必须具有相等的长度，并且外边框不能完全空白（引擎在匹配之前削减制作网格）。每个键都必须使用。</p>
 *
 * @param pattern 配方行，从上到下
 * @param key 每个非空格符号的成分
 * @param resultItem 注册表结果 id 物品
 * @param resultCount 结果计数 {@code [1, 99]}
 */
public record ShapedRecipe(
        List<String> pattern,
        Map<Character, Ingredient> key,
        ResourceLocation resultItem,
        int resultCount) implements Recipe {

    private static final int MAX_DIMENSION = 3;

    public ShapedRecipe {
        Objects.requireNonNull(pattern, "pattern");
        pattern = List.copyOf(pattern);
        if (pattern.isEmpty() || pattern.size() > MAX_DIMENSION) {
            throw new IllegalArgumentException("Shaped recipe height must be in [1, " + MAX_DIMENSION + "]");
        }
        int width = pattern.get(0).length();
        if (width < 1 || width > MAX_DIMENSION) {
            throw new IllegalArgumentException("Shaped recipe width must be in [1, " + MAX_DIMENSION + "]");
        }
        for (String row : pattern) {
            if (row == null || row.length() != width) {
                throw new IllegalArgumentException(
                        "Shaped recipe rows must all be non-null and have width " + width);
            }
        }

        Objects.requireNonNull(key, "key");
        LinkedHashMap<Character, Ingredient> keyCopy = new LinkedHashMap<>();
        for (Map.Entry<Character, Ingredient> entry : key.entrySet()) {
            Character symbol = entry.getKey();
            Ingredient ingredient = entry.getValue();
            if (symbol == null || Character.isWhitespace(symbol)) {
                throw new IllegalArgumentException("Recipe key symbols must be non-whitespace characters");
            }
            if (ingredient == null) {
                throw new IllegalArgumentException("Recipe key '" + symbol + "' has no ingredient");
            }
            keyCopy.put(symbol, ingredient);
        }
        if (keyCopy.isEmpty()) {
            throw new IllegalArgumentException("Shaped recipe must declare at least one key");
        }
        key = Collections.unmodifiableMap(keyCopy);

        Set<Character> used = new LinkedHashSet<>();
        for (String row : pattern) {
            for (int column = 0; column < width; column++) {
                char symbol = row.charAt(column);
                if (symbol == ' ') {
                    continue;
                }
                if (!key.containsKey(symbol)) {
                    throw new IllegalArgumentException(
                            "Recipe pattern uses symbol '" + symbol + "' that is missing from key");
                }
                used.add(symbol);
            }
        }
        for (Character declared : key.keySet()) {
            if (!used.contains(declared)) {
                throw new IllegalArgumentException("Recipe key '" + declared + "' is never used in the pattern");
            }
        }
        validateBorders(pattern, width);
        Objects.requireNonNull(resultItem, "resultItem");
        if (resultCount < 1 || resultCount > 99) {
            throw new IllegalArgumentException("Recipe resultCount must be in [1, 99]");
        }
    }

    private static void validateBorders(List<String> pattern, int width) {
        boolean hasContent = false;
        for (String row : pattern) {
            if (!row.isBlank()) {
                hasContent = true;
                break;
            }
        }
        if (!hasContent) {
            throw new IllegalArgumentException("Shaped recipe pattern must not be blank");
        }
        if (pattern.get(0).isBlank() || pattern.get(pattern.size() - 1).isBlank()) {
            throw new IllegalArgumentException("Shaped recipe pattern must not have blank outer rows");
        }
        boolean firstColumnUsed = false;
        boolean lastColumnUsed = false;
        for (String row : pattern) {
            if (row.charAt(0) != ' ') {
                firstColumnUsed = true;
            }
            if (row.charAt(width - 1) != ' ') {
                lastColumnUsed = true;
            }
        }
        if (!firstColumnUsed || !lastColumnUsed) {
            throw new IllegalArgumentException("Shaped recipe pattern must not have blank outer columns");
        }
    }

    public int width() {
        return pattern.get(0).length();
    }

    public int height() {
        return pattern.size();
    }

    /** 返回单元格所需的成分，或者返回空白单元格的空值。 */
    public Optional<Ingredient> ingredientAt(int row, int column) {
        Objects.requireNonNull(pattern.get(row), "row");
        char symbol = pattern.get(row).charAt(column);
        return symbol == ' ' ? Optional.empty() : Optional.of(key.get(symbol));
    }

    /** 返回单元格处的模式符号，或空白单元格的空格。 */
    public char symbolAt(int row, int column) {
        return pattern.get(row).charAt(column);
    }
}
