package dev.modvoxel.client.ui;

/**
 * 共享 UI 管线使用的绘制顺序图层。较高的 {@link #zIndex()} 值绘制在顶部。
 *
 * <p>{@link UiOverlayComposer} 和 {@link UiHost} 实现这个顺序：基础 HUD 和附加 HUD 元素，模组 HUD 元素，界面背景和界面堆栈（模态稀松布在其模态界面下方），toast，工具提示，然后是 F3 调试覆盖。模组
 * HUD 元素使用 {@link #MOD_HUD}；界面-相对自定义控件在其所属的界面图层内绘制。</p>
 */
public enum UiLayer {
    HUD(100),
    MOD_HUD(200),
    SCREEN(300),
    MODAL_SCRIM(400),
    MODAL(500),
    TOAST(600),
    TOOLTIP(700),
    DEBUG(800);

    private final int zIndex;

    UiLayer(int zIndex) {
        this.zIndex = zIndex;
    }

    public int zIndex() {
        return zIndex;
    }
}
