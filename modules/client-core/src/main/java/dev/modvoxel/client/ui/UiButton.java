package dev.modvoxel.client.ui;

import dev.modvoxel.client.text.TextAlignment;

import java.util.Objects;

/**
 * 主题推送按钮具有 PRIMARY/SECONDARY/DANGER/GHOST/ICON 变体。支持禁用状态并提供解释性原因（显示为工具提示和辅助功能描述）、悬停/按下插值、焦点环、Enter/Space
 * 激活以及通过主机的双击处理。
 */
public class UiButton extends UiNode {

    public enum Variant {
        PRIMARY,
        SECONDARY,
        DANGER,
        GHOST,
        ICON
    }

    private String label;
    private String icon = "";
    private UiGlyph glyph;
    private String subtitle = "";
    private Variant variant;
    private Runnable action;
    private boolean fireDoubleClick;
    private float minButtonWidth;

    public UiButton(String label, Variant variant, Runnable action) {
        this.label = label == null ? "" : label;
        this.variant = Objects.requireNonNull(variant, "variant");
        this.action = action;
        accessibility("button", this.label);
    }

    public static UiButton primary(String label, Runnable action) {
        return new UiButton(label, Variant.PRIMARY, action);
    }

    public static UiButton secondary(String label, Runnable action) {
        return new UiButton(label, Variant.SECONDARY, action);
    }

    public static UiButton danger(String label, Runnable action) {
        return new UiButton(label, Variant.DANGER, action);
    }

    public static UiButton ghost(String label, Runnable action) {
        return new UiButton(label, Variant.GHOST, action);
    }

    public static UiButton icon(String glyph, String accessibilityLabel, Runnable action) {
        UiButton button = new UiButton("", Variant.ICON, action);
        button.icon = glyph == null ? "" : glyph;
        button.accessibility("button", accessibilityLabel);
        return button;
    }

    public UiButton variant(Variant value) {
        this.variant = Objects.requireNonNull(value, "variant");
        return this;
    }

    public UiButton icon(String glyph) {
        this.icon = glyph == null ? "" : glyph;
        return this;
    }

    /** 在标签之前绘制的矢量图标（或仅针对图标按钮居中）。 */
    public UiButton glyph(UiGlyph value) {
        this.glyph = value;
        return this;
    }

    /** 辅助线在菜单/操作按钮的标签下呈现。 */
    public UiButton subtitle(String value) {
        this.subtitle = value == null ? "" : value;
        return this;
    }

    public UiGlyph glyph() {
        return glyph;
    }

    public String subtitle() {
        return subtitle;
    }

    public UiButton label(String value) {
        this.label = value == null ? "" : value;
        if (!label.isEmpty()) {
            accessibility(accessibilityRole(), label);
        }
        return this;
    }

    public UiButton minWidth(float value) {
        this.minButtonWidth = Math.max(0.0f, value);
        return this;
    }

    public UiButton action(Runnable value) {
        this.action = value;
        return this;
    }

    /** 当为 true 时，双击即激活操作，不将其作为第二次单击处理。 */
    public UiButton doubleClickAction(boolean value) {
        this.fireDoubleClick = value;
        return this;
    }

    public String label() {
        return label;
    }

    public Variant variant() {
        return variant;
    }

    @Override
    public boolean focusable() {
        return true;
    }

    @Override
    public boolean interactive() {
        return true;
    }

    @Override
    public UiSize measure(UiLayoutContext ctx, float availableWidth, float availableHeight) {
        UiTheme theme = ctx.theme();
        float height = Math.max(theme.controls().buttonHeight(), theme.controls().minTouchTarget());
        if (!subtitle.isEmpty()) {
            float contentHeight = ctx.textHeight(UiTextRole.LABEL) + theme.spacing().xxs()
                    + ctx.textHeight(UiTextRole.CAPTION);
            height = Math.max(height, theme.controls().minTouchTarget() + 14.0f);
            height = Math.max(height, contentHeight + theme.spacing().sm() * 2.0f);
        }
        float padX = theme.spacing().lg();
        float iconAllowance = (glyph != null && !(variant == Variant.ICON && label.isEmpty()))
                ? theme.controls().iconSize() + theme.spacing().sm() : 0.0f;
        float contentWidth;
        if (variant == Variant.ICON && label.isEmpty()) {
            contentWidth = Math.max(theme.controls().iconSize(), ctx.textWidth(icon, UiTextRole.BUTTON));
        } else {
            String visible = icon.isEmpty() ? label : icon + "  " + label;
            contentWidth = ctx.textWidth(visible, UiTextRole.BUTTON);
            if (!subtitle.isEmpty()) {
                contentWidth = Math.max(contentWidth, ctx.textWidth(subtitle, UiTextRole.CAPTION));
            }
            contentWidth += iconAllowance;
        }
        float width = Math.max(minButtonWidth, contentWidth + padX * 2.0f);
        if (variant == Variant.ICON && label.isEmpty()) {
            width = Math.max(width, height);
        }
        return clampSize(Math.min(availableWidth, width), height);
    }

    @Override
    public void draw(UiPainter painter) {
        UiTheme theme = painter.theme();
        UiTheme.Palette palette = theme.palette();
        UiRect rect = bounds();
        float radius = theme.radii().md();
        int backgroundBase;
        int backgroundHover;
        int backgroundPressed;
        int borderBase;
        UiTone textTone = UiTone.DEFAULT;
        switch (variant) {
            case PRIMARY -> {
                backgroundBase = palette.accent();
                backgroundHover = palette.accentHover();
                backgroundPressed = palette.accentPressed();
                borderBase = palette.accentPressed();
                textTone = UiTone.ON_ACCENT;
            }
            case DANGER -> {
                backgroundBase = palette.danger();
                backgroundHover = UiColors.mix(palette.danger(), 0xFFFFFF, 0.16f);
                backgroundPressed = UiColors.mix(palette.danger(), 0x000000, 0.22f);
                borderBase = palette.danger();
                textTone = UiTone.INVERSE;
            }
            case GHOST -> {
                backgroundBase = palette.surfaceRaised();
                backgroundHover = palette.hover();
                backgroundPressed = palette.pressed();
                borderBase = palette.borderStrong();
                textTone = UiTone.DEFAULT;
            }
            default -> {
                backgroundBase = palette.surfaceRaised();
                backgroundHover = palette.hover();
                backgroundPressed = palette.pressed();
                borderBase = palette.borderStrong();
                textTone = UiTone.DEFAULT;
            }
        }
        float hover = ease(hoverProgress());
        float press = ease(pressProgress());
        int background = UiColors.mix(backgroundBase, backgroundHover, hover);
        background = UiColors.mix(background, backgroundPressed, press);
        int border = UiColors.mix(borderBase, palette.focus(), Math.max(hover * 0.35f, press * 0.2f));
        float backgroundAlpha = 1.0f;
        float borderAlpha = 1.0f;
        int textColor = theme.tone(textTone);
        if (variant == Variant.GHOST) {
            backgroundAlpha = Math.max(hover, press) * 0.85f;
            borderAlpha = hover * 0.7f;
        }
        if (!enabled()) {
            background = palette.disabledSurface();
            border = palette.border();
            textColor = palette.disabledText();
            backgroundAlpha = 0.9f;
            borderAlpha = 0.7f;
        }
        // 微妙的顶部突出显示凸起按钮（仰角/玻璃效果）。
        painter.fillRound(rect, radius, background, backgroundAlpha);
        if (variant == Variant.PRIMARY || variant == Variant.SECONDARY || variant == Variant.DANGER) {
            painter.fill(new UiRect(rect.x() + radius, rect.y() + 1.0f, Math.max(0.0f, rect.width() - radius * 2.0f), 1.5f),
                    UiColors.mix(background, 0xFFFFFF, 0.22f), 0.35f * backgroundAlpha);
        }
        painter.strokeRound(rect, radius, theme.borders().regular(), border, borderAlpha);
        float padX = theme.spacing().md();
        float iconSize = Math.max(14.0f, Math.min(rect.height() - 8.0f, theme.controls().iconSize()));
        if (glyph != null && variant == Variant.ICON && label.isEmpty()) {
            UiRect iconRect = new UiRect(rect.centerX() - iconSize * 0.5f, rect.centerY() - iconSize * 0.5f,
                    iconSize, iconSize);
            UiGlyphs.draw(painter, glyph, iconRect, textColor, 1.0f);
            drawFocusRing(painter, rect, radius);
            return;
        }
        float textLeft = rect.x() + padX;
        float textWidth = Math.max(0.0f, rect.width() - padX * 2.0f);
        if (glyph != null) {
            UiRect iconRect = new UiRect(rect.x() + padX, rect.centerY() - iconSize * 0.5f, iconSize, iconSize);
            UiGlyphs.draw(painter, glyph, iconRect, textColor, 1.0f);
            float shift = iconSize + theme.spacing().sm();
            textLeft += shift;
            textWidth = Math.max(0.0f, textWidth - shift);
        }
        String visible = icon.isEmpty() ? label : icon + "  " + label;
        if (subtitle.isEmpty()) {
            painter.textClipped(visible, textLeft, rect.centerY() - painter.measureHeight(UiTextRole.BUTTON) * 0.5f,
                    textWidth, UiTextRole.BUTTON, textColor, 1.0f, TextAlignment.CENTER);
        } else {
            float labelHeight = painter.measureHeight(UiTextRole.LABEL);
            float subtitleHeight = painter.measureHeight(UiTextRole.CAPTION);
            float gap = theme.spacing().xxs();
            float total = labelHeight + gap + subtitleHeight;
            float top = rect.centerY() - total * 0.5f;
            painter.textClipped(visible, textLeft, top, textWidth, UiTextRole.LABEL, textColor, 1.0f, TextAlignment.CENTER);
            int subtitleColor = !enabled() ? palette.disabledText()
                    : (variant == Variant.PRIMARY || variant == Variant.DANGER
                    ? UiColors.mix(textColor, background, 0.28f) : palette.textMuted());
            painter.textClipped(subtitle, textLeft, top + labelHeight + gap, textWidth, UiTextRole.CAPTION,
                    subtitleColor, 1.0f, TextAlignment.CENTER);
        }
        drawFocusRing(painter, rect, radius);
    }

    private void drawFocusRing(UiPainter painter, UiRect rect, float radius) {
        UiTheme theme = painter.theme();
        float focus = Math.max(focusProgress(), painter.isFocused(this) ? 1.0f : 0.0f);
        if (focus <= 0.0f) {
            return;
        }
        UiRect ring = new UiRect(rect.x() - 3.0f, rect.y() - 3.0f, rect.width() + 6.0f, rect.height() + 6.0f);
        painter.strokeRound(ring, radius + 3.0f, theme.controls().focusRingWidth(), theme.tone(UiTone.FOCUS),
                focus);
    }

    @Override
    public boolean onPointer(UiPointerEvent event) {
        return enabled() && event.type() == UiPointerEvent.Type.PRESS && event.button() == UiPointerEvent.Button.LEFT;
    }

    @Override
    public boolean onClick(UiPointerEvent event) {
        if (!enabled()) {
            return false;
        }
        if (action != null) {
            action.run();
        }
        return true;
    }

    @Override
    public boolean onDoubleClick(UiPointerEvent event) {
        if (!enabled()) {
            return false;
        }
        if (fireDoubleClick) {
            return onClick(event);
        }
        return false;
    }

    @Override
    public boolean onActivate() {
        return onClick(UiPointerEvent.press(bounds().centerX(), bounds().centerY(),
                UiPointerEvent.Button.LEFT, false, false, false));
    }
}
