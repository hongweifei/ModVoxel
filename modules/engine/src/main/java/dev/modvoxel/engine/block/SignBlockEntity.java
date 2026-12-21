package dev.modvoxel.engine.block;

import dev.modvoxel.api.content.BlockEntityType;
import dev.modvoxel.api.math.BlockPos;

/**
 * 通用符号方块实体在标准方块实体数据图中存储最多四个前面的文本行和可选的颜色名称。它保留通用持久性类型，因此它以当前的世界格式加载已注册的方块实体工厂。
 */
public class SignBlockEntity extends BlockEntity {

    public static final int LINE_COUNT = 4;
    public static final String KEY_COLOR = "color";

    private static final String[] LINE_KEYS = {"front_1", "front_2", "front_3", "front_4"};

    public SignBlockEntity(BlockEntityType type, BlockPos position) {
        super(type, position);
        if (type.settings().inventorySlots() != 0) {
            throw new IllegalArgumentException("SignBlockEntity requires a block entity type with no inventory");
        }
    }

    public String getLine(int line) {
        return getString(key(line), "");
    }

    public void setLine(int line, String text) {
        putString(key(line), text == null ? "" : text);
    }

    public void setLines(String... lines) {
        if (lines == null) {
            throw new IllegalArgumentException("lines must not be null");
        }
        for (int index = 0; index < LINE_COUNT; index++) {
            setLine(index, index < lines.length ? lines[index] : "");
        }
    }

    public String[] lines() {
        String[] result = new String[LINE_COUNT];
        for (int index = 0; index < LINE_COUNT; index++) {
            result[index] = getLine(index);
        }
        return result;
    }

    public String color() {
        return getString(KEY_COLOR, "black");
    }

    public void setColor(String color) {
        if (color == null || color.isBlank()) {
            throw new IllegalArgumentException("Sign colour must not be blank");
        }
        putString(KEY_COLOR, color);
    }

    private static String key(int line) {
        if (line < 0 || line >= LINE_COUNT) {
            throw new IndexOutOfBoundsException("Sign line " + line + " outside [0, " + LINE_COUNT + ")");
        }
        return LINE_KEYS[line];
    }
}
