package dev.modvoxel.android.text;

import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.client.text.SignEditor;
import dev.modvoxel.client.text.TextEditor;
import dev.modvoxel.engine.block.SignBlockEntity;
import dev.modvoxel.engine.world.World;

import java.util.Objects;
import java.util.Optional;

/**
 * 共享模式 {@link SignEditor} 的 Android 所有者。它保留了实时编辑器及其标准化的 {@link AndroidTextInputController}，因此 IME 事件和行导航保持确定性和可测试性，无需渲染或 Android 视图。
 */
public final class AndroidSignEditor {

    private final SignEditor model;
    private AndroidTextInputController controller;
    private SignBlockEntity target;

    private AndroidSignEditor(SignEditor model) {
        this.model = Objects.requireNonNull(model, "model");
        this.controller = new AndroidTextInputController(model.editor());
    }

    /** 打开 {@code pos} 处的符号方块实体的编辑器（如果存在）。 */
    public static Optional<AndroidSignEditor> open(World world, BlockPos pos) {
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(pos, "pos");
        return SignEditor.open(world, pos)
                .map(AndroidSignEditor::new);
    }

    /** 在现有标志方块实体（测试/桌面式直接入口点）上打开。 */
    public static AndroidSignEditor load(SignBlockEntity entity) {
        Objects.requireNonNull(entity, "entity");
        AndroidSignEditor editor = new AndroidSignEditor(SignEditor.load(entity));
        editor.target = entity;
        return editor;
    }

    public boolean isOpen() {
        return target != null;
    }

    public SignEditor model() {
        return model;
    }

    public TextEditor editor() {
        return model.editor();
    }

    public AndroidTextInputController controller() {
        return controller;
    }

    public SignBlockEntity target() {
        return target;
    }

    /** 通过实时方块实体将编辑的行写回。 */
    public boolean save() {
        return model.save();
    }

    /** 不写就关闭。 */
    public void cancel() {
        model.cancel();
        target = null;
    }

    public void focusLine(int line) {
        if (model.editor().hasComposition()) {
            model.editor().cancelComposition();
        }
        model.focusLine(line);
        controller = new AndroidTextInputController(model.editor());
    }

    public void focusNextLine() {
        focusLine((model.activeLine() + 1) % model.lineCount());
    }

    public void focusPreviousLine() {
        focusLine((model.activeLine() - 1 + model.lineCount()) % model.lineCount());
    }

    /** 将标准化的 IME 事件应用于活动线。 */
    public void applyImeEvent(AndroidImeEvent event) {
        Objects.requireNonNull(event, "event");
        switch (event.kind()) {
            case COMMIT -> controller.commit(event.text());
            case PREEDIT -> controller.preedit(
                    event.text(), event.caretCodePoints(), event.blockSizesCodePoints());
            case FINISH_COMPOSING -> controller.finishComposing();
            case COMPOSING_REGION -> controller.composingRegion(
                    event.start(), event.end(), event.text());
            case DELETE_SURROUNDING -> controller.deleteSurrounding(event.before(), event.after());
            case SELECT -> controller.select(event.start(), event.end());
            case REPLACE_ALL -> controller.replaceAll(event.text(), event.start(), event.end());
            case KEY -> controller.key(event.keyAction(), event.shift(), event.ctrl());
            case COPY, CUT, PASTE, EDITOR_ACTION -> {
                // 模态所有者处理剪贴板和编辑器操作完成。
            }
        }
    }

    /** 复制平台剪贴板的活动行选择。 */
    public String copySelection() {
        return controller.copySelection();
    }

    /** 剪切活动行选择并返回复制的文本。 */
    public String cutSelection() {
        return controller.cutSelection();
    }

    public void paste(String text) {
        controller.paste(text);
    }
}
