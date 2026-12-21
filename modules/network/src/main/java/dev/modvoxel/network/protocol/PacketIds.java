package dev.modvoxel.network.protocol;

/**
 * 协议版本 1 的数字数据包 id。
 */
public final class PacketIds {

    public static final int STATUS_REQUEST = 0x00;
    public static final int STATUS_RESPONSE = 0x01;
    public static final int HELLO = 0x02;
    public static final int LOGIN_ACCEPTED = 0x03;
    public static final int LOGIN_REJECTED = 0x04;
    public static final int KEEPALIVE_REQUEST = 0x05;
    public static final int KEEPALIVE_RESPONSE = 0x06;
    public static final int DISCONNECT = 0x07;
    public static final int CHUNK_REQUEST = 0x08;
    public static final int CHUNK_DATA = 0x09;
    public static final int BLOCK_CHANGE = 0x0A;
    public static final int PLAYER_JOIN = 0x0B;
    public static final int PLAYER_LEAVE = 0x0C;
    public static final int PLAYER_MOVE = 0x0D;
    public static final int CLIENT_MOVE = 0x0E;
    public static final int CHAT_MESSAGE = 0x0F;
    public static final int CHAT_SEND = 0x10;
    public static final int INVENTORY_SNAPSHOT = 0x11;
    public static final int HELD_SLOT = 0x12;
    public static final int HELD_SLOT_UPDATE = 0x13;
    public static final int BLOCK_EDIT_REQUEST = 0x14;
    public static final int BLOCK_EDIT_RESULT = 0x15;
    public static final int INVENTORY_UPDATE = 0x16;
    public static final int PLAYER_SURVIVAL_UPDATE = 0x17;
    public static final int RESPAWN_REQUEST = 0x18;
    public static final int EQUIP_REQUEST = 0x19;
    public static final int EQUIPMENT_UPDATE = 0x1A;
    public static final int CONTAINER_OPEN_REQUEST = 0x1B;
    public static final int CONTAINER_OPEN = 0x1C;
    public static final int CONTAINER_OPEN_REJECTED = 0x1D;
    public static final int CONTAINER_SLOT_UPDATE = 0x1E;
    public static final int CONTAINER_CURSOR_UPDATE = 0x1F;
    public static final int CONTAINER_CLICK = 0x20;
    public static final int CONTAINER_REJECT = 0x21;
    public static final int CONTAINER_CLOSE = 0x22;
    public static final int ENTITY_SPAWN = 0x23;
    public static final int ENTITY_UPDATE = 0x24;
    public static final int ENTITY_REMOVE = 0x25;
    public static final int USE_ITEM_REQUEST = 0x26;
    public static final int USE_ITEM_RESULT = 0x27;
    public static final int USE_BLOCK_REQUEST = 0x28;
    public static final int USE_BLOCK_RESULT = 0x29;
    public static final int RESPAWN_POINT_UPDATE = 0x2A;

    private PacketIds() {
    }
}
