package dev.modvoxel.client.ui;

import dev.modvoxel.client.text.TextAlignment;

import java.util.function.Consumer;

/**
 * 可选列表行，带有可选的前导徽章、标题、副标题和尾随详细信息。用于世界保存、模组条目、按键绑定行和命令建议。
 */
public class UiListRow extends UiNode {

    private String title;
    private String subtitle;
    private String leading;
    private String trailing;
    private boolean selected;
    private boolean danger;
    private Runnable action;
    private Consumer<UiPointerEvent> rightClick;

    public UiListRow(String title, Runnable action) {
        this(title, "", "", "", action);
    }

    public UiListRow(String title, String subtitle, String leading, String trailing, Runnable action) {
        this.title = title == null ? "" : title;
        this.subtitle = subtitle == null ? "" : subtitle;
        this.leading = leading == null ? "" : leading;
        this.trailing = trailing == null ? "" : trailing;
        this.action = action;
        accessibility("listitem", this.title);
    }

    public UiListRow selected(boolean value) {
        this.selected = value;
        return this;
    }

    public UiListRow danger(boolean value) {
        this.danger = value;
        return this;
    }

    public UiListRow subtitle(String value) {
        this.subtitle = value == null ? "" : value;
        return this;
    }

    public UiListRow trailing(String value) {
        this.trailing = value == null ? "" : value;
        return this;
    }

    public UiListRow leading(String value) {
        this.leading = value == null ? "" : value;
        return this;
    }

    public UiListRow action(Runnable value) {
        this.action = value;
        return this;
    }

    public UiListRow rightClick(Consumer<UiPointerEvent> value) {
        this.rightClick = value;
        return this;
    }

    public String title() {
        return title;
    }

    public boolean selected() {
        return selected;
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
        float leadingWidth = leading.isEmpty() ? 0.0f : ctx.textWidth(leading, UiTextRole.CAPTION) + theme.spacing().sm();
        float trailingWidth = trailing.isEmpty() ? 0.0f : ctx.textWidth(trailing, UiTextRole.CAPTION) + theme.spacing().sm();
        float textWidth = Math.max(ctx.textWidth(title, UiTextRole.BODY),
                subtitle.isEmpty() ? 0.0f : ctx.textWidth(subtitle, UiTextRole.CAPTION));
        float natural = leadingWidth + trailingWidth + textWidth + theme.spacing().md() * 2.0f;
        float textHeight = ctx.textHeight(UiTextRole.BODY)
                + (subtitle.isEmpty() ? 0.0f : theme.spacing().xxs() + ctx.textHeight(UiTextRole.CAPTION));
        float height = Math.max(theme.controls().minTouchTarget(), textHeight + theme.spacing().md());
        float width = hasFixedWidth() ? Math.min(preferredWidth(), availableWidth)
                : Math.min(availableWidth, Math.max(natural, 180.0f));
        return clampSize(width, height);
    }

    @Override
    public void draw(UiPainter painter) {
        UiTheme theme = painter.theme();
        UiTheme.Palette palette = painter.theme().palette();
        UiRect rect = bounds();
        if (rect.isEmpty()) {
            return;
        }
        float radius = theme.radii().sm();
        float hover = ease(hoverProgress());
        float press = ease(pressProgress());
        int background = selected ? palette.selection() : palette.surfaceRaised();
        background = UiColors.mix(background, palette.hover(), hover * (selected ? 0.35f : 0.85f));
        background = UiColors.mix(background, palette.pressed(), press * 0.8f);
        if (!enabled()) {
            background = palette.disabledSurface();
        }
        painter.fillRound(rect, radius, background, selected ? 0.85f : 0.72f);
        painter.strokeRound(rect, radius, theme.borders().hairline(),
                selected ? palette.borderStrong() : palette.border(), selected ? 1.0f : 0.7f);
        if (selected) {
            painter.fillRound(new UiRect(rect.x() + 2.0f, rect.y() + 6.0f, 3.0f, rect.height() - 12.0f),
                    theme.radii().sm(), danger ? palette.danger() : palette.accent(), 1.0f);
        }
        float x = rect.x() + theme.spacing().md();
        int textColor = !enabled() ? palette.disabledText()
                : (danger ? palette.danger() : palette.text());
        if (!leading.isEmpty()) {
            float leadingWidth = painter.measureWidth(leading, UiTextRole.CAPTION);
            painter.fillRound(new UiRect(x, rect.centerY() - 13.0f, Math.max(26.0f, leadingWidth + 12.0f), 26.0f),
                    theme.radii().sm(), palette.surfaceSunken(), 0.95f);
            painter.textCenter(leading, x + Math.max(26.0f, leadingWidth + 12.0f) * 0.5f, rect.centerY(),
                    UiTextRole.CAPTION, palette.textMuted(), 1.0f);
            x += Math.max(26.0f, leadingWidth + 12.0f) + theme.spacing().sm();
        }
        float reserveRight = trailing.isEmpty() ? theme.spacing().md()
                : painter.measureWidth(trailing, UiTextRole.CAPTION) + theme.spacing().sm() + theme.spacing().md();
        float textWidth = Math.max(0.0f, rect.x1() - reserveRight - x);
        float bodyHeight = painter.measureHeight(UiTextRole.BODY);
        if (subtitle.isEmpty()) {
            painter.textClipped(title, x, rect.centerY() - bodyHeight * 0.5f, textWidth,
                    UiTextRole.BODY, textColor, 1.0f, TextAlignment.LEFT);
        } else {
            float captionHeight = painter.measureHeight(UiTextRole.CAPTION);
            float total = bodyHeight + theme.spacing().xxs() + captionHeight;
            float top = rect.centerY() - total * 0.5f;
            painter.textClipped(title, x, top, textWidth, UiTextRole.BODY, textColor, 1.0f, TextAlignment.LEFT);
            painter.textClipped(subtitle, x, top + bodyHeight + theme.spacing().xxs(), textWidth,
                    UiTextRole.CAPTION, palette.textMuted(), 1.0f, TextAlignment.LEFT);
        }
        if (!trailing.isEmpty()) {
            painter.textClipped(trailing, rect.x1() - theme.spacing().md() - 120.0f,
                    rect.centerY() - painter.measureHeight(UiTextRole.CAPTION) * 0.5f,
                    120.0f, UiTextRole.CAPTION, palette.textMuted(), 1.0f, TextAlignment.RIGHT);
        }
        float focus = Math.max(focusProgress(), painter.isFocused(this) ? 1.0f : 0.0f);
        if (focus > 0.0f) {
            painter.strokeRound(rect.inset(1.0f), radius, theme.controls().focusRingWidth(),
                    palette.focus(), focus * 0.9f);
        }
    }

    @Override
    public boolean onPointer(UiPointerEvent event) {
        if (!enabled()) {
            return false;
        }
        if (event.type() == UiPointerEvent.Type.PRESS && event.button() == UiPointerEvent.Button.RIGHT
                && rightClick != null) {
            rightClick.accept(event);
            return true;
        }
        return event.type() == UiPointerEvent.Type.PRESS && event.button() == UiPointerEvent.Button.LEFT;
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
    public boolean onActivate() {
        if (!enabled()) {
            return false;
        }
        if (action != null) {
            action.run();
        }
        return true;
    }
}
