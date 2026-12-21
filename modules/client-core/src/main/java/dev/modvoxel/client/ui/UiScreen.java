package dev.modvoxel.client.ui;

import java.util.Objects;

/**
 * 保留模式界面：拥有由 {@link #build()} 和生命周期回调构建的控件树。界面是平台中立的并且无头可测试；主机将它们附加到堆栈，驱动布局、焦点、输入、动画和绘画，并调用 {@link #onOpen()}/{@link #onClose()}。
 *
 * <p>当界面状态更改（选项卡切换、对话框打开、模型更新）时，{@link #rebuild()} 重新运行 {@link #build()}。界面模型和回调存在于界面实例上，因此它们可以在重建和视口更改中幸存下来。</p>
 */
public abstract class UiScreen {

    private final String id;
    private final boolean modal;
    private UiHost host;
    private UiNode root;
    private float openProgress;
    private boolean closing;

    protected UiScreen(String id) {
        this(id, false);
    }

    protected UiScreen(String id, boolean modal) {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("Screen id must not be blank");
        }
        this.id = id;
        this.modal = modal;
    }

    public final String id() {
        return id;
    }

    /** 模态界面变暗，方块其下方的界面并捕获焦点。 */
    public final boolean modal() {
        return modal;
    }

    /**
     * 绘制自己的不透明背景的完整界面页面。主机会跳过最顶层不透明界面下面的所有界面，因此堆叠的页面永远不会相互渗透；不透明页面上方的模态对话框仍然使用强力稀松布覆盖该页面。
     */
    public boolean opaque() {
        return false;
    }

    /** 当界面的 {@link #onBack()} 下降时，Esc/back 是否可以弹出这个界面。 */
    public boolean closable() {
        return true;
    }

    public final UiHost host() {
        return host;
    }

    public final UiNode root() {
        return root;
    }

    public final float openProgress() {
        return openProgress;
    }

    final void setOpenProgress(float value) {
        this.openProgress = Math.max(0.0f, Math.min(1.0f, value));
    }

    final boolean closing() {
        return closing;
    }

    final void setClosing(boolean value) {
        this.closing = value;
    }

    /** 为当前界面状态构建控件树。 */
    protected abstract UiNode build();

    /** 当界面打开时应接收焦点的节点的可选 ID。 */
    public String initialFocusId() {
        return "";
    }

    /** 在主机附加界面后调用一次。 */
    public void onOpen() {
    }

    /** 当界面开始关闭时调用（立即弹出）。 */
    public void onClose() {
    }

    /**
     * 在界面级别处理后退/Esc 键。
     *
     * @return 当界面消耗它时 true（例如，关闭内部下拉菜单）
     */
    public boolean onBack() {
        return false;
    }

    /** 处理键盘事件不被聚焦的节点消耗。 */
    public boolean onKey(UiHost host, UiKeyEvent event) {
        return false;
    }

    /** 在控件树下方绘制界面背景（稀松布、渐变、环境背景）。 */
    public void drawBackdrop(UiPainter painter) {
        // 默认：无背景。莫代尔界面获得主机绘制的稀松布。
    }

    /** 不透明的全界面页面背景源自主题标记（从不硬编码颜色）。 */
    protected static void drawPageBackdrop(UiPainter painter) {
        UiTheme theme = painter.theme();
        UiViewport viewport = painter.viewport();
        UiTheme.Palette palette = theme.palette();
        UiRect canvas = viewport.canvas();
        int top = UiColors.mix(palette.surfaceSunken(), palette.surface(), 0.35f);
        int bottom = palette.surface();
        if (theme.highContrast()) {
            painter.fill(canvas, palette.surface(), 1.0f);
            return;
        }
        painter.gradient(canvas, top, bottom, 1.0f, 1.0f);
    }

    /** 从主题标记中绘制标准分层稀松布（暗色+深色顶部/底部+边缘晕影）。 */
    protected static void drawScrim(UiPainter painter, float alphaScale) {
        UiTheme theme = painter.theme();
        UiViewport viewport = painter.viewport();
        UiRect canvas = viewport.canvas();
        float alpha = theme.elevation().scrimAlpha() * alphaScale;
        painter.fill(canvas, theme.palette().scrim(), alpha * 0.82f);
    }

    final void attach(UiHost newHost) {
        this.host = Objects.requireNonNull(newHost, "host");
        rebuild();
        onOpen();
    }

    /** 重建控件树；主机通过 id 重新布局并恢复焦点。 */
    public final void rebuild() {
        if (host == null) {
            root = build();
            return;
        }
        root = build();
        host.screenRebuilt(this);
    }

    /** 在不通知主机的情况下重建（由主机本身使用）。 */
    final void rebuildInternal() {
        root = build();
    }
}
