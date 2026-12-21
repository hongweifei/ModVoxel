package dev.modvoxel.network.protocol;

import java.util.ArrayList;
import java.util.List;

/**
 * 用于玩家存在、移动、库存、持有槽位、生存和装备数据包的有效负载编解码器。
 */
final class PlayerPayloadCodec implements PayloadCodec {

    static final PlayerPayloadCodec INSTANCE = new PlayerPayloadCodec();

    private PlayerPayloadCodec() {
    }

    @Override
    public boolean handles(int id) {
        return switch (id) {
            case PacketIds.PLAYER_JOIN,
                    PacketIds.PLAYER_LEAVE,
                    PacketIds.PLAYER_MOVE,
                    PacketIds.CLIENT_MOVE,
                    PacketIds.INVENTORY_SNAPSHOT,
                    PacketIds.HELD_SLOT,
                    PacketIds.HELD_SLOT_UPDATE,
                    PacketIds.INVENTORY_UPDATE,
                    PacketIds.PLAYER_SURVIVAL_UPDATE,
                    PacketIds.RESPAWN_REQUEST,
                    PacketIds.EQUIP_REQUEST,
                    PacketIds.EQUIPMENT_UPDATE -> true;
            default -> false;
        };
    }

    @Override
    public void write(PacketWriter writer, Packet packet) throws ProtocolException {
        switch (packet) {
            case Packet.PlayerJoin join -> {
                writer.writeLong(join.playerId());
                writer.writeString(join.username(), Protocol.MAX_USERNAME_WIRE_LENGTH);
                writer.writeFiniteDouble(join.x(), "x");
                writer.writeFiniteDouble(join.y(), "y");
                writer.writeFiniteDouble(join.z(), "z");
                writer.writeFiniteFloat(join.yaw(), "yaw");
                writer.writeFiniteFloat(join.pitch(), "pitch");
            }
            case Packet.PlayerLeave leave -> writer.writeLong(leave.playerId());
            case Packet.PlayerMove move -> {
                writer.writeLong(move.playerId());
                writer.writeFiniteDouble(move.x(), "x");
                writer.writeFiniteDouble(move.y(), "y");
                writer.writeFiniteDouble(move.z(), "z");
                writer.writeFiniteFloat(move.yaw(), "yaw");
                writer.writeFiniteFloat(move.pitch(), "pitch");
            }
            case Packet.ClientMove move -> {
                writer.writeFiniteDouble(move.x(), "x");
                writer.writeFiniteDouble(move.y(), "y");
                writer.writeFiniteDouble(move.z(), "z");
                writer.writeFiniteFloat(move.yaw(), "yaw");
                writer.writeFiniteFloat(move.pitch(), "pitch");
            }
            case Packet.InventorySnapshot snapshot -> {
                writer.writeLong(snapshot.revision());
                writer.writeVarInt(snapshot.heldSlot());
                writer.writeVarInt(snapshot.slots().size());
                for (WireSlot slot : snapshot.slots()) {
                    writer.writeSlot(slot);
                }
            }
            case Packet.HeldSlot held -> writer.writeVarInt(held.index());
            case Packet.HeldSlotUpdate held -> {
                writer.writeLong(held.playerId());
                writer.writeLong(held.revision());
                writer.writeVarInt(held.heldSlot());
            }
            case Packet.InventoryUpdate update -> {
                writer.writeLong(update.revision());
                writer.writeVarInt(update.slotIndex());
                writer.writeSlot(update.slot());
            }
            case Packet.PlayerSurvivalUpdate survival -> {
                writer.writeLong(survival.playerId());
                writer.writeLong(survival.revision());
                writer.writeFiniteDouble(survival.health(), "health");
                writer.writeVarInt(survival.food());
                writer.writeFiniteFloat(survival.saturation(), "saturation");
                writer.writeFiniteFloat(survival.exhaustion(), "exhaustion");
                writer.writeVarInt(survival.airSupply());
                writer.writeBoolean(survival.dead());
            }
            case Packet.RespawnRequest ignored -> {
            }
            case Packet.EquipRequest equip -> {
                writer.writeByte(equip.slot().ordinal());
                writer.writeVarInt(equip.inventorySlot());
            }
            case Packet.EquipmentUpdate equipment -> {
                writer.writeLong(equipment.playerId());
                writer.writeLong(equipment.revision());
                for (WireSlot slot : equipment.slots()) {
                    writer.writeSlot(slot);
                }
            }
            default -> throw new IllegalArgumentException(
                    "Packet " + packet.getClass().getSimpleName() + " is not a player packet");
        }
    }

    @Override
    public Packet read(PacketReader reader, int id) throws ProtocolException {
        return switch (id) {
            case PacketIds.PLAYER_JOIN -> new Packet.PlayerJoin(
                    reader.readLong(),
                    reader.readString(Protocol.MAX_USERNAME_WIRE_LENGTH),
                    reader.readFiniteDouble("x"),
                    reader.readFiniteDouble("y"),
                    reader.readFiniteDouble("z"),
                    reader.readFiniteFloat("yaw"),
                    reader.readFiniteFloat("pitch"));
            case PacketIds.PLAYER_LEAVE -> new Packet.PlayerLeave(reader.readLong());
            case PacketIds.PLAYER_MOVE -> new Packet.PlayerMove(
                    reader.readLong(),
                    reader.readFiniteDouble("x"),
                    reader.readFiniteDouble("y"),
                    reader.readFiniteDouble("z"),
                    reader.readFiniteFloat("yaw"),
                    reader.readFiniteFloat("pitch"));
            case PacketIds.CLIENT_MOVE -> new Packet.ClientMove(
                    reader.readFiniteDouble("x"),
                    reader.readFiniteDouble("y"),
                    reader.readFiniteDouble("z"),
                    reader.readFiniteFloat("yaw"),
                    reader.readFiniteFloat("pitch"));
            case PacketIds.INVENTORY_SNAPSHOT -> readInventorySnapshot(reader);
            case PacketIds.HELD_SLOT -> new Packet.HeldSlot(PayloadValidation.readHeldSlot(reader));
            case PacketIds.HELD_SLOT_UPDATE -> new Packet.HeldSlotUpdate(
                    reader.readLong(),
                    PayloadValidation.readRevision(reader),
                    PayloadValidation.readHeldSlot(reader));
            case PacketIds.INVENTORY_UPDATE -> new Packet.InventoryUpdate(
                    PayloadValidation.readRevision(reader),
                    PayloadValidation.readInventorySlotIndex(reader),
                    reader.readSlot());
            case PacketIds.PLAYER_SURVIVAL_UPDATE -> new Packet.PlayerSurvivalUpdate(
                    reader.readLong(),
                    PayloadValidation.readRevision(reader),
                    reader.readFiniteDouble("health"),
                    PayloadValidation.readSurvivalFood(reader),
                    reader.readFiniteFloat("saturation"),
                    reader.readFiniteFloat("exhaustion"),
                    PayloadValidation.readAirSupply(reader),
                    reader.readBoolean());
            case PacketIds.RESPAWN_REQUEST -> new Packet.RespawnRequest();
            case PacketIds.EQUIP_REQUEST -> new Packet.EquipRequest(
                    PayloadValidation.readEquipmentSlot(reader),
                    PayloadValidation.readPlayerInventorySlot(reader));
            case PacketIds.EQUIPMENT_UPDATE -> readEquipmentUpdate(reader);
            default -> throw new ProtocolException(
                    "Codec mismatch for player packet id 0x" + Integer.toHexString(id));
        };
    }

    private static Packet.InventorySnapshot readInventorySnapshot(PacketReader reader)
            throws ProtocolException {
        long revision = PayloadValidation.readRevision(reader);
        int heldSlot = PayloadValidation.readHeldSlot(reader);
        int slotCount = reader.readVarInt();
        if (slotCount < 1 || slotCount > Protocol.MAX_INVENTORY_SLOTS) {
            throw new ProtocolException(
                    "Inventory slot count " + slotCount + " outside [1, "
                            + Protocol.MAX_INVENTORY_SLOTS + "]");
        }
        List<WireSlot> slots = new ArrayList<>(slotCount);
        for (int index = 0; index < slotCount; index++) {
            slots.add(reader.readSlot());
        }
        return new Packet.InventorySnapshot(revision, heldSlot, slots);
    }

    private static Packet.EquipmentUpdate readEquipmentUpdate(PacketReader reader)
            throws ProtocolException {
        long playerId = reader.readLong();
        long revision = PayloadValidation.readRevision(reader);
        List<WireSlot> slots = new ArrayList<>(Protocol.EQUIPMENT_SLOT_COUNT);
        for (int index = 0; index < Protocol.EQUIPMENT_SLOT_COUNT; index++) {
            slots.add(reader.readSlot());
        }
        return new Packet.EquipmentUpdate(playerId, revision, slots);
    }
}
