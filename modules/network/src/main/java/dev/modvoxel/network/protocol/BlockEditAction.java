package dev.modvoxel.network.protocol;

/**
 * 客户端{@link Packet.BlockEditRequest} 的动作。
 */
public enum BlockEditAction {
    BREAK(0),
    PLACE(1);

    private final int wireId;

    BlockEditAction(int wireId) {
        this.wireId = wireId;
    }

    public int wireId() {
        return wireId;
    }

    public static BlockEditAction fromWire(int wireId) throws ProtocolException {
        return switch (wireId) {
            case 0 -> BREAK;
            case 1 -> PLACE;
            default -> throw new ProtocolException("Unknown block edit action " + wireId);
        };
    }
}
