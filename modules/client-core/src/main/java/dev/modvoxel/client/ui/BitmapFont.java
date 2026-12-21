package dev.modvoxel.client.ui;

import dev.modvoxel.api.resource.ResourceManager;
import dev.modvoxel.client.resource.ClientResources;
import dev.modvoxel.client.ui.lang.UiTsvTable;

import java.util.Map;
import java.util.Objects;

/**
 * 原始紧凑 5×7 位图字体，覆盖可打印 ASCII（{@code 32..126}）。
 *
 * <p>字形位图来自严格 UTF-8 资源 {@code modvoxel:ui/fonts/bitmap5x7.tsv}，每行为
 * {@code codePoint<TAB>row0/row1/.../row6}；缺失、重复、越界码点或畸形行在类初始化时快速失败。
 * 未知字符呈现为 {@code ?} 字形。</p>
 */
public final class BitmapFont {

    public static final String GLYPH_RESOURCE = "modvoxel:ui/fonts/bitmap5x7.tsv";
    public static final int GLYPH_WIDTH = 5;
    public static final int GLYPH_HEIGHT = 7;
    public static final int GLYPH_ADVANCE = 6;
    public static final char FIRST_CHAR = 32;
    public static final char LAST_CHAR = 126;
    public static final char FALLBACK = '?';

    private static final int[][] GLYPHS = loadGlyphTable(ClientResources.manager());

    private BitmapFont() {
    }

    static int[][] loadGlyphTable(ResourceManager resources) {
        Objects.requireNonNull(resources, "resources");
        return parseGlyphTable(GLYPH_RESOURCE, resources.readUtf8(GLYPH_RESOURCE));
    }

    static int[][] parseGlyphTable(String resourceId, String text) {
        Map<String, String> table = UiTsvTable.parse(resourceId, text);
        int[][] glyphs = new int[LAST_CHAR + 1][];
        for (Map.Entry<String, String> entry : table.entrySet()) {
            String key = entry.getKey();
            if (key.isEmpty() || !key.chars().allMatch(Character::isDigit)) {
                throw new IllegalStateException("Malformed bitmap font code point '" + key + "' in " + resourceId);
            }
            int codePoint;
            try {
                codePoint = Integer.parseInt(key);
            } catch (NumberFormatException invalid) {
                throw new IllegalStateException("Invalid bitmap font code point '" + key + "' in " + resourceId);
            }
            if (codePoint < FIRST_CHAR || codePoint > LAST_CHAR) {
                throw new IllegalStateException("Bitmap font code point " + codePoint
                        + " is outside printable ASCII in " + resourceId);
            }
            if (glyphs[codePoint] != null) {
                throw new IllegalStateException("Duplicate bitmap font code point " + codePoint + " in " + resourceId);
            }
            glyphs[codePoint] = parseRows(key, entry.getValue(), resourceId);
        }
        for (int codePoint = FIRST_CHAR; codePoint <= LAST_CHAR; codePoint++) {
            if (glyphs[codePoint] == null) {
                throw new IllegalStateException("Missing bitmap font glyph " + codePoint + " in " + resourceId);
            }
        }
        return glyphs;
    }

    private static int[] parseRows(String key, String rows, String resourceId) {
        String[] parts = rows.split("/", -1);
        if (parts.length != GLYPH_HEIGHT) {
            throw new IllegalStateException("Bitmap glyph " + key + " in " + resourceId
                    + " must have exactly " + GLYPH_HEIGHT + " rows");
        }
        int[] glyph = new int[GLYPH_HEIGHT];
        for (int row = 0; row < GLYPH_HEIGHT; row++) {
            String bits = parts[row];
            if (bits.length() != GLYPH_WIDTH) {
                throw new IllegalStateException("Bitmap glyph " + key + " row " + row + " in " + resourceId
                        + " must have width " + GLYPH_WIDTH);
            }
            int mask = 0;
            for (int column = 0; column < GLYPH_WIDTH; column++) {
                char bit = bits.charAt(column);
                if (bit == '1') {
                    mask |= 1 << column;
                } else if (bit != '0') {
                    throw new IllegalStateException("Bitmap glyph " + key + " row " + row + " in " + resourceId
                            + " may only contain 0 or 1");
                }
            }
            glyph[row] = mask;
        }
        return glyph;
    }

    /** 适用于具有专用字形的可打印字符。 */
    public static boolean hasGlyph(char character) {
        return character >= FIRST_CHAR && character <= LAST_CHAR && GLYPHS[character] != null;
    }

    /**
     * 返回 {@code character} 的七个行位掩码（位 0 是最左边的像素）。未知字符返回 {@code ?} 后备字形。
     */
    public static int[] glyph(char character) {
        if (hasGlyph(character)) {
            return GLYPHS[character];
        }
        return GLYPHS[FALLBACK];
    }

    /** 测量 {@code scale} 处单行字符串的像素宽度。 */
    public static float measureWidth(String text, float scale) {
        Objects.requireNonNull(text, "text");
        requireScale(scale);
        if (text.isEmpty()) {
            return 0.0f;
        }
        return (text.length() * GLYPH_ADVANCE - 1) * scale;
    }

    /** {@code scale} 处的一个文本行的高度。 */
    public static float measureHeight(float scale) {
        requireScale(scale);
        return GLYPH_HEIGHT * scale;
    }

    private static void requireScale(float scale) {
        if (!Float.isFinite(scale) || scale <= 0.0f) {
            throw new IllegalArgumentException("Glyph scale must be finite and positive, got " + scale);
        }
    }
}
