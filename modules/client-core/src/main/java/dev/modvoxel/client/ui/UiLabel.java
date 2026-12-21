package dev.modvoxel.client.ui;

import dev.modvoxel.client.text.TextAlignment;

import java.util.Objects;

/** 支持换行、省略、对齐和语义语气的文本标签。 */
public class UiLabel extends UiNode {

    private String text;
    private UiTextRole role;
    private UiTone tone = UiTone.DEFAULT;
    private boolean wrap = true;
    private TextAlignment alignment = TextAlignment.LEFT;
    private float alpha = 1.0f;

    public UiLabel(String text, UiTextRole role) {
        this.text = text == null ? "" : text;
        this.role = Objects.requireNonNull(role, "role");
        accessibility("text", this.text);
    }

    public static UiLabel body(String text) {
        return new UiLabel(text, UiTextRole.BODY);
    }

    public static UiLabel caption(String text) {
        return new UiLabel(text, UiTextRole.CAPTION).tone(UiTone.MUTED);
    }

    public static UiLabel heading(String text) {
        return new UiLabel(text, UiTextRole.HEADING);
    }

    public static UiLabel title(String text) {
        return new UiLabel(text, UiTextRole.TITLE);
    }

    public UiLabel tone(UiTone value) {
        this.tone = Objects.requireNonNull(value, "tone");
        return this;
    }

    public UiLabel wrap(boolean value) {
        this.wrap = value;
        return this;
    }

    public UiLabel singleLine() {
        this.wrap = false;
        return this;
    }

    public UiLabel align(TextAlignment value) {
        this.alignment = Objects.requireNonNull(value, "alignment");
        return this;
    }

    public UiLabel alpha(float value) {
        this.alpha = Math.max(0.0f, Math.min(1.0f, value));
        return this;
    }

    public String text() {
        return text;
    }

    public void setText(String value) {
        this.text = value == null ? "" : value;
        accessibility("text", this.text);
    }

    public UiTextRole role() {
        return role;
    }

    public UiTone tone() {
        return tone;
    }

    @Override
    public boolean interactive() {
        return false;
    }

    @Override
    public UiSize measure(UiLayoutContext ctx, float availableWidth, float availableHeight) {
        float limit = Math.max(0.0f, Math.min(availableWidth, maxWidth()));
        float width = hasFixedWidth() ? Math.min(preferredWidth(), limit) : limit;
        if (text.isEmpty()) {
            return clampSize(0.0f, ctx.textHeight(role));
        }
        if (hasFixedWidth()) {
            width = Math.min(preferredWidth(), limit);
        } else if (wrap) {
            width = Math.min(limit, ctx.textWidth(text, role));
        } else {
            width = Math.min(limit, ctx.textWidth(text, role));
        }
        width = Math.max(0.0f, width);
        float height = wrap ? ctx.wrappedHeight(text, role, Math.max(1.0f, width)) : ctx.textHeight(role);
        return clampSize(width, height);
    }

    @Override
    public void draw(UiPainter painter) {
        if (text.isEmpty() || bounds().isEmpty()) {
            return;
        }
        UiTheme theme = painter.theme();
        int color = !enabled() ? theme.tone(UiTone.DISABLED) : theme.tone(tone);
        float alpha = this.alpha;
        float x = bounds().x();
        float y = bounds().y();
        if (wrap && alignment == TextAlignment.LEFT) {
            painter.paragraph(text, new UiRect(x, y, bounds().width(), Math.max(bounds().height(),
                    painter.measureHeight(role))), role, color, alpha);
            return;
        }
        String fitted = wrap ? text : painter.ellipsize(text, role, bounds().width());
        if (wrap) {
            // 包裹中心/右侧：逐行绘制段落近似值，然后重新锚定
            // 不必要；单线锚点使工具提示/标题保持可预测。
            fitted = painter.ellipsize(text, role, bounds().width());
        }
        float anchorX = switch (alignment) {
            case LEFT -> x;
            case CENTER -> bounds().centerX();
            case RIGHT -> bounds().x1();
        };
        painter.text(fitted, anchorX, y, role, color, alpha, alignment);
    }
}
