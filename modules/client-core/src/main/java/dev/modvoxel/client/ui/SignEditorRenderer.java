package dev.modvoxel.client.ui;

import dev.modvoxel.client.text.SignEditor;
import dev.modvoxel.client.text.TextAlignment;
import dev.modvoxel.client.text.TextEditor;
import dev.modvoxel.client.text.TextField;
import dev.modvoxel.client.text.TextLayout;
import dev.modvoxel.client.text.TextStyle;
import dev.modvoxel.client.ui.InventoryLayout.Rect;

import java.util.Objects;

/**
 * 呈现模态符号编辑器：一个四行 Unicode 文本字段，包含选择、插入符号、IME 预编辑下划线和完成/取消按钮。几何形状由帧缓冲区大小确定，因此桌面输入和命中测试共享相同的矩形。
 */
public final class SignEditorRenderer {

    private static final int PANEL_COLOR = 0x161B24;
    private static final int PANEL_BORDER = 0x556175;
    private static final int FIELD_COLOR = 0x0A0E14;
    private static final int FIELD_BORDER = 0x3A4350;
    private static final int FIELD_FOCUS_BORDER = 0xFFD86A;
    private static final int TEXT_COLOR = 0xF2F5FA;
    private static final int MUTED_TEXT = 0xA9B4C4;
    private static final int SELECTION_COLOR = 0x33455F;
    private static final int COMPOSITION_COLOR = 0xFFD86A;
    private static final int BUTTON_COLOR = 0x242C3A;
    private static final int BUTTON_HOVER = 0x35435A;
    private static final int BUTTON_BORDER = 0x46536A;

    /** 标志编辑者要求采取的行动按钮。 */
    public enum ButtonAction {
        DONE,
        CANCEL
    }

    /** 符号编辑器在一个帧缓冲区大小下的确定性布局。 */
    public record Layout(
            Rect panel,
            Rect[] fields,
            Rect doneButton,
            Rect cancelButton,
            int fontSize) {
    }

    private SignEditorRenderer() {
    }

    public static Layout layout(int width, int height) {
        int fontSize = Math.max(14, Math.min(22, Math.round(Math.min(width, height) * 0.036f)));
        Rect panel = panelRect(width, height, fontSize);
        Rect[] fields = new Rect[SignEditor.LINE_COUNT];
        float fieldY = panel.y0() + 52.0f;
        float fieldHeight = 34.0f;
        for (int index = 0; index < fields.length; index++) {
            float x0 = panel.x0() + 20.0f;
            float y0 = fieldY + index * (fieldHeight + 10.0f);
            fields[index] = new Rect(x0, y0, panel.x1() - 20.0f, y0 + fieldHeight);
        }
        float hintHeight = 16.0f;
        float buttonY = panel.y1() - 16.0f - 34.0f - hintHeight - 8.0f;
        float buttonWidth = 116.0f;
        float buttonHeight = 34.0f;
        float centerX = panel.centerX();
        Rect done = new Rect(centerX - 14.0f - buttonWidth, buttonY,
                centerX - 14.0f, buttonY + buttonHeight);
        Rect cancel = new Rect(centerX + 14.0f, buttonY,
                centerX + 14.0f + buttonWidth, buttonY + buttonHeight);
        return new Layout(panel, fields, done, cancel, fontSize);
    }

    private static Rect panelRect(int width, int height, int fontSize) {
        float fieldHeight = 34.0f;
        float lineHeight = Math.max(1.0f, fontSize * 1.35f);
        float panelWidth = Math.max(300.0f, Math.min(560.0f, width * 0.82f));
        float panelHeight = 16.0f + 28.0f + 10.0f
                + SignEditor.LINE_COUNT * (lineHeight + 10.0f)
                + 14.0f + 34.0f + 8.0f + 16.0f + 16.0f;
        float x = Math.max(0.0f, (width - panelWidth) * 0.5f);
        float y = Math.max(0.0f, (height - panelHeight) * 0.5f);
        return new Rect(x, y, x + panelWidth, y + panelHeight);
    }

    /** 将符号编辑器渲染为实体+文本复合体网格。 */
    public static UiMesh render(
            SignEditor editor, int width, int height, float mouseX, float mouseY, TextRenderer text) {
        Objects.requireNonNull(editor, "editor");
        Objects.requireNonNull(text, "text");
        UiCanvas canvas = new UiCanvas(width, height);
        draw(canvas, text, editor, width, height, mouseX, mouseY);
        return UiMesh.of(canvas);
    }

    public static void draw(
            UiCanvas canvas,
            TextRenderer text,
            SignEditor editor,
            int width,
            int height,
            float mouseX,
            float mouseY) {
        Objects.requireNonNull(canvas, "canvas");
        Objects.requireNonNull(text, "text");
        Objects.requireNonNull(editor, "editor");
        drawPanel(canvas, editor, width, height, mouseX, mouseY);
        if (canvas.width() <= 0.0f || canvas.height() <= 0.0f) {
            return;
        }
        Layout layout = layout(width, height);
        TextStyle style = TextStyle.of(layout.fontSize(), TEXT_COLOR);
        float lineHeight = text.measureHeight("A", style);

        text.drawShadowed(canvas, "SIGN EDITOR \u00B7 \u544A\u793A\u724C\u7f16\u8f91",
                layout.panel.centerX(), layout.panel.y0() + 10.0f,
                TextStyle.of(layout.fontSize() + 8, TEXT_COLOR).withBold(true).withShadow(true),
                TextAlignment.CENTER);

        TextField[] fields = editor.fields();
        for (int index = 0; index < fields.length; index++) {
            TextField field = fields[index];
            boolean focused = field.focused();
            Rect rect = layout.fields[index];
            if (focused) {
                canvas.strokeRect(rect.x0() - 1.0f, rect.y0() - 1.0f, rect.x1() + 1.0f, rect.y1() + 1.0f,
                        2.0f, FIELD_FOCUS_BORDER, 1.0f);
            }
            String display = field.displayValue();
            TextEditor editorModel = field.editor();
            float textTop = rect.y0() + (rect.height() - lineHeight) * 0.5f;
            canvas.pushClip(rect.x0(), rect.y0(), rect.x1(), rect.y1());
            TextLayout fieldLayout = text.layout(
                    display, style, rect.width() - 16.0f, false, rect.x0() + 8.0f, TextAlignment.LEFT);
            // 首先绘制选择/组合装饰，以便字形保持在顶部。
            if (!editorModel.hasComposition()) {
                int from = editorModel.displaySelectionStart();
                int to = editorModel.displaySelectionEnd();
                if (to > from) {
                    text.drawSelection(canvas, fieldLayout, 0.0f, textTop, from, to, SELECTION_COLOR, 0.85f);
                }
            } else {
                int from = editorModel.preeditStartInDisplay();
                int to = editorModel.preeditEndInDisplay();
                if (to > from) {
                    text.drawUnderline(canvas, fieldLayout, 0.0f, textTop, from, to,
                            COMPOSITION_COLOR, 1.0f, Math.max(1.0f, layout.fontSize() * 0.08f));
                }
            }
            if (!display.isEmpty()) {
                text.drawLayout(canvas, fieldLayout, 0.0f, textTop, style);
            }
            if (focused) {
                int caret = editorModel.displayCaret();
                text.drawCaret(canvas, fieldLayout, 0.0f, textTop, caret,
                        FIELD_FOCUS_BORDER, 1.0f, Math.max(1.0f, layout.fontSize() * 0.14f));
            }
            canvas.resetClip();
        }

        TextStyle buttonStyle = TextStyle.of(layout.fontSize() + 1, TEXT_COLOR)
                .withBold(true).withShadow(true);
        drawButton(canvas, text, layout.doneButton, mouseX, mouseY, "DONE \u00B7 \u5B8C\u6210", buttonStyle);
        drawButton(canvas, text, layout.cancelButton, mouseX, mouseY, "CANCEL \u00B7 \u53D6\u6d88",
                TextStyle.of(layout.fontSize() + 1, MUTED_TEXT).withBold(true).withShadow(true));

        float hintHeight = text.measureHeight("A", TextStyle.of(layout.fontSize() - 2, MUTED_TEXT));
        String hint = "ESC \u53D6\u6d88 \u00B7 ENTER \u5B8C\u6210 \u00B7 TAB \u4E0B\u4E00\u884C";
        text.draw(canvas, hint, layout.panel.centerX(),
                layout.panel.y1() - 16.0f - hintHeight,
                TextStyle.of(layout.fontSize() - 2, MUTED_TEXT), TextAlignment.CENTER);
    }

    private static void drawButton(
            UiCanvas canvas, TextRenderer text, Rect rect, float mouseX, float mouseY,
            String label, TextStyle style) {
        boolean hover = rect.contains(mouseX, mouseY);
        canvas.fillRect(rect.x0(), rect.y0(), rect.x1(), rect.y1(),
                hover ? BUTTON_HOVER : BUTTON_COLOR, 0.96f);
        canvas.strokeRect(rect.x0(), rect.y0(), rect.x1(), rect.y1(), 1.5f,
                hover ? 0xFFD86A : BUTTON_BORDER, 1.0f);
        float lineHeight = text.measureHeight("A", style);
        text.drawShadowed(canvas, label, rect.centerX(), rect.centerY() - lineHeight * 0.5f,
                style, TextAlignment.CENTER);
    }

    private static void drawPanel(
            UiCanvas canvas, SignEditor editor, int width, int height, float mouseX, float mouseY) {
        Objects.requireNonNull(canvas, "canvas");
        Objects.requireNonNull(editor, "editor");
        if (canvas.width() <= 0.0f || canvas.height() <= 0.0f) {
            return;
        }
        canvas.resetClip();
        canvas.fillRect(0, 0, canvas.width(), canvas.height(), 0x04060A, 0.62f);
        Layout layout = layout(width, height);
        canvas.fillRect(layout.panel.x0(), layout.panel.y0(), layout.panel.x1(), layout.panel.y1(),
                PANEL_COLOR, 0.96f);
        canvas.strokeRect(layout.panel.x0(), layout.panel.y0(), layout.panel.x1(), layout.panel.y1(),
                2.0f, PANEL_BORDER, 1.0f);
        for (Rect field : layout.fields) {
            canvas.fillRect(field.x0(), field.y0(), field.x1(), field.y1(), FIELD_COLOR, 0.96f);
            canvas.strokeRect(field.x0(), field.y0(), field.x1(), field.y1(), 1.0f, FIELD_BORDER, 0.9f);
        }
        for (Rect button : new Rect[] {layout.doneButton, layout.cancelButton}) {
            boolean hover = button.contains(mouseX, mouseY);
            canvas.fillRect(button.x0(), button.y0(), button.x1(), button.y1(),
                    hover ? BUTTON_HOVER : BUTTON_COLOR, 0.96f);
            canvas.strokeRect(button.x0(), button.y0(), button.x1(), button.y1(), 1.5f,
                    hover ? 0xFFD86A : BUTTON_BORDER, 1.0f);
        }
    }

    /** 光标所在字段的索引，或 {@code -1}。 */
    public static int fieldAt(float mouseX, float mouseY, int width, int height) {
        Layout layout = layout(width, height);
        for (int index = 0; index < layout.fields.length; index++) {
            if (layout.fields[index].contains(mouseX, mouseY)) {
                return index;
            }
        }
        return -1;
    }

    /** 按钮光标下的操作，或 {@code null}。 */
    public static ButtonAction buttonAt(float mouseX, float mouseY, int width, int height) {
        Layout layout = layout(width, height);
        if (layout.doneButton.contains(mouseX, mouseY)) {
            return ButtonAction.DONE;
        }
        if (layout.cancelButton.contains(mouseX, mouseY)) {
            return ButtonAction.CANCEL;
        }
        return null;
    }

    /**
     * IME 候选窗口的帧缓冲区空间插入矩形：当没有焦点时，{@code {x, y, width, height}} 或 {@code null}。
     */
    public static float[] caretRectangle(
            SignEditor editor, int width, int height, TextRenderer text) {
        if (editor == null || !editor.isOpen() || text == null) {
            return null;
        }
        TextField field = editor.field(editor.activeLine());
        if (!field.focused()) {
            return null;
        }
        Layout layout = layout(width, height);
        Rect rect = layout.fields[editor.activeLine()];
        TextStyle style = TextStyle.of(layout.fontSize(), TEXT_COLOR);
        float lineHeight = text.measureHeight("A", style);
        float textTop = rect.y0() + (rect.height() - lineHeight) * 0.5f;
        String display = field.displayValue();
        float caretX = rect.x0() + 8.0f;
        if (!display.isEmpty()) {
            TextLayout fieldLayout = text.layout(
                    display, style, rect.width() - 16.0f, false, rect.x0() + 8.0f, TextAlignment.LEFT);
            float[] caret = fieldLayout.caretPosition(field.editor().displayCaret());
            caretX = caret[0];
        }
        return new float[] {caretX, textTop, Math.max(2.0f, layout.fontSize() * 0.06f), lineHeight};
    }
}
