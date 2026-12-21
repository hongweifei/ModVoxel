package dev.modvoxel.client.ui;

import dev.modvoxel.client.text.TextAlignment;
import dev.modvoxel.client.text.TextStyle;

import java.util.Objects;

/**
 * 测量/布局期间，只读上下文可供控件使用。文本测量采用与绘画相同的 Unicode {@link TextRenderer} 和主题排版，因此布局匹配每个比例的渲染。当未附加渲染器时（仅构建实体覆盖），确定性度量估计可保持布局稳定，而无需分配字体图集。
 */
public final class UiLayoutContext {

    private final UiTheme theme;
    private final UiViewport viewport;
    private final UiStrings strings;
    private final TextRenderer text;

    public UiLayoutContext(UiTheme theme, UiViewport viewport, UiStrings strings, TextRenderer text) {
        this.theme = Objects.requireNonNull(theme, "theme");
        this.viewport = Objects.requireNonNull(viewport, "viewport");
        this.strings = strings == null ? UiStrings.english() : strings;
        this.text = text;
    }

    public UiTheme theme() {
        return theme;
    }

    public UiViewport viewport() {
        return viewport;
    }

    public UiStrings strings() {
        return strings;
    }

    /** 虚拟画布宽度。 */
    public float width() {
        return viewport.virtualWidth();
    }

    /** 虚拟画布高度。 */
    public float height() {
        return viewport.virtualHeight();
    }

    /** 虚拟单元中的安全内容区域。 */
    public UiRect safeArea() {
        return viewport.safeRect();
    }

    public UiViewport.Breakpoint breakpoint() {
        return viewport.breakpoint();
    }

    public float snap(float value) {
        return viewport.snap(value);
    }

    private TextStyle rawStyle(UiTextRole role) {
        TextStyle base = theme.textStyle(role);
        int physicalPx = Math.max(1, Math.round(base.pixelSize() * viewport.scale()));
        return base.withPixelSize(physicalPx).withColor(base.rgb(), 1.0f).withShadow(false);
    }

    /** 以虚拟单位表示的单行文本宽度。 */
    public float textWidth(String value, UiTextRole role) {
        if (value == null || value.isEmpty()) {
            return 0.0f;
        }
        TextStyle style = rawStyle(role);
        if (text != null) {
            return text.measureWidth(value, style) / viewport.scale();
        }
        return value.codePointCount(0, value.length()) * style.pixelSize() * 0.58f;
    }

    /** 以虚拟单位表示的单行文本高度。 */
    public float textHeight(UiTextRole role) {
        TextStyle style = rawStyle(role);
        if (text != null) {
            return text.measureHeight("Ag", style) / viewport.scale();
        }
        return style.pixelSize() * 1.25f;
    }

    /** {@code maxWidth} 虚拟单位内 {@code value} 的换行段落高度。 */
    public float wrappedHeight(String value, UiTextRole role, float maxWidth) {
        if (value == null || value.isEmpty() || maxWidth <= 0.0f) {
            return 0.0f;
        }
        if (text != null) {
            return text.layout(value, rawStyle(role), maxWidth * viewport.scale(), true, 0.0f, TextAlignment.LEFT)
                    .height() / viewport.scale();
        }
        float lineHeight = textHeight(role) + theme.typography().lineGap();
        float width = textWidth(value, role);
        return Math.max(1.0f, (float) Math.ceil(width / maxWidth)) * lineHeight;
    }

    public String ellipsize(String value, UiTextRole role, float maxWidth) {
        if (value == null || value.isEmpty() || maxWidth <= 0.0f) {
            return "";
        }
        if (textWidth(value, role) <= maxWidth) {
            return value;
        }
        if (text != null) {
            return text.ellipsize(value, rawStyle(role), maxWidth * viewport.scale());
        }
        int codePoints = value.codePointCount(0, value.length());
        int keep = Math.max(0, (int) (maxWidth / (theme.textStyle(role).pixelSize() * 0.58f)) - 1);
        if (keep <= 0) {
            return "\u2026";
        }
        return value.substring(0, value.offsetByCodePoints(0, Math.min(codePoints, keep))) + "\u2026";
    }
}
