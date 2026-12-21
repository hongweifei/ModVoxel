package dev.modvoxel.client.text;

import dev.modvoxel.engine.block.BlockEntity;
import dev.modvoxel.engine.block.SignBlockEntity;
import dev.modvoxel.engine.world.World;

import java.util.Objects;
import java.util.Optional;

/**
 * 实时模态四行符号编辑器 {@link SignBlockEntity}。
 *
 * <p>每行都是一个
 * {@link TextField}，具有每行代码点限制。打开将方块实体的当前线条/颜色加载到模型中；{@link #save()} 通过公共引擎 API 将它们写回，{@link #cancel()} 保持世界不变。通过模型编辑提交的文本是唯一的写入路径，因此编辑器具有确定性且可测试，无需渲染器。</p>
 */
public final class SignEditor {

    /** 符号编辑器使用的每行代码点限制 UI。 */
    public static final int LINE_COUNT = SignBlockEntity.LINE_COUNT;
    public static final int MAX_LINE_CODE_POINTS = 64;
    /** 当实体没有记录颜色时，保留默认标志颜色。 */
    public static final String DEFAULT_COLOR = "black";

    private final TextField[] fields = new TextField[SignBlockEntity.LINE_COUNT];
    private int activeLine;
    private String color = DEFAULT_COLOR;
    private SignBlockEntity target;

    private SignEditor() {
        for (int index = 0; index < fields.length; index++) {
            fields[index] = new TextField("sign_line_" + index, "", "", MAX_LINE_CODE_POINTS);
        }
    }

    /**
     * 打开 {@code world} 中附加到 {@code pos} 的符号方块实体的编辑器。
     *
     * @return 编辑器，或者当该位置不存在符号方块实体时为空
     */
    public static Optional<SignEditor> open(World world, dev.modvoxel.api.math.BlockPos pos) {
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(pos, "pos");
        return world.getBlockEntity(pos)
                .filter(SignBlockEntity.class::isInstance)
                .map(entity -> (SignBlockEntity) entity)
                .map(SignEditor::load);
    }

    /** 直接在现有符号实体上打开编辑器（由测试和桌面流程使用）。 */
    public static SignEditor load(SignBlockEntity entity) {
        Objects.requireNonNull(entity, "entity");
        SignEditor editor = new SignEditor();
        editor.target = entity;
        String[] lines = entity.lines();
        for (int index = 0; index < fieldsLength(); index++) {
            editor.fields[index] = new TextField(
                    "sign_line_" + index,
                    index < lines.length ? lines[index] : "",
                    "", MAX_LINE_CODE_POINTS);
        }
        editor.color = entity.color();
        editor.activeLine = 0;
        editor.fields[0].setFocused(true);
        for (int index = 1; index < editor.fields.length; index++) {
            editor.fields[index].setFocused(false);
        }
        return editor;
    }

    private static int fieldsLength() {
        return SignBlockEntity.LINE_COUNT;
    }

    /** 当编辑器绑定到符号方块实体时为 true。 */
    public boolean isOpen() {
        return target != null;
    }

    public SignBlockEntity target() {
        return target;
    }

    public int lineCount() {
        return fields.length;
    }

    public TextField field(int line) {
        return fields[checkLine(line)];
    }

    public TextField[] fields() {
        return fields.clone();
    }

    public int activeLine() {
        return activeLine;
    }

    public TextEditor editor() {
        return field(activeLine).editor();
    }

    public String color() {
        return color;
    }

    public void setColor(String color) {
        this.color = color == null || color.isBlank() ? DEFAULT_COLOR : color.trim();
    }

    public void focusLine(int line) {
        checkLine(line);
        int previous = activeLine;
        if (previous != line) {
            fields[previous].setFocused(false);
            fields[previous].editor().cancelComposition();
        }
        activeLine = line;
        fields[activeLine].setFocused(true);
        fields[activeLine].editor().cancelComposition();
        fields[activeLine].editor().moveToEnd(false);
    }

    /** 切换到下一行，在末尾环绕。 */
    public void focusNextLine() {
        focusLine((activeLine + 1) % fields.length);
    }

    /** 切换到上一行，从开头绕回。 */
    public void focusPreviousLine() {
        focusLine((activeLine - 1 + fields.length) % fields.length);
    }

    /** 将线条和颜色写入实时 {@link SignBlockEntity}；未打开时无操作。 */
    public boolean save() {
        if (target == null) {
            return false;
        }
        for (int index = 0; index < fields.length; index++) {
            target.setLine(index, fields[index].editor().text());
        }
        target.setColor(color);
        return true;
    }

    /** 关闭编辑器而不写入任何内容。 */
    public void cancel() {
        for (TextField field : fields) {
            field.setFocused(false);
            field.editor().cancelComposition();
        }
        target = null;
    }

    /** 将当前行复制到数组中（不包括组合）。 */
    public String[] lines() {
        String[] result = new String[fields.length];
        for (int index = 0; index < fields.length; index++) {
            result[index] = fields[index].editor().text();
        }
        return result;
    }

    private int checkLine(int line) {
        if (line < 0 || line >= fields.length) {
            throw new IndexOutOfBoundsException("Sign line " + line + " outside [0, " + fields.length + ")");
        }
        return line;
    }

    @Override
    public String toString() {
        return "SignEditor{active=" + activeLine + ", color='" + color + "', lines="
                + java.util.Arrays.toString(lines()) + "}";
    }
}
