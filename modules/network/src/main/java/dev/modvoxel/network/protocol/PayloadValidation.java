package dev.modvoxel.network.protocol;

import dev.modvoxel.api.content.EquipmentSlot;

/**
 * 共享边界检查解码的数据包字段。将它们保留在这里可以保证每个有效负载编解码器应用相同的限制。
 */
final class PayloadValidation {

    private PayloadValidation() {
    }

    static long readRevision(PacketReader reader) throws ProtocolException {
        long revision = reader.readLong();
        if (revision < 0) {
            throw new ProtocolException("Inventory revision must not be negative: " + revision);
        }
        return revision;
    }

    static int readHeldSlot(PacketReader reader) throws ProtocolException {
        int heldSlot = reader.readVarInt();
        if (heldSlot < 0 || heldSlot >= Protocol.HOTBAR_SIZE) {
            throw new ProtocolException(
                    "heldSlot " + heldSlot + " outside [0, " + (Protocol.HOTBAR_SIZE - 1) + "]");
        }
        return heldSlot;
    }

    static int readInventorySlotIndex(PacketReader reader) throws ProtocolException {
        int slotIndex = reader.readVarInt();
        if (slotIndex < 0 || slotIndex >= Protocol.MAX_INVENTORY_SLOTS) {
            throw new ProtocolException(
                    "Inventory slot index " + slotIndex + " outside [0, "
                            + (Protocol.MAX_INVENTORY_SLOTS - 1) + "]");
        }
        return slotIndex;
    }

    static int readNonNegativeVarInt(PacketReader reader, String name) throws ProtocolException {
        int value = reader.readVarInt();
        if (value < 0) {
            throw new ProtocolException(name + " must not be negative: " + value);
        }
        return value;
    }

    static long readNonNegativeVarLong(PacketReader reader, String name) throws ProtocolException {
        long value = reader.readVarLong();
        if (value < 0) {
            throw new ProtocolException(name + " must not be negative: " + value);
        }
        return value;
    }

    static long readContainerId(PacketReader reader) throws ProtocolException {
        long containerId = reader.readLong();
        if (containerId <= 0) {
            throw new ProtocolException("containerId must be positive, got " + containerId);
        }
        return containerId;
    }

    static long readNonNegativeLong(PacketReader reader, String name) throws ProtocolException {
        long value = reader.readLong();
        if (value < 0) {
            throw new ProtocolException(name + " must not be negative: " + value);
        }
        return value;
    }

    static int readContainerSlotIndex(PacketReader reader, String name) throws ProtocolException {
        int slotIndex = reader.readVarInt();
        if (slotIndex < 0 || slotIndex >= Protocol.MAX_CONTAINER_CLICK_SLOT_WIRE) {
            throw new ProtocolException(
                    name + " " + slotIndex + " outside [0, "
                            + (Protocol.MAX_CONTAINER_CLICK_SLOT_WIRE - 1) + "]");
        }
        return slotIndex;
    }

    static int readEntityId(PacketReader reader) throws ProtocolException {
        int entityId = reader.readVarInt();
        if (entityId < 0) {
            throw new ProtocolException("entityId must not be negative, got " + entityId);
        }
        return entityId;
    }

    static int readEntityFlags(PacketReader reader) throws ProtocolException {
        int flags = reader.readUnsignedByte();
        if (flags > 0xFF) {
            throw new ProtocolException("entity flags " + flags + " outside [0, 255]");
        }
        return flags;
    }

    static int readEntityItemCount(PacketReader reader) throws ProtocolException {
        int itemCount = reader.readVarInt();
        if (itemCount < 0 || itemCount > Protocol.MAX_ENTITY_ITEM_COUNT) {
            throw new ProtocolException(
                    "entity itemCount " + itemCount + " outside [0, "
                            + Protocol.MAX_ENTITY_ITEM_COUNT + "]");
        }
        return itemCount;
    }

    static EquipmentSlot readEquipmentSlot(PacketReader reader) throws ProtocolException {
        int ordinal = reader.readUnsignedByte();
        EquipmentSlot[] values = EquipmentSlot.values();
        if (ordinal >= values.length) {
            throw new ProtocolException("Invalid equipment slot ordinal " + ordinal);
        }
        return values[ordinal];
    }

    static int readPlayerInventorySlot(PacketReader reader) throws ProtocolException {
        int slot = reader.readVarInt();
        if (slot < 0 || slot >= Protocol.PLAYER_INVENTORY_SIZE) {
            throw new ProtocolException(
                    "inventorySlot " + slot + " outside [0, " + (Protocol.PLAYER_INVENTORY_SIZE - 1) + "]");
        }
        return slot;
    }

    static int readSurvivalFood(PacketReader reader) throws ProtocolException {
        int food = reader.readVarInt();
        if (food < 0 || food > Protocol.MAX_FOOD) {
            throw new ProtocolException("food " + food + " outside [0, " + Protocol.MAX_FOOD + "]");
        }
        return food;
    }

    static int readAirSupply(PacketReader reader) throws ProtocolException {
        int air = reader.readVarInt();
        if (air < 0 || air > Protocol.MAX_AIR_SUPPLY) {
            throw new ProtocolException(
                    "airSupply " + air + " outside [0, " + Protocol.MAX_AIR_SUPPLY + "]");
        }
        return air;
    }

    static void requireChunkCoordinate(int value, String name) throws ProtocolException {
        if (Math.abs((long) value) > Protocol.MAX_CHUNK_COORDINATE) {
            throw new ProtocolException(
                    name + " " + value + " exceeds maximum chunk coordinate "
                            + Protocol.MAX_CHUNK_COORDINATE);
        }
    }
}
