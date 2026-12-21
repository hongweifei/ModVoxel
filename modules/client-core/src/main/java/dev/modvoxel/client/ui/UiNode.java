package dev.modvoxel.client.ui;

import dev.modvoxel.client.text.TextInputEvent;

import java.util.List;
import java.util.Objects;

/**
 * 保留模式控件树的基类。控件是 {@link UiScreen} 拥有的可变值对象：更改状态标记拥有的界面脏，这会重建树。布局在 {@link #measure(UiLayoutContext, float, float)} 和 {@link #arrange(UiLayoutContext, UiRect)}
 * 上运行；绘画是通过 {@link #draw(UiPainter)} 进行的；通过指针、按键、文本和激活挂钩进行交互。所有尺寸均采用虚拟 UI 单位。
 *
 * <p>动画进度值（{@link #hoverProgress()}、{@link #pressProgress()}、{@link #focusProgress()}）由主机按固定时间步长推进，并在启用减少运动时绕过。控件可以使用它们来实现平滑的悬停/按下/聚焦反馈而无需分配。</p>
 */
public abstract class UiNode {

    private UiNode parent;
    private UiRect bounds = UiRect.EMPTY;
    private boolean visible = true;
    private boolean enabled = true;
    private String id = "";
    private String tooltip = "";
    private String tooltipTitle = "";
    private UiIcon tooltipIcon;
    private String disabledReason = "";
    private String accessibilityLabel = "";
    private String accessibilityRole = "";

    private float preferredWidth = Float.NaN;
    private float preferredHeight = Float.NaN;
    private float minWidth = 0.0f;
    private float minHeight = 0.0f;
    private float maxWidth = Float.POSITIVE_INFINITY;
    private float maxHeight = Float.POSITIVE_INFINITY;
    private float grow = 0.0f;
    private boolean stretch = false;

    private float hoverProgress;
    private float pressProgress;
    private float focusProgress;
    private Runnable invalidator;

    protected UiNode() {
    }

    // ------------------------------------------------------------------ 配置（流畅）

    public UiNode id(String value) {
        this.id = value == null ? "" : value;
        return this;
    }

    public UiNode tooltip(String value) {
        this.tooltip = value == null ? "" : value;
        return this;
    }

    /** 可选的粗体标题显示在工具提示文本上方（物品名称，操作标题）。 */
    public UiNode tooltipTitle(String value) {
        this.tooltipTitle = value == null ? "" : value;
        return this;
    }

    /** 工具提示标题旁边显示的可选图标位图。 */
    public UiNode tooltipIcon(UiIcon value) {
        this.tooltipIcon = value;
        return this;
    }

    public String tooltipTitle() {
        return tooltipTitle;
    }

    public UiIcon tooltipIcon() {
        return tooltipIcon;
    }

    /** 控件禁用时宣布的工具提示/原因。 */
    public UiNode disabledReason(String value) {
        this.disabledReason = value == null ? "" : value;
        return this;
    }

    public UiNode accessibility(String role, String label) {
        this.accessibilityRole = role == null ? "" : role;
        this.accessibilityLabel = label == null ? "" : label;
        return this;
    }

    public UiNode width(float value) {
        this.preferredWidth = value;
        return this;
    }

    public UiNode height(float value) {
        this.preferredHeight = value;
        return this;
    }

    public UiNode size(float newWidth, float newHeight) {
        this.preferredWidth = newWidth;
        this.preferredHeight = newHeight;
        return this;
    }

    public UiNode minWidth(float value) {
        this.minWidth = Math.max(0.0f, value);
        return this;
    }

    public UiNode minHeight(float value) {
        this.minHeight = Math.max(0.0f, value);
        return this;
    }

    public UiNode maxWidth(float value) {
        this.maxWidth = Math.max(0.0f, value);
        return this;
    }

    public UiNode maxHeight(float value) {
        this.maxHeight = Math.max(0.0f, value);
        return this;
    }

    /** 用于在行/列容器中分配额外主轴空间的权重。 */
    public UiNode grow(float weight) {
        this.grow = Math.max(0.0f, weight);
        return this;
    }

    /** 排列时，沿容器的横轴拉伸。 */
    public UiNode stretch(boolean value) {
        this.stretch = value;
        return this;
    }

    public UiNode stretch() {
        return stretch(true);
    }

    public UiNode enabled(boolean value) {
        this.enabled = value;
        return this;
    }

    public UiNode enabled(boolean value, String reason) {
        this.enabled = value;
        if (!value) {
            this.disabledReason = reason == null ? "" : reason;
        }
        return this;
    }

    public UiNode visible(boolean value) {
        this.visible = value;
        return this;
    }

    // ------------------------------------------------------------------ 访问器

    public String id() {
        return id;
    }

    public UiNode parent() {
        return parent;
    }

    public UiRect bounds() {
        return bounds;
    }

    public boolean visible() {
        return visible;
    }

    public boolean enabled() {
        return enabled;
    }

    public String tooltip() {
        return tooltip;
    }

    public String disabledReason() {
        return disabledReason;
    }

    public String accessibilityLabel() {
        return accessibilityLabel;
    }

    public String accessibilityRole() {
        return accessibilityRole;
    }

    public float preferredWidth() {
        return preferredWidth;
    }

    public float preferredHeight() {
        return preferredHeight;
    }

    public float minWidth() {
        return minWidth;
    }

    public float minHeight() {
        return minHeight;
    }

    public float maxWidth() {
        return maxWidth;
    }

    public float maxHeight() {
        return maxHeight;
    }

    public float grow() {
        return grow;
    }

    public boolean isStretch() {
        return stretch;
    }

    public boolean hasFixedWidth() {
        return !Float.isNaN(preferredWidth);
    }

    public boolean hasFixedHeight() {
        return !Float.isNaN(preferredHeight);
    }

    public float hoverProgress() {
        return hoverProgress;
    }

    public float pressProgress() {
        return pressProgress;
    }

    public float focusProgress() {
        return focusProgress;
    }

    //  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  树

    /** 按照绘画/命中测试顺序引导孩子（后来的孩子在上面）。 */
    public List<UiNode> children() {
        return List.of();
    }

    /** 当子项必须被剪裁到此节点的边界（滚动视口）时为 true。 */
    public boolean clipsChildren() {
        return false;
    }

    /**
     * 此节点拥有的可选弹出叠加层（例如打开的下拉列表）。主机将其绘制在完整的界面树之上，并在没有祖先滚动剪切的情况下对其进行命中测试。
     */
    public UiNode popupOverlay() {
        return null;
    }

    /** 关闭打开的弹出窗口覆盖；当状态改变时返回 true。 */
    public boolean dismissOverlay() {
        return false;
    }

    /** 当节点可以接收键盘焦点时为 true。 */
    public boolean focusable() {
        return false;
    }

    /** 当节点接受鼠标/触摸输入时为真。 */
    public boolean interactive() {
        return false;
    }

    /** 用于命中测试的结构边界（例如滚动内容延伸到其剪辑之外）。 */
    public UiRect interactiveBounds() {
        return bounds;
    }

    void setParent(UiNode newParent) {
        this.parent = newParent;
    }

    /** 绑定所属主机的布局失效回调（在布局期间设置，不在帧期间设置）。 */
    final void bindInvalidator(Runnable callback) {
        this.invalidator = callback;
    }

    /** 标记所属主机的布局脏（滚动位置、弹出窗口打开状态等）。 */
    protected final void invalidateLayout() {
        if (invalidator != null) {
            invalidator.run();
        }
    }

    protected final void setBounds(UiRect newBounds) {
        this.bounds = Objects.requireNonNull(newBounds, "bounds");
    }

    // ------------------------------------------------------------------ 布局 & 油漆

    /** 计算可用虚拟空间内所需的大小。 */
    public abstract UiSize measure(UiLayoutContext ctx, float availableWidth, float availableHeight);

    /** 分配最终边界并布置所有子项。 */
    public void arrange(UiLayoutContext ctx, UiRect newBounds) {
        setBounds(applySizeConstraints(ctx, newBounds));
    }

    /** 把这个节点和孩子们画进画家里。 */
    public abstract void draw(UiPainter painter);

    /** 通过最小/最大/首选约束来限制尺寸。 */
    protected final UiSize clampSize(float measuredWidth, float measuredHeight) {
        float width = Float.isNaN(preferredWidth) ? measuredWidth : preferredWidth;
        float height = Float.isNaN(preferredHeight) ? measuredHeight : preferredHeight;
        width = Math.max(minWidth, Math.min(maxWidth, Math.max(0.0f, width)));
        height = Math.max(minHeight, Math.min(maxHeight, Math.max(0.0f, height)));
        return new UiSize(width, height);
    }

    /** 将最小/最大/首选尺寸应用于排列的矩形，同时保持位置。 */
    protected final UiRect applySizeConstraints(UiLayoutContext ctx, UiRect rect) {
        float width = rect.width();
        float height = rect.height();
        if (!Float.isNaN(preferredWidth) && grow <= 0.0f) {
            width = preferredWidth;
        }
        if (!Float.isNaN(preferredHeight) && grow <= 0.0f) {
            height = preferredHeight;
        }
        width = Math.max(minWidth, Math.min(maxWidth, width));
        height = Math.max(minHeight, Math.min(maxHeight, height));
        return new UiRect(rect.x(), rect.y(), width, height);
    }

    /** 容器使用的助手：解析子项的横轴放置宽度。 */
    protected static float alignedCrossSize(UiNode child, float measured, float available, UiAlign align) {
        if (align == UiAlign.STRETCH || child.isStretch()) {
            return available;
        }
        if (child.hasFixedWidth()) {
            return Math.min(available, child.preferredWidth());
        }
        return Math.min(available, measured);
    }

    //  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  相互作用

    /**
     * 指针事件路由至此节点（在活动节点上按下/移动/释放，滚轮冒泡）。
     *
     * @return true 当节点捕获指针/消耗事件时
     */
    public boolean onPointer(UiPointerEvent event) {
        return false;
    }

    /** 在节点受到压力后，要求释放。 */
    public boolean onClick(UiPointerEvent event) {
        return false;
    }

    /**
     * 当第二次点击快速落在同一个节点上时，调用此方法，不调用 {@link #onClick(UiPointerEvent)}。处理双击时返回 true（抑制普通点击）。
     */
    public boolean onDoubleClick(UiPointerEvent event) {
        return false;
    }

    /** 键盘事件传递到聚焦的节点或捕获按键时。 */
    public boolean onKey(UiKeyEvent event) {
        return false;
    }

    /** 文本/IME 事件传递到焦点节点。 */
    public boolean onTextInput(TextInputEvent event) {
        return false;
    }

    /** 按钮的键盘激活（Enter/Space）回退和切换。 */
    public boolean onActivate() {
        return onClick(UiPointerEvent.press(bounds.centerX(), bounds.centerY(),
                UiPointerEvent.Button.LEFT, false, false, false));
    }

    /** 当可滚动祖先应该接收针对此节点的轮子事件时为真。 */
    public boolean scrollable() {
        return false;
    }

    //  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  动画片

    final void advanceInteraction(UiNode hovered, UiNode pressed, UiNode focused, float dt, boolean reducedMotion) {
        hoverProgress = approach(hoverProgress, this == hovered ? 1.0f : 0.0f, dt, reducedMotion, 0.018f);
        pressProgress = approach(pressProgress, this == pressed ? 1.0f : 0.0f, dt, reducedMotion, 0.03f);
        focusProgress = approach(focusProgress, this == focused ? 1.0f : 0.0f, dt, reducedMotion, 0.025f);
        for (UiNode child : children()) {
            child.advanceInteraction(hovered, pressed, focused, dt, reducedMotion);
        }
    }

    private static float approach(float current, float target, float dt, boolean reducedMotion, float speed) {
        if (reducedMotion) {
            return target;
        }
        if (current < target) {
            return Math.min(target, current + dt / speed);
        }
        if (current > target) {
            return Math.max(target, current - dt / speed);
        }
        return current;
    }

    /** 重置瞬时交互进度（重建节点时使用）。 */
    final void resetInteraction() {
        hoverProgress = 0.0f;
        pressProgress = 0.0f;
        focusProgress = 0.0f;
    }

    /** 简化的进度助手可实现流畅的状态视觉效果。 */
    protected static float ease(float linear) {
        float t = Math.max(0.0f, Math.min(1.0f, linear));
        return t * t * (3.0f - 2.0f * t);
    }
}
