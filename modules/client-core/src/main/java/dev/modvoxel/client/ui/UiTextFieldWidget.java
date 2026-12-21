package dev.modvoxel.client.ui;

import dev.modvoxel.client.text.TextAlignment;
import dev.modvoxel.client.text.TextEditor;
import dev.modvoxel.client.text.TextField;
import dev.modvoxel.client.text.TextInputEvent;
import dev.modvoxel.client.text.TextLayout;
import dev.modvoxel.client.text.TextStyle;

import java.util.Objects;
import java.util.function.Consumer;

/**
 * 文本字段控件包装现有的平台中立 {@link TextField}/{@link TextEditor} 模型（与符号编辑器共享，此处未修改）。处理 Unicode 文本、IME 预编辑组合、选择突出显示、插入符号、单击放置插入符号和
 * Enter 提交，同时将 IME 管线（GLFW/Android 文本事件、预编辑矩形）留给平台层。
 */
public class UiTextFieldWidget extends UiNode {

    private final TextField field;
    private Consumer<String> onSubmit;
    private Runnable onValueChanged;
    private UiTone tone = UiTone.ACCENT;

    public UiTextFieldWidget(TextField field) {
        this.field = Objects.requireNonNull(field, "field");
        accessibility("textbox", field.placeholder());
        grow(1.0f);
    }

    public static UiTextFieldWidget of(String id, String initial, String placeholder, int maxLength) {
        return new UiTextFieldWidget(new TextField(id, initial, placeholder, maxLength));
    }

    public UiTextFieldWidget onSubmit(Consumer<String> value) {
        this.onSubmit = value;
        return this;
    }

    public UiTextFieldWidget onValueChanged(Runnable value) {
        this.onValueChanged = value;
        return this;
    }

    public UiTextFieldWidget tone(UiTone value) {
        this.tone = Objects.requireNonNull(value, "tone");
        return this;
    }

    public TextField field() {
        return field;
    }

    public TextEditor editor() {
        return field.editor();
    }

    public String value() {
        return field.value();
    }

    public void setValue(String value) {
        editor().setText(value == null ? "" : value);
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
        float height = Math.max(theme.controls().fieldHeight(), theme.controls().minTouchTarget());
        float natural = Math.max(160.0f, ctx.textWidth(field.placeholder(), UiTextRole.BODY) + 32.0f);
        float width = hasFixedWidth() ? Math.min(preferredWidth(), availableWidth)
                : Math.min(availableWidth, Math.max(natural, availableWidth * 0.5f));
        return clampSize(width, height);
    }

    private float horizontalPadding(UiTheme theme) {
        return theme.spacing().md();
    }

    @Override
    public void draw(UiPainter painter) {
        lastPainter = painter;
        UiTheme theme = painter.theme();
        UiTheme.Palette palette = theme.palette();
        UiRect rect = bounds();
        if (rect.isEmpty()) {
            return;
        }
        boolean focused = painter.isFocused(this);
        float radius = theme.radii().sm();
        int background = enabled() ? palette.inputSurface() : palette.disabledSurface();
        painter.fillRound(rect, radius, background, 0.98f);
        int borderColor = focused ? palette.focus()
                : (painter.isHovered(this) ? palette.borderStrong() : palette.border());
        painter.strokeRound(rect, radius, theme.borders().regular(), borderColor, 1.0f);
        if (focused) {
            painter.strokeRound(new UiRect(rect.x() - 2.0f, rect.y() - 2.0f, rect.width() + 4.0f, rect.height() + 4.0f),
                    radius + 2.0f, theme.controls().focusRingWidth(), palette.focus(), 0.55f);
        }
        float padX = horizontalPadding(theme);
        float innerX = rect.x() + padX;
        float innerWidth = Math.max(0.0f, rect.width() - padX * 2.0f);
        TextEditor editor = field.editor();
        String raw = editor.displayText();
        boolean empty = raw.isEmpty();
        TextRenderer renderer = painter.textRenderer();
        if (renderer == null) {
            if (empty) {
                painter.textClipped(field.placeholder(), innerX,
                        rect.centerY() - painter.measureHeight(UiTextRole.BODY) * 0.5f,
                        innerWidth, UiTextRole.BODY, palette.disabledText(), 0.9f, TextAlignment.LEFT);
            } else {
                painter.textClipped(raw, innerX, rect.centerY() - painter.measureHeight(UiTextRole.BODY) * 0.5f,
                        innerWidth, UiTextRole.BODY, enabled() ? palette.text() : palette.disabledText(), 1.0f,
                        TextAlignment.LEFT);
            }
            return;
        }
        TextStyle style = painter.style(UiTextRole.BODY,
                enabled() ? (empty ? palette.disabledText() : palette.text()) : palette.disabledText(), 1.0f);
        float physicalX = painter.viewport().toPhysicalX(innerX);
        float lineHeight = renderer.measureHeight("Ag", style.withShadow(false));
        float textTopPhysical = painter.viewport().toPhysicalY(rect.centerY()) - lineHeight * 0.5f;
        float maxWidthPhysical = innerWidth * painter.viewport().scale();
        String display = empty ? field.placeholder() : raw;
        painter.pushClip(new UiRect(rect.x() + 1.0f, rect.y() + 1.0f, rect.width() - 2.0f, rect.height() - 2.0f));
        try {
            TextLayout layout = renderer.layout(display, style, maxWidthPhysical, false, physicalX, TextAlignment.LEFT);
            if (!empty && !editor.hasComposition()) {
                int from = editor.displaySelectionStart();
                int to = editor.displaySelectionEnd();
                if (to > from) {
                    renderer.drawSelection(painter.canvas(), layout, 0.0f, textTopPhysical, from, to,
                            palette.selection(), 0.95f);
                }
            } else if (!empty && editor.hasComposition()) {
                int from = editor.preeditStartInDisplay();
                int to = editor.preeditEndInDisplay();
                if (to > from) {
                    renderer.drawUnderline(painter.canvas(), layout, 0.0f, textTopPhysical, from, to,
                            theme.tone(tone), 1.0f, Math.max(1.0f, style.pixelSize() * 0.08f));
                }
            }
            if (!display.isEmpty()) {
                renderer.drawLayout(painter.canvas(), layout, 0.0f, textTopPhysical, style);
            }
            if (focused && enabled()) {
                renderer.drawCaret(painter.canvas(), layout, 0.0f, textTopPhysical, editor.displayCaret(),
                        palette.focus(), 1.0f, Math.max(1.0f, style.pixelSize() * 0.09f));
            }
        } finally {
            painter.popClip();
        }
    }

    /**
     * 用于 IME 候选定位的帧缓冲区空间插入矩形。当字段没有边界或渲染器时，返回 {@code [x, y, width, height]} 或 null。
     */
    public float[] caretRectangleFramebuffer(UiViewport viewport, TextRenderer renderer, UiTheme theme) {
        if (viewport == null || renderer == null || theme == null || bounds().isEmpty()) {
            return null;
        }
        UiRect rect = bounds();
        TextEditor editor = field.editor();
        String raw = editor.displayText();
        boolean empty = raw.isEmpty();
        TextStyle base = theme.textStyle(UiTextRole.BODY);
        int physicalPx = Math.max(1, Math.round(base.pixelSize() * viewport.scale()));
        TextStyle style = base.withPixelSize(physicalPx).withShadow(false);
        float padX = horizontalPadding(theme);
        float innerWidth = Math.max(0.0f, rect.width() - padX * 2.0f);
        float physicalX = viewport.toPhysicalX(rect.x() + padX);
        float lineHeight = renderer.measureHeight("Ag", style);
        float textTopPhysical = viewport.toPhysicalY(rect.centerY()) - lineHeight * 0.5f;
        String display = empty ? field.placeholder() : raw;
        TextLayout layout = renderer.layout(display, style, innerWidth * viewport.scale(), false,
                physicalX, TextAlignment.LEFT);
        int caretIndex = empty ? 0 : editor.displayCaret();
        float[] caret = layout.caretPosition(caretIndex);
        float x = caret[0];
        float y = textTopPhysical + caret[1];
        float height = Math.max(8.0f, caret[2]);
        float width = Math.max(2.0f, physicalPx * 0.1f);
        return new float[] {x, y, width, height};
    }

    private int caretIndexAt(UiPainter painter, float virtualX, float virtualY) {
        TextRenderer renderer = painter.textRenderer();
        if (renderer == null || editor().displayText().isEmpty()) {
            return 0;
        }
        UiTheme theme = painter.theme();
        UiRect rect = bounds();
        TextStyle style = painter.style(UiTextRole.BODY, theme.palette().text(), 1.0f);
        float padX = horizontalPadding(theme);
        float physicalX = painter.viewport().toPhysicalX(rect.x() + padX);
        float lineHeight = renderer.measureHeight("Ag", style.withShadow(false));
        float textTopPhysical = painter.viewport().toPhysicalY(rect.centerY()) - lineHeight * 0.5f;
        TextLayout layout = renderer.layout(editor().displayText(), style,
                Math.max(0.0f, rect.width() - padX * 2.0f) * painter.viewport().scale(), false, physicalX,
                TextAlignment.LEFT);
        return layout.caretIndexAt(painter.viewport().toPhysicalX(virtualX),
                painter.viewport().toPhysicalY(virtualY) - textTopPhysical);
    }

    @Override
    public boolean onPointer(UiPointerEvent event) {
        if (!enabled() || event.type() != UiPointerEvent.Type.PRESS || event.button() != UiPointerEvent.Button.LEFT) {
            return false;
        }
        field.setFocused(true);
        // 使用最后绘制的几何体（如果可用）放置插入符号。
        if (lastPainter != null && !editor().hasComposition()) {
            int caret = caretIndexAt(lastPainter, event.x(), event.y());
            editor().select(caret, caret);
        }
        return true;
    }

    private transient UiPainter lastPainter;

    @Override
    public boolean onClick(UiPointerEvent event) {
        if (!enabled()) {
            return false;
        }
        field.setFocused(true);
        return true;
    }

    private boolean submit() {
        if (onSubmit != null) {
            onSubmit.accept(field.value());
        }
        return true;
    }

    @Override
    public boolean onKey(UiKeyEvent event) {
        if (!enabled()) {
            return false;
        }
        TextEditor editor = editor();
        if (editor.hasComposition()) {
            // IME 在撰写时拥有文本键；Escape 会在本地取消组合。
            if (event.key() == UiKey.ESCAPE) {
                editor.cancelComposition();
                return true;
            }
            return true;
        }
        switch (event.key()) {
            case BACKSPACE -> {
                if (editor.deleteBackward() && onValueChanged != null) {
                    onValueChanged.run();
                }
                return true;
            }
            case DELETE -> {
                if (editor.deleteForward() && onValueChanged != null) {
                    onValueChanged.run();
                }
                return true;
            }
            case LEFT -> {
                editor.moveCaret(-1, event.shift());
                return true;
            }
            case RIGHT -> {
                editor.moveCaret(1, event.shift());
                return true;
            }
            case HOME -> {
                editor.moveToStart(event.shift());
                return true;
            }
            case END -> {
                editor.moveToEnd(event.shift());
                return true;
            }
            case ENTER -> {
                return submit();
            }
            case OTHER -> {
                if (event.ctrl() && event.rawName().equalsIgnoreCase("A")) {
                    editor.selectAll();
                    return true;
                }
                return false;
            }
            default -> {
                return false;
            }
        }
    }

    @Override
    public boolean onTextInput(TextInputEvent event) {
        if (!enabled()) {
            return false;
        }
        TextEditor editor = editor();
        if (event instanceof TextInputEvent.CommitCodePoint commit) {
            int codePoint = commit.codePoint();
            if (codePoint == '\n' || codePoint == '\r') {
                return submit();
            }
            boolean changed = editor.commit(new String(Character.toChars(codePoint)));
            if (changed && onValueChanged != null) {
                onValueChanged.run();
            }
            return true;
        }
        if (event instanceof TextInputEvent.Preedit preedit) {
            editor.applyPreedit(preedit.preedit());
            return true;
        }
        return event instanceof TextInputEvent.ImeStatus;
    }
}
