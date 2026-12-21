package dev.modvoxel.client.text;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * 用于每个代码点回退的 {@link GlyphSource} 的有序列表。第一个源是提供线度量的主要面；后来的资料来源涵盖了主要语言没有的文字（例如韩语或中文优先的主要面孔旁边的符号）。
 */
public final class FontCatalog {

    private final List<GlyphSource> sources;

    public FontCatalog(List<GlyphSource> sources) {
        Objects.requireNonNull(sources, "sources");
        if (sources.isEmpty()) {
            throw new IllegalArgumentException("FontCatalog requires at least one glyph source");
        }
        List<GlyphSource> copy = new ArrayList<>(sources.size());
        for (GlyphSource source : sources) {
            copy.add(Objects.requireNonNull(source, "source"));
        }
        this.sources = List.copyOf(copy);
    }

    public static FontCatalog of(GlyphSource... sources) {
        return new FontCatalog(List.of(sources));
    }

    public List<GlyphSource> sources() {
        return sources;
    }

    public GlyphSource primary() {
        return sources.get(0);
    }

    /** 第一个面部覆盖 {@code codePoint} 的来源，或者当没有人覆盖时 {@code null}。 */
    public GlyphSource resolve(int codePoint) {
        for (GlyphSource source : sources) {
            if (source.covers(codePoint)) {
                return source;
            }
        }
        return null;
    }

    /** 通过 {@link GlyphSource#id()} 或 {@code null} 查找来源。 */
    public GlyphSource byId(String id) {
        for (GlyphSource source : sources) {
            if (source.id().equals(id)) {
                return source;
            }
        }
        return null;
    }
}
