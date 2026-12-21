package dev.modvoxel.client.render;

import dev.modvoxel.client.ui.UiCanvas;
import dev.modvoxel.render.mesh.MeshBuffer;

import java.util.Arrays;

/**
 * 可重复使用的 UI 覆盖画布和 per-帧-槽位缓存用于静态 {@link HudOverlaySource} 输出。文本页面遮罩让缓存的帧仅重绘绘制时存在的文本网格。
 */
final class SceneOverlayCache {

    record CachedOverlay(MeshBuffer buffer, int textPageLimit, long textPageMask) {
    }

    private final long[] slotVersions;
    private final MeshBuffer[] slotBuffers;
    private final int[] slotTextPageLimits;
    private final long[] slotTextPageMasks;
    private long cachedVersion = Long.MIN_VALUE;
    private int cachedWidth = -1;
    private int cachedHeight = -1;
    private UiCanvas canvas;

    SceneOverlayCache(int slots) {
        this.slotVersions = new long[slots];
        this.slotBuffers = new MeshBuffer[slots];
        this.slotTextPageLimits = new int[slots];
        this.slotTextPageMasks = new long[slots];
        Arrays.fill(slotVersions, Long.MIN_VALUE);
    }

    /** 当覆盖版本、帧缓冲区大小或静态/动态模式更改时，缓存无效。 */
    void prepareVersion(boolean cacheable, long overlayVersion, int width, int height) {
        if (cacheable) {
            if (overlayVersion != cachedVersion || width != cachedWidth || height != cachedHeight) {
                invalidateAll();
                cachedVersion = overlayVersion;
                cachedWidth = width;
                cachedHeight = height;
            }
        } else if (cachedVersion != Long.MIN_VALUE || cachedWidth != -1 || cachedHeight != -1) {
            invalidateAll();
            cachedVersion = Long.MIN_VALUE;
            cachedWidth = -1;
            cachedHeight = -1;
        }
    }

    boolean hasCached(int slot, long overlayVersion) {
        return slotVersions[slot] == overlayVersion;
    }

    CachedOverlay cached(int slot) {
        return new CachedOverlay(
                slotBuffers[slot], slotTextPageLimits[slot], slotTextPageMasks[slot]);
    }

    void store(int slot, long overlayVersion, MeshBuffer buffer, int textPageLimit, long textPageMask) {
        slotVersions[slot] = overlayVersion;
        slotBuffers[slot] = buffer;
        slotTextPageLimits[slot] = textPageLimit;
        slotTextPageMasks[slot] = textPageMask;
    }

    UiCanvas canvas(int width, int height) {
        if (canvas == null || canvas.width() != width || canvas.height() != height) {
            canvas = new UiCanvas(width, height);
        } else {
            canvas.reset();
        }
        return canvas;
    }

    void invalidateAll() {
        Arrays.fill(slotVersions, Long.MIN_VALUE);
        Arrays.fill(slotBuffers, null);
        Arrays.fill(slotTextPageLimits, 0);
        Arrays.fill(slotTextPageMasks, 0L);
    }
}
