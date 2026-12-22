package dev.modvoxel.network.protocol;

import dev.modvoxel.api.ResourceLocation;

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
                    PacketIds.EQUIPMENT_UPDATE,
                    PacketIds.USE_ITEM_REQUEST,
                    PacketIds.USE_ITEM_RESULT,
                    PacketIds.USE_BLOCK_REQUEST,
                    PacketIds.USE_BLOCK_RESULT,
                    PacketIds.RESPAWN_POINT_UPDATE,
                    PacketIds.PLAYER_EXPERIENCE_UPDATE,
                    PacketIds.PLAYER_EFFECTS_UPDATE,
                    PacketIds.PLAYER_MOUNT_UPDATE -> true;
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
                writer.writeBoolean(move.onGround());
                writer.writeBoolean(move.flying());
            }
            case Packet.UseItemRequest request -> {
                writer.writeLong(request.sequenceId());
                writer.writeByte(request.action().wireId());
                writer.writeVarInt(request.hotbarSlot());
            }
            case Packet.UseItemResult result -> {
                writer.writeLong(result.playerId());
                writer.writeLong(result.sequenceId());
                writer.writeVarInt(result.hotbarSlot());
                writer.writeByte(result.status().wireId());
                writer.writeVarInt(result.ticksUsed());
                writer.writeVarInt(result.requiredTicks());
                writer.writeString(result.reason(), Protocol.MAX_EDIT_REASON_LENGTH);
            }
            case Packet.UseBlockRequest request -> {
                writer.writeLong(request.sequenceId());
                writer.writeBlockPos(request.position());
            }
            case Packet.UseBlockResult result -> {
                writer.writeLong(result.sequenceId());
                writer.writeBoolean(result.accepted());
                writer.writeString(result.reason(), Protocol.MAX_EDIT_REASON_LENGTH);
            }
            case Packet.RespawnPointUpdate update -> {
                writer.writeLong(update.playerId());
                writer.writeLong(update.revision());
                writer.writeBoolean(update.hasRespawnPoint());
                if (update.hasRespawnPoint()) {
                    writer.writeResourceLocation(update.dimensionId());
                    writer.writeFiniteDouble(update.x(), "x");
                    writer.writeFiniteDouble(update.y(), "y");
                    writer.writeFiniteDouble(update.z(), "z");
                }
            }
            case Packet.PlayerExperienceUpdate experience -> {
                writer.writeLong(experience.playerId());
                writer.writeLong(experience.revision());
                writer.writeLong(experience.total());
                writer.writeVarInt(experience.level());
                writer.writeVarInt(experience.progress());
                writer.writeVarInt(experience.requiredForNext());
            }
            case Packet.PlayerMountUpdate mount -> {
                writer.writeLong(mount.playerId());
                writer.writeLong(mount.revision());
                writer.writeVarInt(mount.vehicleEntityId());
                writer.writeVarInt(mount.seat());
            }
            case Packet.PlayerEffectsUpdate effects -> {
                writer.writeLong(effects.playerId());
                writer.writeLong(effects.revision());
                writer.writeVarInt(effects.effects().size());
                for (Packet.PlayerEffectsUpdate.EffectEntry entry : effects.effects()) {
                    writer.writeResourceLocation(entry.effectId());
                    writer.writeVarInt(entry.durationTicks());
                    writer.writeVarInt(entry.amplifier());
                    writer.writeBoolean(entry.ambient());
                    writer.writeBoolean(entry.showParticles());
                }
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
                    reader.readFiniteFloat("pitch"),
                    reader.readBoolean(),
                    reader.readBoolean());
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
            case PacketIds.USE_ITEM_REQUEST -> new Packet.UseItemRequest(
                    reader.readLong(),
                    UseItemAction.fromWire(reader.readUnsignedByte()),
                    PayloadValidation.readHeldSlot(reader));
            case PacketIds.USE_ITEM_RESULT -> readUseItemResult(reader);
            case PacketIds.USE_BLOCK_REQUEST -> new Packet.UseBlockRequest(
                    reader.readLong(), reader.readBlockPos());
            case PacketIds.USE_BLOCK_RESULT -> new Packet.UseBlockResult(
                    reader.readLong(),
                    reader.readBoolean(),
                    reader.readString(Protocol.MAX_EDIT_REASON_LENGTH));
            case PacketIds.RESPAWN_POINT_UPDATE -> readRespawnPointUpdate(reader);
            case PacketIds.PLAYER_EXPERIENCE_UPDATE -> new Packet.PlayerExperienceUpdate(
                    PayloadValidation.readNonNegativeLong(reader, "playerId"),
                    PayloadValidation.readRevision(reader),
                    PayloadValidation.readNonNegativeLong(reader, "experience total"),
                    PayloadValidation.readNonNegativeVarInt(reader, "experience level"),
                    PayloadValidation.readNonNegativeVarInt(reader, "experience progress"),
                    PayloadValidation.readNonNegativeVarInt(reader, "experience requiredForNext"));
            case PacketIds.PLAYER_EFFECTS_UPDATE -> readPlayerEffectsUpdate(reader);
            case PacketIds.PLAYER_MOUNT_UPDATE -> new Packet.PlayerMountUpdate(
                    PayloadValidation.readNonNegativeLong(reader, "playerId"),
                    PayloadValidation.readRevision(reader),
                    PayloadValidation.readNonNegativeVarInt(reader, "vehicleEntityId"),
                    PayloadValidation.readNonNegativeVarInt(reader, "seat"));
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

    private static Packet.UseItemResult readUseItemResult(PacketReader reader)
            throws ProtocolException {
        long playerId = PayloadValidation.readNonNegativeLong(reader, "playerId");
        long sequenceId = reader.readLong();
        int hotbarSlot = PayloadValidation.readHeldSlot(reader);
        UseItemStatus status = UseItemStatus.fromWire(reader.readUnsignedByte());
        int ticksUsed = PayloadValidation.readNonNegativeVarInt(reader, "ticksUsed");
        int requiredTicks = PayloadValidation.readNonNegativeVarInt(reader, "requiredTicks");
        String reason = reader.readString(Protocol.MAX_EDIT_REASON_LENGTH);
        return new Packet.UseItemResult(
                playerId, sequenceId, hotbarSlot, status, ticksUsed, requiredTicks, reason);
    }

    private static Packet.PlayerEffectsUpdate readPlayerEffectsUpdate(PacketReader reader)
            throws ProtocolException {
        long playerId = PayloadValidation.readNonNegativeLong(reader, "playerId");
        long revision = PayloadValidation.readRevision(reader);
        int count = reader.readVarInt();
        if (count < 0 || count > Protocol.MAX_PLAYER_EFFECTS) {
            throw new ProtocolException(
                    "player effects count " + count + " outside [0, " + Protocol.MAX_PLAYER_EFFECTS + "]");
        }
        List<Packet.PlayerEffectsUpdate.EffectEntry> entries = new ArrayList<>(count);
        for (int index = 0; index < count; index++) {
            ResourceLocation effectId = reader.readResourceLocation();
            int duration = PayloadValidation.readNonNegativeVarInt(reader, "effect duration");
            int amplifier = PayloadValidation.readNonNegativeVarInt(reader, "effect amplifier");
            if (duration < 1 || duration > Protocol.MAX_EFFECT_DURATION_TICKS) {
                throw new ProtocolException("effect duration out of range: " + duration);
            }
            if (amplifier > Protocol.MAX_EFFECT_AMPLIFIER) {
                throw new ProtocolException("effect amplifier out of range: " + amplifier);
            }
            boolean ambient = reader.readBoolean();
            boolean showParticles = reader.readBoolean();
            entries.add(new Packet.PlayerEffectsUpdate.EffectEntry(
                    effectId, duration, amplifier, ambient, showParticles));
        }
        return new Packet.PlayerEffectsUpdate(playerId, revision, entries);
    }

    private static Packet.RespawnPointUpdate readRespawnPointUpdate(PacketReader reader)
            throws ProtocolException {
        long playerId = PayloadValidation.readNonNegativeLong(reader, "playerId");
        long revision = PayloadValidation.readRevision(reader);
        boolean present = reader.readBoolean();
        if (!present) {
            return new Packet.RespawnPointUpdate(playerId, revision, false, null, 0.0, 0.0, 0.0);
        }
        ResourceLocation dimension = reader.readResourceLocation();
        double x = reader.readFiniteDouble("x");
        double y = reader.readFiniteDouble("y");
        double z = reader.readFiniteDouble("z");
        return new Packet.RespawnPointUpdate(playerId, revision, true, dimension, x, y, z);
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
