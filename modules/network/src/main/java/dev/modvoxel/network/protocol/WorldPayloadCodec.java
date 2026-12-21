package dev.modvoxel.network.protocol;

import dev.modvoxel.api.math.BlockPos;

/**
 * 用于世界同步数据包的有效负载编解码器：区块请求/数据、方块更改和权威方块编辑请求/结果。
 */
final class WorldPayloadCodec implements PayloadCodec {

    static final WorldPayloadCodec INSTANCE = new WorldPayloadCodec();

    private WorldPayloadCodec() {
    }

    @Override
    public boolean handles(int id) {
        return switch (id) {
            case PacketIds.CHUNK_REQUEST,
                    PacketIds.CHUNK_DATA,
                    PacketIds.BLOCK_CHANGE,
                    PacketIds.BLOCK_EDIT_REQUEST,
                    PacketIds.BLOCK_EDIT_RESULT -> true;
            default -> false;
        };
    }

    @Override
    public void write(PacketWriter writer, Packet packet) throws ProtocolException {
        switch (packet) {
            case Packet.ChunkRequest request -> {
                writer.writeInt(request.chunkX());
                writer.writeInt(request.chunkZ());
            }
            case Packet.ChunkData chunk -> ChunkWireCodec.write(writer, chunk);
            case Packet.BlockChange change -> {
                writer.writeBlockPos(new BlockPos(change.x(), change.y(), change.z()));
                writer.writeBlockState(change.state());
            }
            case Packet.BlockEditRequest request -> {
                writer.writeLong(request.sequenceId());
                writer.writeByte(request.action().wireId());
                writer.writeBlockPos(request.target());
                writer.writeVarInt(request.face());
                writer.writeVarInt(request.hotbarSlot());
                writer.writeBoolean(request.expectedState() != null);
                if (request.expectedState() != null) {
                    writer.writeBlockState(request.expectedState());
                }
            }
            case Packet.BlockEditResult result -> {
                writer.writeLong(result.sequenceId());
                writer.writeBoolean(result.accepted());
                writer.writeString(result.reason(), Protocol.MAX_EDIT_REASON_LENGTH);
                writer.writeBoolean(result.correctedState() != null);
                if (result.correctedState() != null) {
                    writer.writeBlockState(result.correctedState());
                }
            }
            default -> throw new IllegalArgumentException(
                    "Packet " + packet.getClass().getSimpleName() + " is not a world packet");
        }
    }

    @Override
    public Packet read(PacketReader reader, int id) throws ProtocolException {
        return switch (id) {
            case PacketIds.CHUNK_REQUEST -> {
                int chunkX = reader.readInt();
                int chunkZ = reader.readInt();
                PayloadValidation.requireChunkCoordinate(chunkX, "chunkX");
                PayloadValidation.requireChunkCoordinate(chunkZ, "chunkZ");
                yield new Packet.ChunkRequest(chunkX, chunkZ);
            }
            case PacketIds.CHUNK_DATA -> ChunkWireCodec.read(reader);
            case PacketIds.BLOCK_CHANGE -> {
                BlockPos pos = reader.readBlockPos();
                yield new Packet.BlockChange(pos.x(), pos.y(), pos.z(), reader.readBlockState());
            }
            case PacketIds.BLOCK_EDIT_REQUEST -> readBlockEditRequest(reader);
            case PacketIds.BLOCK_EDIT_RESULT -> readBlockEditResult(reader);
            default -> throw new ProtocolException(
                    "Codec mismatch for world packet id 0x" + Integer.toHexString(id));
        };
    }

    private static Packet.BlockEditRequest readBlockEditRequest(PacketReader reader)
            throws ProtocolException {
        long sequenceId = reader.readLong();
        BlockEditAction action = BlockEditAction.fromWire(reader.readUnsignedByte());
        BlockPos target = reader.readBlockPos();
        int face = reader.readVarInt();
        if (face < 0 || face > 5) {
            throw new ProtocolException("Block edit face " + face + " outside [0, 5]");
        }
        int hotbarSlot = reader.readVarInt();
        if (hotbarSlot < 0 || hotbarSlot >= Protocol.HOTBAR_SIZE) {
            throw new ProtocolException(
                    "Block edit hotbarSlot " + hotbarSlot + " outside [0, "
                            + (Protocol.HOTBAR_SIZE - 1) + "]");
        }
        WireBlockState expected = reader.readBoolean() ? reader.readBlockState() : null;
        return new Packet.BlockEditRequest(sequenceId, action, target, face, hotbarSlot, expected);
    }

    private static Packet.BlockEditResult readBlockEditResult(PacketReader reader)
            throws ProtocolException {
        long sequenceId = reader.readLong();
        boolean accepted = reader.readBoolean();
        String reason = reader.readString(Protocol.MAX_EDIT_REASON_LENGTH);
        WireBlockState corrected = reader.readBoolean() ? reader.readBlockState() : null;
        return new Packet.BlockEditResult(sequenceId, accepted, reason, corrected);
    }
}
