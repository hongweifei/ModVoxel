package dev.modvoxel.network.protocol;

/**
 * 容器 {@link Packet.ContainerClick} 的点击模式。
 */
public enum ContainerClickMode {
    /** 左键单击；需要按钮 0。使用玩家的光标堆栈拾取/放置/合并/交换。 */
    CLICK(0, 0),
    /** 右键单击；需要按钮 1. 拿起一半或放置一个物品。 */
    RIGHT_CLICK(1, 1),
    /** 按住 Shift 键单击；需要按钮 0。在玩家和容器之间快速移动堆栈。 */
    SHIFT_CLICK(2, 0);

    private final int wireId;
    private final int requiredButton;

    ContainerClickMode(int wireId, int requiredButton) {
        this.wireId = wireId;
        this.requiredButton = requiredButton;
    }

    public int wireId() {
        return wireId;
    }

    public int requiredButton() {
        return requiredButton;
    }

    public static ContainerClickMode fromWire(int wireId) throws ProtocolException {
        return switch (wireId) {
            case 0 -> CLICK;
            case 1 -> RIGHT_CLICK;
            case 2 -> SHIFT_CLICK;
            default -> throw new ProtocolException("Unknown container click mode " + wireId);
        };
    }
}
