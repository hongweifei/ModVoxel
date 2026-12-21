package dev.modvoxel.network.protocol;

/**
 * 消耗品使用请求的线动作。{@code START} 在按住使用键时发送，{@code STOP} 在释放或取消时发送。
 */
public enum UseItemAction {
    START(0),
    STOP(1),
    THROW(2);

    private final int wireId;

    UseItemAction(int wireId) {
        this.wireId = wireId;
    }

    public int wireId() {
        return wireId;
    }

    public static UseItemAction fromWire(int wireId) throws ProtocolException {
        return switch (wireId) {
            case 0 -> START;
            case 1 -> STOP;
            case 2 -> THROW;
            default -> throw new ProtocolException("Unknown use-item action " + wireId);
        };
    }
}
