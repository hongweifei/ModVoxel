package dev.modvoxel.client.text;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * CPU 侧动态字形图集：货架包装的 R8 页面（默认 1024x1024，每个字形周围填充 2 像素），部分 GPU 上传和有限页面计数的脏矩形跟踪。
 *
 * <p>打包状态由 {@link GlyphKey}（源 ID、字素簇、光栅像素大小、粗体和斜体标志）作为键控。页面延迟分配最多 {@link #DEFAULT_MAX_PAGES}。当所有页面都已满并且没有帧正在构建时（{@link #beginFrame()}。。{@link #endFrame()}），图集重置并重用页面 0；当前帧内构建的网格引用的字形永远不会被驱逐。页面像素 {@code (0,0)} 保留为不透明的白色纹理像素，用于通过文本管线绘制的实体装饰（选择、插入符号、下划线）。</p>
 */
public final class GlyphAtlas {

    public static final int DEFAULT_PAGE_SIZE = 1024;
    public static final int PADDING = 2;
    public static final int DEFAULT_MAX_PAGES = 8;

    /** 光栅化字形的稳定缓存键。 */
    public record GlyphKey(String sourceId, String cluster, int pixelSize, boolean bold, boolean italic) {
        public GlyphKey {
            Objects.requireNonNull(sourceId, "sourceId");
            Objects.requireNonNull(cluster, "cluster");
        }
    }

    /** 自最后一个 {@link #consumeDirty()} 以来，一页上的像素边界框发生了变化。 */
    public record DirtyRect(int page, int x, int y, int width, int height) {
    }

    private static final class Page {
        final byte[] pixels;
        int shelfX;
        int shelfY = 1; // 第 0 行将保留的白色纹理元素保存在（0,0）
        int shelfHeight;
        boolean dirty;
        int dirtyMinX;
        int dirtyMinY;
        int dirtyMaxX;
        int dirtyMaxY;

        Page(int pageSize) {
            this.pixels = new byte[pageSize * pageSize];
            this.pixels[0] = (byte) 0xFF;
            markDirty(0, 0, pageSize, pageSize);
        }

        void markDirty(int x, int y, int width, int height) {
            if (!dirty) {
                dirty = true;
                dirtyMinX = x;
                dirtyMinY = y;
                dirtyMaxX = x + width;
                dirtyMaxY = y + height;
            } else {
                dirtyMinX = Math.min(dirtyMinX, x);
                dirtyMinY = Math.min(dirtyMinY, y);
                dirtyMaxX = Math.max(dirtyMaxX, x + width);
                dirtyMaxY = Math.max(dirtyMaxY, y + height);
            }
        }
    }

    private final int pageSize;
    private final int padding;
    private final int maxPages;
    private final List<Page> pages = new ArrayList<>();
    private final Map<GlyphKey, GlyphSlot> slots = new HashMap<>();
    private final Set<GlyphKey> missing = new HashSet<>();
    private boolean frameActive;
    private int resets;

    public GlyphAtlas() {
        this(DEFAULT_PAGE_SIZE, PADDING, DEFAULT_MAX_PAGES);
    }

    public GlyphAtlas(int pageSize, int padding, int maxPages) {
        if (pageSize < 16 || pageSize > 8192) {
            throw new IllegalArgumentException("Atlas page size must be in [16, 8192], got " + pageSize);
        }
        if (padding < 0 || padding > 16) {
            throw new IllegalArgumentException("Atlas padding must be in [0, 16], got " + padding);
        }
        if (maxPages < 1 || maxPages > 32) {
            throw new IllegalArgumentException("Atlas max pages must be in [1, 32], got " + maxPages);
        }
        this.pageSize = pageSize;
        this.padding = padding;
        this.maxPages = maxPages;
    }

    public int pageSize() {
        return pageSize;
    }

    public int padding() {
        return padding;
    }

    public int maxPages() {
        return maxPages;
    }

    public int pageCount() {
        return pages.size();
    }

    /** 由于所有页面已满而重置图集的次数。 */
    public int resets() {
        return resets;
    }

    public int cachedGlyphCount() {
        return slots.size();
    }

    /** 保留的白色纹理元素的归一化 U 坐标（文本中的实心四边形网格）。 */
    public float whiteU() {
        return 0.5f / pageSize;
    }

    public float whiteV() {
        return 0.5f / pageSize;
    }

    /** 标记帧的开始；从现在开始分配的字形槽位不会被驱逐。 */
    public void beginFrame() {
        frameActive = true;
    }

    /** 标记帧的结束；现在可以在下一次分配时重置完整的图集。 */
    public void endFrame() {
        frameActive = false;
    }

    public boolean isFrameActive() {
        return frameActive;
    }

    /**
     * 页面 R8 覆盖像素的只读视图（行主，左上角原点）。调用者不得改变返回的数组。用于零拷贝整页 GPU 上传。
     */
    public byte[] pagePixelsUnsafe(int page) {
        return pages.get(page).pixels;
    }

    /** 返回一页像素的副本。 */
    public byte[] pagePixels(int page) {
        return pages.get(page).pixels.clone();
    }

    /** 将脏矩形的像素逐行复制到紧密排列的数组中。 */
    public byte[] copyRegion(DirtyRect rect) {
        validateRegion(rect.page(), rect.x(), rect.y(), rect.width(), rect.height());
        byte[] out = new byte[rect.width() * rect.height()];
        copyRegionInto(rect.page(), rect.x(), rect.y(), rect.width(), rect.height(), out);
        return out;
    }

    /**
     * 将一个矩形复制到 {@code target} 而不进行分配。{@code target.length} 必须至少为 {@code width * height}。
     */
    public void copyRegionInto(int pageIndex, int x, int y, int width, int height, byte[] target) {
        validateRegion(pageIndex, x, y, width, height);
        if (target == null || target.length < width * height) {
            throw new IllegalArgumentException(
                    "Target buffer must hold at least " + (width * height) + " bytes");
        }
        Page page = pages.get(pageIndex);
        for (int row = 0; row < height; row++) {
            System.arraycopy(page.pixels, (y + row) * pageSize + x,
                    target, row * width, width);
        }
    }

    private void validateRegion(int pageIndex, int x, int y, int width, int height) {
        if (pageIndex < 0 || pageIndex >= pages.size()) {
            throw new IllegalArgumentException("Invalid glyph atlas page " + pageIndex);
        }
        if (x < 0 || y < 0 || width <= 0 || height <= 0
                || x + width > pageSize || y + height > pageSize) {
            throw new IllegalStateException(
                    "Invalid dirty rect (" + x + "," + y + " " + width + "x" + height
                            + ") for " + pageSize + "x" + pageSize + " atlas");
        }
    }

    /** 返回并清除合并的脏矩形（每页最多一个边界框）。 */
    public List<DirtyRect> consumeDirty() {
        List<DirtyRect> result = new ArrayList<>();
        for (int index = 0; index < pages.size(); index++) {
            Page page = pages.get(index);
            if (!page.dirty) {
                continue;
            }
            result.add(new DirtyRect(index, page.dirtyMinX, page.dirtyMinY,
                    page.dirtyMaxX - page.dirtyMinX, page.dirtyMaxY - page.dirtyMinY));
            page.dirty = false;
        }
        return result;
    }

    /**
     * 返回并清除脏矩形到 {@code out} 作为按页顺序的五个整数 {@code (page, x, y, width, height)} 组。返回写入的矩形数量。
     */
    public int consumeDirtyInto(int[] out) {
        if (out == null) {
            throw new IllegalArgumentException("Dirty output buffer must not be null");
        }
        int count = 0;
        for (int index = 0; index < pages.size(); index++) {
            Page page = pages.get(index);
            if (!page.dirty) {
                continue;
            }
            int offset = count * 5;
            if (offset + 5 > out.length) {
                throw new IllegalArgumentException("Dirty output buffer is too small");
            }
            out[offset] = index;
            out[offset + 1] = page.dirtyMinX;
            out[offset + 2] = page.dirtyMinY;
            out[offset + 3] = page.dirtyMaxX - page.dirtyMinX;
            out[offset + 4] = page.dirtyMaxY - page.dirtyMinY;
            page.dirty = false;
            count++;
        }
        return count;
    }

    /**
     * 解析（并在首次使用时光栅化）字形为 {@code cluster}。当源无法栅格化簇时返回 {@code null}。
     */
    public GlyphSlot glyph(GlyphSource source, String cluster, int pixelSize, boolean bold, boolean italic) {
        Objects.requireNonNull(source, "source");
        Objects.requireNonNull(cluster, "cluster");
        if (pixelSize < 1) {
            throw new IllegalArgumentException("pixelSize must be positive");
        }
        GlyphKey key = new GlyphKey(source.id(), cluster, pixelSize, bold, italic);
        GlyphSlot cached = slots.get(key);
        if (cached != null) {
            return cached;
        }
        if (missing.contains(key)) {
            return null;
        }
        GlyphBitmap bitmap = source.rasterize(cluster, pixelSize, bold, italic);
        if (bitmap == null) {
            missing.add(key);
            return null;
        }
        GlyphSlot slot;
        if (bitmap.width() == 0 || bitmap.height() == 0) {
            slot = new GlyphSlot(-1, 0, 0, 0, 0, 0f, 0f, 0f, 0f, 0, 0, bitmap.advance());
        } else {
            slot = pack(key, bitmap);
        }
        slots.put(key, slot);
        return slot;
    }

    private GlyphSlot pack(GlyphKey key, GlyphBitmap bitmap) {
        if (bitmap.width() + padding * 2 > pageSize || bitmap.height() + padding * 2 > pageSize) {
            throw new IllegalStateException(
                    "Glyph '" + key.cluster() + "' (" + bitmap.width() + "x" + bitmap.height()
                            + ") is larger than atlas page " + pageSize);
        }
        int allocWidth = bitmap.width() + padding * 2;
        int allocHeight = bitmap.height() + padding * 2;
        Placement placement = place(allocWidth, allocHeight);
        if (placement == null) {
            if (frameActive) {
                throw new IllegalStateException(
                        "Glyph atlas exhausted " + maxPages + " pages during an active frame");
            }
            resetInternal();
            placement = place(allocWidth, allocHeight);
            if (placement == null) {
                throw new IllegalStateException("Glyph atlas page cannot fit glyph '" + key.cluster() + "'");
            }
        }
        int pageIndex = placement.page();
        Page page = pages.get(pageIndex);
        int gx = placement.x() + padding;
        int gy = placement.y() + padding;
        byte[] alpha = bitmap.alpha();
        for (int row = 0; row < bitmap.height(); row++) {
            System.arraycopy(alpha, row * bitmap.width(), page.pixels,
                    (gy + row) * pageSize + gx, bitmap.width());
        }
        page.markDirty(gx, gy, bitmap.width(), bitmap.height());
        float inv = 1.0f / pageSize;
        return new GlyphSlot(
                pageIndex, gx, gy, bitmap.width(), bitmap.height(),
                gx * inv, gy * inv, (gx + bitmap.width()) * inv, (gy + bitmap.height()) * inv,
                bitmap.bearingX(), bitmap.bearingY(), bitmap.advance());
    }

    private record Placement(int page, int x, int y) {
    }

    private Placement place(int width, int height) {
        for (int index = 0; index < pages.size(); index++) {
            Page page = pages.get(index);
            if (page.shelfX + width > pageSize) {
                page.shelfY += page.shelfHeight;
                page.shelfX = 0;
                page.shelfHeight = 0;
            }
            if (page.shelfX + width <= pageSize && page.shelfY + height <= pageSize) {
                int x = page.shelfX;
                int y = page.shelfY;
                page.shelfX += width;
                page.shelfHeight = Math.max(page.shelfHeight, height);
                return new Placement(index, x, y);
            }
        }
        if (pages.size() >= maxPages) {
            return null;
        }
        Page page = new Page(pageSize);
        pages.add(page);
        page.shelfX = width;
        page.shelfHeight = height;
        return new Placement(pages.size() - 1, 0, 1);
    }

    private void resetInternal() {
        resets++;
        slots.clear();
        missing.clear();
        for (Page page : pages) {
            Arrays.fill(page.pixels, (byte) 0);
            page.pixels[0] = (byte) 0xFF;
            page.shelfX = 0;
            page.shelfY = 1;
            page.shelfHeight = 0;
            page.dirty = false;
            page.markDirty(0, 0, pageSize, pageSize);
        }
    }

    /** 删除所有缓存的字形并清除现有页面，将它们标记为脏页面。 */
    public void reset() {
        if (frameActive) {
            throw new IllegalStateException("Cannot reset the glyph atlas while a frame is active");
        }
        resetInternal();
    }
}
