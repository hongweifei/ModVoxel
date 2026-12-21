package dev.modvoxel.client.ui;

import java.util.Objects;

/**
 * 拥有主机的运行时环境和生命周期标志：主题、区域设置、视口、文本渲染器、声音挂钩、简化运动模式、动画时钟和布局失效状态。界面和覆盖层仍然由 {@link UiHost}
 * 协调，这通过这些方法改变了这个状态。
 */
final class UiHostEnvironment {

    private UiTheme theme;
    private UiStrings strings;
    private UiViewport viewport;
    private TextRenderer textRenderer;
    private UiSoundSink soundSink;
    private boolean reducedMotion;

    private float clock;
    private float accumulator;
    private boolean layoutDirty = true;
    private boolean pendingViewportRebuild;

    UiHostEnvironment(UiTheme theme, UiViewport viewport, UiStrings strings) {
        this.theme = Objects.requireNonNull(theme, "theme");
        this.viewport = Objects.requireNonNull(viewport, "viewport");
        this.strings = strings == null ? UiStrings.english() : strings;
    }

    UiTheme theme() {
        return theme;
    }

    boolean setTheme(UiTheme newTheme) {
        Objects.requireNonNull(newTheme, "theme");
        if (theme.equals(newTheme)) {
            return false;
        }
        this.theme = newTheme;
        layoutDirty = true;
        return true;
    }

    UiStrings strings() {
        return strings;
    }

    boolean setStrings(UiStrings newStrings) {
        Objects.requireNonNull(newStrings, "strings");
        if (strings.languageCode().equals(newStrings.languageCode()) && strings == newStrings) {
            return false;
        }
        boolean changed = strings != newStrings;
        strings = newStrings;
        if (changed) {
            layoutDirty = true;
        }
        return changed;
    }

    UiViewport viewport() {
        return viewport;
    }

    boolean setViewport(UiViewport newViewport) {
        Objects.requireNonNull(newViewport, "viewport");
        if (viewport.equals(newViewport)) {
            return false;
        }
        this.viewport = newViewport;
        return true;
    }

    TextRenderer textRenderer() {
        return textRenderer;
    }

    boolean setTextRenderer(TextRenderer newRenderer) {
        if (this.textRenderer == newRenderer) {
            return false;
        }
        this.textRenderer = newRenderer;
        layoutDirty = true;
        return true;
    }

    UiSoundSink soundSink() {
        return soundSink;
    }

    void setSoundSink(UiSoundSink newSoundSink) {
        this.soundSink = newSoundSink;
    }

    void emitSound(UiSound sound, UiNode source) {
        if (soundSink != null) {
            soundSink.play(sound, source);
        }
    }

    boolean reducedMotion() {
        return reducedMotion;
    }

    void setReducedMotion(boolean value) {
        this.reducedMotion = value;
    }

    float clock() {
        return clock;
    }

    void advanceClock(float dt) {
        clock += dt;
    }

    float accumulator() {
        return accumulator;
    }

    void addAccumulator(float dt) {
        accumulator += dt;
    }

    void setAccumulator(float value) {
        accumulator = value;
    }

    boolean layoutDirty() {
        return layoutDirty;
    }

    void markLayoutDirty() {
        layoutDirty = true;
    }

    void clearLayoutDirty() {
        layoutDirty = false;
    }

    boolean pendingViewportRebuild() {
        return pendingViewportRebuild;
    }

    void setPendingViewportRebuild(boolean value) {
        pendingViewportRebuild = value;
    }
}
