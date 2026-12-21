package dev.modvoxel.client.text;

import java.text.BreakIterator;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * 使用 {@link FontCatalog} 和 {@link GlyphAtlas} 塑造、测量和布局 Unicode 文本。
 *
 * <p>文本被分割成字素簇（基本代码点加上组合标记、变体选择器、表情符号修饰符和 ZWJ 链）。每个簇的形状都是一个单元，因此组合标记保持附着在其底座上。换行使用 {@link BreakIterator} 加 CJK
 * 规则：表意文字、假名和韩文在字符之间换行，结束标点符号永远不会开始一行，而开始标点符号永远不会结束一行。所有索引都是 UTF-16 偏移量；在 {@link TextStyle#rasterPixelSize()} 请求光栅字形。</p>
 */
public final class TextLayoutEngine {

    private static final int CACHE_SETS = 256;
    private static final int CACHE_WAYS = 4;
    private static final int CACHE_CAPACITY = CACHE_SETS * CACHE_WAYS;

    private final FontCatalog catalog;
    private final GlyphAtlas atlas;
    private final CacheEntry[] cacheEntries = new CacheEntry[CACHE_CAPACITY];
    private final long[] cacheRecency = new long[CACHE_CAPACITY];
    private long cacheClock;
    private long cacheHits;
    private long cacheMisses;

    public TextLayoutEngine(FontCatalog catalog, GlyphAtlas atlas) {
        this.catalog = Objects.requireNonNull(catalog, "catalog");
        this.atlas = Objects.requireNonNull(atlas, "atlas");
    }

    public FontCatalog catalog() {
        return catalog;
    }

    public GlyphAtlas atlas() {
        return atlas;
    }

    /** 从有界缓存服务的布局请求数。 */
    public long cacheHits() {
        return cacheHits;
    }

    /** 必须构建新布局的布局请求数。 */
    public long cacheMisses() {
        return cacheMisses;
    }

    /** 清除缓存的布局，而不触及图集状态。 */
    public void clearCache() {
        Arrays.fill(cacheEntries, null);
        Arrays.fill(cacheRecency, 0L);
        cacheClock = 0L;
    }

    /** 样式光栅像素大小的主面的指标。 */
    public TextMetrics metrics(TextStyle style) {
        Objects.requireNonNull(style, "style");
        FontMetrics base = catalog.primary().metrics(
                style.rasterPixelSize(), style.bold(), style.italic());
        float ascent = base.ascent();
        float descent = base.descent();
        float leading = base.leading();
        float lineHeight = Math.max(1.0f, ascent + descent + leading);
        return new TextMetrics(ascent, descent, leading, lineHeight + Math.max(0.0f, style.lineGap()));
    }

    public TextLayout layout(String text, TextStyle style, float maxWidth, boolean wrap) {
        return layout(text, style, maxWidth, wrap, 0.0f, TextAlignment.LEFT);
    }

    public TextLayout layout(
            String text,
            TextStyle style,
            float maxWidth,
            boolean wrap,
            float anchorX,
            TextAlignment alignment) {
        Objects.requireNonNull(text, "text");
        Objects.requireNonNull(style, "style");
        Objects.requireNonNull(alignment, "alignment");
        if (!Float.isFinite(anchorX)) {
            throw new IllegalArgumentException("Text anchor must be finite");
        }
        if (!Float.isFinite(maxWidth) || maxWidth < 0.0f) {
            throw new IllegalArgumentException("maxWidth must be finite and non-negative");
        }
        int atlasGeneration = atlas.resets();
        int hash = layoutHash(text, style, maxWidth, wrap, anchorX, alignment, atlasGeneration);
        int base = (hash & 0x7FFFFFFF) % CACHE_SETS * CACHE_WAYS;
        for (int way = 0; way < CACHE_WAYS; way++) {
            int slot = base + way;
            CacheEntry entry = cacheEntries[slot];
            if (entry != null && entry.matches(hash, atlasGeneration, text, style,
                    maxWidth, wrap, anchorX, alignment)) {
                cacheRecency[slot] = ++cacheClock;
                cacheHits++;
                return entry.layout;
            }
        }
        cacheMisses++;
        TextMetrics metrics = metrics(style);
        float lineGap = Math.max(0.0f, style.lineGap());
        float limit = wrap && maxWidth > 0.0f ? maxWidth : Float.POSITIVE_INFINITY;
        Builder builder = new Builder(text, style, metrics, lineGap, anchorX, alignment, limit, wrap);
        builder.run();
        TextLayout layout = new TextLayout(
                text, style, style.rasterPixelSize(), metrics, builder.lines,
                lineGap, maxWidth, wrap, anchorX, alignment);
        int targetSlot = base;
        long oldest = Long.MAX_VALUE;
        for (int way = 0; way < CACHE_WAYS; way++) {
            int slot = base + way;
            if (cacheEntries[slot] == null) {
                targetSlot = slot;
                break;
            }
            if (cacheRecency[slot] < oldest) {
                oldest = cacheRecency[slot];
                targetSlot = slot;
            }
        }
        CacheEntry entry = cacheEntries[targetSlot];
        if (entry == null) {
            cacheEntries[targetSlot] = new CacheEntry(hash, atlasGeneration, text, style,
                    maxWidth, wrap, anchorX, alignment, layout);
        } else {
            entry.set(hash, atlasGeneration, text, style, maxWidth, wrap, anchorX, alignment, layout);
        }
        cacheRecency[targetSlot] = ++cacheClock;
        return layout;
    }

    private static int layoutHash(
            String text,
            TextStyle style,
            float maxWidth,
            boolean wrap,
            float anchorX,
            TextAlignment alignment,
            int atlasGeneration) {
        int hash = text.hashCode();
        hash = 31 * hash + style.hashCode();
        hash = 31 * hash + Float.floatToIntBits(maxWidth);
        hash = 31 * hash + (wrap ? 1 : 0);
        hash = 31 * hash + Float.floatToIntBits(anchorX);
        hash = 31 * hash + alignment.ordinal();
        hash = 31 * hash + atlasGeneration;
        hash ^= hash >>> 16;
        hash *= 0x7FEB352D;
        hash ^= hash >>> 15;
        hash *= 0x846CA68B;
        hash ^= hash >>> 16;
        return hash;
    }

    private static final class CacheEntry {
        int hash;
        int atlasGeneration;
        String text;
        TextStyle style;
        float maxWidth;
        boolean wrap;
        float anchorX;
        TextAlignment alignment;
        TextLayout layout;

        CacheEntry(
                int hash,
                int atlasGeneration,
                String text,
                TextStyle style,
                float maxWidth,
                boolean wrap,
                float anchorX,
                TextAlignment alignment,
                TextLayout layout) {
            set(hash, atlasGeneration, text, style, maxWidth, wrap, anchorX, alignment, layout);
        }

        void set(
                int hash,
                int atlasGeneration,
                String text,
                TextStyle style,
                float maxWidth,
                boolean wrap,
                float anchorX,
                TextAlignment alignment,
                TextLayout layout) {
            this.hash = hash;
            this.atlasGeneration = atlasGeneration;
            this.text = text;
            this.style = style;
            this.maxWidth = maxWidth;
            this.wrap = wrap;
            this.anchorX = anchorX;
            this.alignment = alignment;
            this.layout = layout;
        }

        boolean matches(
                int hash,
                int atlasGeneration,
                String text,
                TextStyle style,
                float maxWidth,
                boolean wrap,
                float anchorX,
                TextAlignment alignment) {
            return this.hash == hash
                    && this.atlasGeneration == atlasGeneration
                    && this.wrap == wrap
                    && Float.floatToIntBits(this.maxWidth) == Float.floatToIntBits(maxWidth)
                    && Float.floatToIntBits(this.anchorX) == Float.floatToIntBits(anchorX)
                    && this.alignment == alignment
                    && (this.text == text || this.text.equals(text))
                    && (this.style == style || this.style.equals(style));
        }
    }

    /** 未包裹时测量宽度 {@code text}；多行文本报告其最宽的行。 */
    public float measureWidth(String text, TextStyle style) {
        TextLayout layout = layout(text, style, 0.0f, false);
        return layout.width();
    }

    /** 高度为 {@code text}，带有硬换行且不换行。 */
    public float measureHeight(String text, TextStyle style) {
        return layout(text, style, 0.0f, false).height();
    }

    /**
     * 截断单行字符串，使其适合 {@code maxWidth}，截断时附加 {@code …}。换行符和制表符首先被标准化为空格。
     */
    public String ellipsize(String text, TextStyle style, float maxWidth) {
        Objects.requireNonNull(text, "text");
        Objects.requireNonNull(style, "style");
        String flat = text.replace('\n', ' ').replace('\r', ' ').replace('\t', ' ');
        if (maxWidth <= 0.0f) {
            return "";
        }
        if (measureWidth(flat, style) <= maxWidth) {
            return flat;
        }
        String dots = "\u2026";
        if (measureWidth(dots, style) > maxWidth) {
            return "";
        }
        int clusterCount = 0;
        int[] starts = new int[flat.length() + 1];
        for (int index = 0; index < flat.length(); ) {
            starts[clusterCount++] = index;
            index = Graphemes.clusterEnd(flat, index, flat.length());
        }
        starts[clusterCount] = flat.length();
        int low = 0;
        int high = clusterCount;
        int best = 0;
        while (low <= high) {
            int mid = (low + high) >>> 1;
            String candidate = flat.substring(0, starts[mid]) + dots;
            if (measureWidth(candidate, style) <= maxWidth) {
                best = mid;
                low = mid + 1;
            } else {
                high = mid - 1;
            }
        }
        return flat.substring(0, starts[best]) + dots;
    }

    /**
     * 解析一个集群的字形槽位，通过目录回退到每个代码点，最后到替换字形 {@code ?}。当没有任何东西可以渲染它时返回 {@code null}。
     */
    Resolved resolveCluster(String cluster, int pixelSize, TextStyle style) {
        int cp = cluster.codePointAt(0);
        GlyphSource source = catalog.resolve(cp);
        String shaped = cluster;
        if (source == null) {
            source = replacementSource();
            shaped = "?";
            if (source == null) {
                return null;
            }
        }
        GlyphSlot slot = atlas.glyph(source, shaped, pixelSize, style.bold(), style.italic());
        if (slot == null && cluster.length() > Character.charCount(cp)) {
            // 塑造簇失败（例如缺少标记的面）：单独渲染底座。
            shaped = cluster.substring(0, Character.charCount(cp));
            slot = atlas.glyph(source, shaped, pixelSize, style.bold(), style.italic());
        }
        if (slot == null) {
            GlyphSource fallback = replacementSource();
            if (fallback != null && fallback != source) {
                source = fallback;
                shaped = "?";
                slot = atlas.glyph(source, shaped, pixelSize, style.bold(), style.italic());
            }
        }
        if (slot == null) {
            return null;
        }
        return new Resolved(source.id(), shaped, slot);
    }

    private GlyphSource replacementSource() {
        GlyphSource source = catalog.resolve('?');
        return source != null ? source : catalog.primary();
    }

    record Resolved(String sourceId, String cluster, GlyphSlot slot) {
    }

    /** 每个布局构建器都是可变的。 */
    private final class Builder {
        final String text;
        final TextStyle style;
        final TextMetrics metrics;
        final float lineGap;
        final float anchorX;
        final TextAlignment alignment;
        final float limit;
        final boolean wrap;
        final int pixelSize;
        final List<TextLayout.Line> lines = new ArrayList<>();
        int[] clusterStarts = new int[32];
        int[] clusterEnds = new int[32];
        Resolved[] clusterGlyphs = new Resolved[32];
        float[] clusterAdvances = new float[32];
        boolean[] breakBefore = new boolean[32];
        boolean[] whitespace = new boolean[32];
        int clusterCount;

        Builder(
                String text,
                TextStyle style,
                TextMetrics metrics,
                float lineGap,
                float anchorX,
                TextAlignment alignment,
                float limit,
                boolean wrap) {
            this.text = text;
            this.style = style;
            this.metrics = metrics;
            this.lineGap = lineGap;
            this.anchorX = anchorX;
            this.alignment = alignment;
            this.limit = limit;
            this.wrap = wrap;
            this.pixelSize = style.rasterPixelSize();
        }

        float lineStep() {
            return metrics.lineHeight() + lineGap;
        }

        void run() {
            int length = text.length();
            int paragraphStart = 0;
            while (true) {
                int newline = text.indexOf('\n', paragraphStart);
                int paragraphEnd = newline < 0 ? length : newline;
                if (paragraphEnd > paragraphStart && text.charAt(paragraphEnd - 1) == '\r') {
                    paragraphEnd--;
                }
                layParagraph(paragraphStart, paragraphEnd);
                if (newline < 0) {
                    break;
                }
                paragraphStart = newline + 1;
                if (paragraphStart == length) {
                    addEmptyLine(length);
                    break;
                }
            }
            if (lines.isEmpty()) {
                addEmptyLine(0);
            }
        }

        private void layParagraph(int pStart, int pEnd) {
            collectClusters(pStart, pEnd);
            int count = clusterCount;
            if (count == 0) {
                addEmptyLine(pStart);
                return;
            }
            int index = 0;
            while (index < count) {
                if (!wrap || limit == Float.POSITIVE_INFINITY) {
                    addVisualLine(index, count);
                    break;
                }
                float width = 0.0f;
                int fit = index;
                while (fit < count) {
                    float advance = clusterAdvances[fit];
                    if (fit > index && width + advance > limit + 0.001f) {
                        break;
                    }
                    width += advance;
                    fit++;
                }
                if (fit >= count) {
                    addVisualLine(index, count);
                    break;
                }
                int breakAt = -1;
                for (int candidate = fit; candidate > index; candidate--) {
                    if (breakBefore[candidate]) {
                        breakAt = candidate;
                        break;
                    }
                }
                int visualStart = index;
                int visualEnd;
                int nextStart;
                if (breakAt > index) {
                    visualEnd = breakAt;
                    nextStart = breakAt;
                } else {
                    // 在测量的范围内没有合法的中断机会：强制进行字素中断。
                    visualEnd = fit;
                    nextStart = fit;
                }
                while (visualEnd > visualStart && whitespace[visualEnd - 1]) {
                    visualEnd--;
                }
                if (visualEnd == visualStart) {
                    visualEnd = nextStart;
                }
                addVisualLine(visualStart, visualEnd);
                index = nextStart;
            }
        }

        private void collectClusters(int pStart, int pEnd) {
            clusterCount = 0;
            BitSet iteratorBreaks = new BitSet();
            if (pEnd > pStart) {
                BreakIterator iterator = BreakIterator.getLineInstance(Locale.ROOT);
                iterator.setText(text.substring(pStart, pEnd));
                for (int boundary = iterator.first(); boundary != BreakIterator.DONE; boundary = iterator.next()) {
                    if (boundary > 0) {
                        iteratorBreaks.set(boundary);
                    }
                }
            }
            for (int index = pStart; index < pEnd; ) {
                int clusterEnd = Graphemes.clusterEnd(text, index, pEnd);
                int cp = text.codePointAt(index);
                if (cp == '\r' || cp == '\t') {
                    cp = ' ';
                }
                String cluster = cp == ' ' && text.codePointCount(index, clusterEnd) == 1
                        ? " " : text.substring(index, clusterEnd);
                if (cp == '\t') {
                    cluster = " ";
                }
                if (cp < 0x20 && cp != ' ') {
                    // 忽略其他 C0 控制字符，同时保持源偏移量一致。
                    index = clusterEnd;
                    continue;
                }
                boolean isWhitespace = Character.isWhitespace(cp) || Character.isSpaceChar(cp);
                Resolved resolved = resolveCluster(cluster, pixelSize, style);
                float advance = resolved != null ? resolved.slot().advance() : 0.0f;
                addCluster(index, clusterEnd, resolved, advance, isWhitespace);
                index = clusterEnd;
            }
            int count = clusterCount;
            int previousCp = -1;
            boolean previousWhitespace = false;
            for (int i = 0; i < count; i++) {
                int currentCp = text.codePointAt(clusterStarts[i]);
                if (currentCp == '\t') {
                    currentCp = ' ';
                }
                boolean mayBreak = false;
                if (i > 0) {
                    boolean forbidden = Graphemes.isForbiddenLineStart(currentCp)
                            || Graphemes.isForbiddenLineEnd(previousCp);
                    if (!forbidden) {
                        int offset = clusterStarts[i] - pStart;
                        if (iteratorBreaks.get(offset)) {
                            mayBreak = true;
                        }
                        if (previousWhitespace && !whitespace[i]) {
                            mayBreak = true;
                        }
                        // 连续空格：在最后一个空格之后断行，不在第一个空格之前断行。
                        if (whitespace[i] && previousWhitespace) {
                            mayBreak = false;
                        }
                        if (Graphemes.isCjkBreakable(currentCp) || Graphemes.isCjkBreakable(previousCp)) {
                            mayBreak = true;
                        }
                    }
                }
                breakBefore[i] = mayBreak;
                previousCp = currentCp;
                previousWhitespace = whitespace[i];
            }
        }

        private void addCluster(int start, int end, Resolved resolved, float advance, boolean isWhitespace) {
            if (clusterCount == clusterStarts.length) {
                int newLength = clusterStarts.length * 2;
                clusterStarts = Arrays.copyOf(clusterStarts, newLength);
                clusterEnds = Arrays.copyOf(clusterEnds, newLength);
                clusterGlyphs = Arrays.copyOf(clusterGlyphs, newLength);
                clusterAdvances = Arrays.copyOf(clusterAdvances, newLength);
                breakBefore = Arrays.copyOf(breakBefore, newLength);
                whitespace = Arrays.copyOf(whitespace, newLength);
            }
            int index = clusterCount++;
            clusterStarts[index] = start;
            clusterEnds[index] = end;
            clusterGlyphs[index] = resolved;
            clusterAdvances[index] = advance;
            whitespace[index] = isWhitespace;
            breakBefore[index] = false;
        }

        private void addEmptyLine(int offset) {
            float top = lines.size() * lineStep();
            lines.add(new TextLayout.Line(
                    offset, offset, alignX(0.0f), top, top + metrics.ascent(), 0.0f, List.of()));
        }

        private void addVisualLine(int fromCluster, int toCluster) {
            float top = lines.size() * lineStep();
            float baseline = top + metrics.ascent();
            List<TextLayout.PlacedGlyph> glyphs = new ArrayList<>();
            float penX = 0.0f;
            for (int i = fromCluster; i < toCluster; i++) {
                Resolved resolved = clusterGlyphs[i];
                int start = clusterStarts[i];
                int end = clusterEnds[i];
                if (resolved == null) {
                    glyphs.add(new TextLayout.PlacedGlyph(start, end, text.substring(start, end),
                            null, null, penX, penX, 0.0f));
                    continue;
                }
                GlyphSlot slot = resolved.slot();
                float glyphX = penX + slot.bearingX();
                float glyphY = -slot.bearingY();
                glyphs.add(new TextLayout.PlacedGlyph(start, end, resolved.cluster(),
                        resolved.sourceId(), slot, penX, glyphX, glyphY));
                penX += slot.advance();
            }
            int lineStart = clusterStarts[fromCluster];
            int lineEnd = clusterEnds[toCluster - 1];
            lines.add(new TextLayout.Line(
                    lineStart, lineEnd, alignX(penX), top, baseline, penX, List.copyOf(glyphs)));
        }

        private float alignX(float lineWidth) {
            return switch (alignment) {
                case LEFT -> anchorX;
                case CENTER -> anchorX - lineWidth * 0.5f;
                case RIGHT -> anchorX - lineWidth;
            };
        }
    }
}
