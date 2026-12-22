package dev.modvoxel.network.protocol;

import dev.modvoxel.api.ResourceLocation;

/**
 * 用于远程实体生成、更新和删除数据包的有效负载编解码器。
 */
final class EntityPayloadCodec implements PayloadCodec {

    static final EntityPayloadCodec INSTANCE = new EntityPayloadCodec();

    private EntityPayloadCodec() {
    }

    @Override
    public boolean handles(int id) {
        return switch (id) {
            case PacketIds.ENTITY_SPAWN, PacketIds.ENTITY_UPDATE, PacketIds.ENTITY_REMOVE,
                    PacketIds.ENTITY_INTERACT_REQUEST, PacketIds.ENTITY_INTERACT_RESULT,
                    PacketIds.VEHICLE_CONTROL -> true;
            default -> false;
        };
    }

    @Override
    public void write(PacketWriter writer, Packet packet) throws ProtocolException {
        switch (packet) {
            case Packet.EntitySpawn spawn -> {
                writer.writeVarInt(spawn.entityId());
                writer.writeResourceLocation(spawn.entityType());
                writer.writeFiniteDouble(spawn.x(), "x");
                writer.writeFiniteDouble(spawn.y(), "y");
                writer.writeFiniteDouble(spawn.z(), "z");
                writer.writeFiniteFloat(spawn.yaw(), "yaw");
                writer.writeFiniteFloat(spawn.pitch(), "pitch");
                writer.writeFiniteDouble(spawn.velocityX(), "velocityX");
                writer.writeFiniteDouble(spawn.velocityY(), "velocityY");
                writer.writeFiniteDouble(spawn.velocityZ(), "velocityZ");
                writer.writeFiniteDouble(spawn.health(), "health");
                writer.writeFiniteDouble(spawn.maxHealth(), "maxHealth");
                writer.writeByte(spawn.flags());
                writer.writeSlot(spawn.itemStack());
            }
            case Packet.EntityUpdate update -> {
                writer.writeVarInt(update.entityId());
                writer.writeFiniteDouble(update.x(), "x");
                writer.writeFiniteDouble(update.y(), "y");
                writer.writeFiniteDouble(update.z(), "z");
                writer.writeFiniteFloat(update.yaw(), "yaw");
                writer.writeFiniteFloat(update.pitch(), "pitch");
                writer.writeFiniteDouble(update.velocityX(), "velocityX");
                writer.writeFiniteDouble(update.velocityY(), "velocityY");
                writer.writeFiniteDouble(update.velocityZ(), "velocityZ");
                writer.writeFiniteDouble(update.health(), "health");
                writer.writeByte(update.flags());
                writer.writeVarInt(update.itemCount());
            }
            case Packet.EntityRemove remove -> {
                writer.writeVarInt(remove.entityId());
                writer.writeString(remove.reason(), Protocol.MAX_ENTITY_REASON_LENGTH);
            }
            case Packet.EntityInteractRequest request -> {
                writer.writeLong(request.sequenceId());
                writer.writeVarInt(request.entityId());
                writer.writeByte(request.action().wireId());
            }
            case Packet.EntityInteractResult result -> {
                writer.writeLong(result.sequenceId());
                writer.writeBoolean(result.accepted());
                writer.writeString(result.reason(), Protocol.MAX_EDIT_REASON_LENGTH);
            }
            case Packet.VehicleControl control -> {
                writer.writeVarInt(control.entityId());
                writer.writeFiniteFloat(control.forward(), "forward");
                writer.writeFiniteFloat(control.strafe(), "strafe");
                writer.writeBoolean(control.jumping());
            }
            default -> throw new IllegalArgumentException(
                    "Packet " + packet.getClass().getSimpleName() + " is not an entity packet");
        }
    }

    @Override
    public Packet read(PacketReader reader, int id) throws ProtocolException {
        return switch (id) {
            case PacketIds.ENTITY_SPAWN -> readSpawn(reader);
            case PacketIds.ENTITY_UPDATE -> new Packet.EntityUpdate(
                    PayloadValidation.readEntityId(reader),
                    reader.readFiniteDouble("x"),
                    reader.readFiniteDouble("y"),
                    reader.readFiniteDouble("z"),
                    reader.readFiniteFloat("yaw"),
                    reader.readFiniteFloat("pitch"),
                    reader.readFiniteDouble("velocityX"),
                    reader.readFiniteDouble("velocityY"),
                    reader.readFiniteDouble("velocityZ"),
                    reader.readFiniteDouble("health"),
                    PayloadValidation.readEntityFlags(reader),
                    PayloadValidation.readEntityItemCount(reader));
            case PacketIds.ENTITY_REMOVE -> new Packet.EntityRemove(
                    PayloadValidation.readEntityId(reader),
                    reader.readString(Protocol.MAX_ENTITY_REASON_LENGTH));
            case PacketIds.ENTITY_INTERACT_REQUEST -> new Packet.EntityInteractRequest(
                    PayloadValidation.readNonNegativeLong(reader, "sequenceId"),
                    PayloadValidation.readEntityId(reader),
                    EntityInteractAction.fromWireId(reader.readUnsignedByte()));
            case PacketIds.ENTITY_INTERACT_RESULT -> new Packet.EntityInteractResult(
                    PayloadValidation.readNonNegativeLong(reader, "sequenceId"),
                    reader.readBoolean(),
                    reader.readString(Protocol.MAX_EDIT_REASON_LENGTH));
            case PacketIds.VEHICLE_CONTROL -> new Packet.VehicleControl(
                    PayloadValidation.readEntityId(reader),
                    reader.readFiniteFloat("forward"),
                    reader.readFiniteFloat("strafe"),
                    reader.readBoolean());
            default -> throw new ProtocolException(
                    "Codec mismatch for entity packet id 0x" + Integer.toHexString(id));
        };
    }

    private static Packet.EntitySpawn readSpawn(PacketReader reader) throws ProtocolException {
        int entityId = PayloadValidation.readEntityId(reader);
        ResourceLocation type = reader.readResourceLocation();
        double x = reader.readFiniteDouble("x");
        double y = reader.readFiniteDouble("y");
        double z = reader.readFiniteDouble("z");
        float yaw = reader.readFiniteFloat("yaw");
        float pitch = reader.readFiniteFloat("pitch");
        double vx = reader.readFiniteDouble("velocityX");
        double vy = reader.readFiniteDouble("velocityY");
        double vz = reader.readFiniteDouble("velocityZ");
        double health = reader.readFiniteDouble("health");
        double maxHealth = reader.readFiniteDouble("maxHealth");
        int flags = PayloadValidation.readEntityFlags(reader);
        WireSlot itemStack = reader.readSlot();
        return new Packet.EntitySpawn(entityId, type, x, y, z, yaw, pitch, vx, vy, vz,
                health, maxHealth, flags, itemStack);
    }
}
