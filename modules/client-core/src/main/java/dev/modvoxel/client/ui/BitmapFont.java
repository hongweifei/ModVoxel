package dev.modvoxel.client.ui;

import java.util.Objects;

/**
 * 原始紧凑 5x7 位图字体，覆盖可打印 ASCII （{@code 32..126}）。小写字母共享大写字形形状；空格为空白，未知字符呈现为 {@code ?}。字形定义为行字符串，其中 {@code 1} 标记点亮的像素。
 */
public final class BitmapFont {

    public static final int GLYPH_WIDTH = 5;
    public static final int GLYPH_HEIGHT = 7;
    public static final int GLYPH_ADVANCE = 6;
    public static final char FIRST_CHAR = 32;
    public static final char LAST_CHAR = 126;
    public static final char FALLBACK = '?';

    private static final int[][] GLYPHS = new int[LAST_CHAR + 1][GLYPH_HEIGHT];

    static {
        define(' ', "00000/00000/00000/00000/00000/00000/00000");
        define('!', "00100/00100/00100/00100/00100/00000/00100");
        define('"', "01010/01010/00000/00000/00000/00000/00000");
        define('#', "01010/01010/11111/01010/11111/01010/01010");
        define('$', "00100/01111/10100/01110/00101/11110/00100");
        define('%', "11001/11010/00100/01000/01011/10011/00000");
        define('&', "01100/10010/10100/01000/10101/10010/01101");
        define('\'', "00100/00100/00000/00000/00000/00000/00000");
        define('(', "00010/00100/01000/01000/01000/00100/00010");
        define(')', "01000/00100/00010/00010/00010/00100/01000");
        define('*', "00000/00100/10101/01110/10101/00100/00000");
        define('+', "00000/00100/00100/11111/00100/00100/00000");
        define(',', "00000/00000/00000/00000/00110/00100/01000");
        define('-', "00000/00000/00000/11111/00000/00000/00000");
        define('.', "00000/00000/00000/00000/00000/00110/00110");
        define('/', "00001/00010/00010/00100/01000/01000/10000");
        define('0', "01110/10001/10011/10101/11001/10001/01110");
        define('1', "00100/01100/00100/00100/00100/00100/01110");
        define('2', "01110/10001/00001/00010/00100/01000/11111");
        define('3', "11110/00001/00001/01110/00001/00001/11110");
        define('4', "00010/00110/01010/10010/11111/00010/00010");
        define('5', "11111/10000/11110/00001/00001/10001/01110");
        define('6', "00110/01000/10000/11110/10001/10001/01110");
        define('7', "11111/00001/00010/00100/01000/01000/01000");
        define('8', "01110/10001/10001/01110/10001/10001/01110");
        define('9', "01110/10001/10001/01111/00001/00010/01100");
        define(':', "00000/00100/00100/00000/00100/00100/00000");
        define(';', "00000/00100/00100/00000/00100/00100/01000");
        define('<', "00010/00100/01000/10000/01000/00100/00010");
        define('=', "00000/00000/11111/00000/11111/00000/00000");
        define('>', "01000/00100/00010/00001/00010/00100/01000");
        define('?', "01110/10001/00001/00010/00100/00000/00100");
        define('@', "01110/10001/10111/10101/10111/10000/01110");
        define('A', "01110/10001/10001/11111/10001/10001/10001");
        define('B', "11110/10001/10001/11110/10001/10001/11110");
        define('C', "01110/10001/10000/10000/10000/10001/01110");
        define('D', "11100/10010/10001/10001/10001/10010/11100");
        define('E', "11111/10000/10000/11110/10000/10000/11111");
        define('F', "11111/10000/10000/11110/10000/10000/10000");
        define('G', "01110/10001/10000/10111/10001/10001/01111");
        define('H', "10001/10001/10001/11111/10001/10001/10001");
        define('I', "01110/00100/00100/00100/00100/00100/01110");
        define('J', "00111/00010/00010/00010/00010/10010/01100");
        define('K', "10001/10010/10100/11000/10100/10010/10001");
        define('L', "10000/10000/10000/10000/10000/10000/11111");
        define('M', "10001/11011/10101/10101/10001/10001/10001");
        define('N', "10001/11001/10101/10011/10001/10001/10001");
        define('O', "01110/10001/10001/10001/10001/10001/01110");
        define('P', "11110/10001/10001/11110/10000/10000/10000");
        define('Q', "01110/10001/10001/10001/10101/10010/01101");
        define('R', "11110/10001/10001/11110/10100/10010/10001");
        define('S', "01111/10000/10000/01110/00001/00001/11110");
        define('T', "11111/00100/00100/00100/00100/00100/00100");
        define('U', "10001/10001/10001/10001/10001/10001/01110");
        define('V', "10001/10001/10001/10001/10001/01010/00100");
        define('W', "10001/10001/10001/10101/10101/10101/01010");
        define('X', "10001/10001/01010/00100/01010/10001/10001");
        define('Y', "10001/10001/01010/00100/00100/00100/00100");
        define('Z', "11111/00001/00010/00100/01000/10000/11111");
        define('[', "01110/01000/01000/01000/01000/01000/01110");
        define('\\', "10000/01000/01000/00100/00010/00010/00001");
        define(']', "01110/00010/00010/00010/00010/00010/01110");
        define('^', "00100/01010/10001/00000/00000/00000/00000");
        define('_', "00000/00000/00000/00000/00000/00000/11111");
        define('`', "01000/00100/00000/00000/00000/00000/00000");
        define('{', "00010/00100/00100/01000/00100/00100/00010");
        define('|', "00100/00100/00100/00100/00100/00100/00100");
        define('}', "01000/00100/00100/00010/00100/00100/01000");
        define('~', "00000/00000/01000/10101/00010/00000/00000");
        for (char lower = 'a'; lower <= 'z'; lower++) {
            GLYPHS[lower] = GLYPHS[Character.toUpperCase(lower)];
        }
    }

    private BitmapFont() {
    }

    private static void define(char character, String rows) {
        String[] parts = rows.split("/");
        if (parts.length != GLYPH_HEIGHT) {
            throw new IllegalStateException("Glyph '" + character + "' must have 7 rows");
        }
        int[] glyph = new int[GLYPH_HEIGHT];
        for (int row = 0; row < GLYPH_HEIGHT; row++) {
            String bits = parts[row];
            if (bits.length() != GLYPH_WIDTH) {
                throw new IllegalStateException("Glyph '" + character + "' row must have width 5");
            }
            int mask = 0;
            for (int column = 0; column < GLYPH_WIDTH; column++) {
                if (bits.charAt(column) == '1') {
                    mask |= 1 << column;
                }
            }
            glyph[row] = mask;
        }
        GLYPHS[character] = glyph;
    }

    /** 适用于具有专用字形的可打印字符；小写映射到大写。 */
    public static boolean hasGlyph(char character) {
        if (character < FIRST_CHAR || character > LAST_CHAR) {
            return false;
        }
        return character >= 'a' && character <= 'z' || GLYPHS[character] != null;
    }

    /**
     * 返回 {@code character} 的七个行位掩码（位 0 是最左边的像素）。未知或不受支持的字符返回 {@code ?} 后备字形。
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
