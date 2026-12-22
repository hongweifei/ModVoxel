package dev.modvoxel.network.protocol;

/** 客户端对实体请求的交互种类。 */
public enum EntityInteractAction {
    INTERACT(1),
    MOUNT(2),
    DISMOUNT(3),
    OPEN_INVENTORY(4);

    private final int wireId;

    EntityInteractAction(int wireId) {
        this.wireId = wireId;
    }

    public int wireId() {
        return wireId;
    }

    public static EntityInteractAction fromWireId(int id) {
        for (EntityInteractAction action : values()) {
            if (action.wireId == id) {
                return action;
            }
        }
        throw new IllegalArgumentException("Unknown entity interact action id " + id);
    }
}
