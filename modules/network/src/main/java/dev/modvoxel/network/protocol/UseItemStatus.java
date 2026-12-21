package dev.modvoxel.network.protocol;

/**
 * 权威消耗品使用结果状态。
 */
public enum UseItemStatus {
    STARTED(0),
    CONSUMED(1),
    CANCELLED(2),
    FULL(3),
    REJECTED(4);

    private final int wireId;

    UseItemStatus(int wireId) {
        this.wireId = wireId;
    }

    public int wireId() {
        return wireId;
    }

    public boolean active() {
        return this == STARTED;
    }

    public static UseItemStatus fromWire(int wireId) throws ProtocolException {
        return switch (wireId) {
            case 0 -> STARTED;
            case 1 -> CONSUMED;
            case 2 -> CANCELLED;
            case 3 -> FULL;
            case 4 -> REJECTED;
            default -> throw new ProtocolException("Unknown use-item status " + wireId);
        };
    }
}
