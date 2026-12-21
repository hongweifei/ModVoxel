package dev.modvoxel.network.protocol;

/**
 * 用于会话生命周期和聊天数据包的有效负载编解码器：状态、登录、保持活动、断开连接和聊天消息。
 */
final class SessionPayloadCodec implements PayloadCodec {

    static final SessionPayloadCodec INSTANCE = new SessionPayloadCodec();

    private SessionPayloadCodec() {
    }

    @Override
    public boolean handles(int id) {
        return switch (id) {
            case PacketIds.STATUS_REQUEST,
                    PacketIds.STATUS_RESPONSE,
                    PacketIds.HELLO,
                    PacketIds.LOGIN_ACCEPTED,
                    PacketIds.LOGIN_REJECTED,
                    PacketIds.KEEPALIVE_REQUEST,
                    PacketIds.KEEPALIVE_RESPONSE,
                    PacketIds.DISCONNECT,
                    PacketIds.CHAT_MESSAGE,
                    PacketIds.CHAT_SEND -> true;
            default -> false;
        };
    }

    @Override
    public void write(PacketWriter writer, Packet packet) throws ProtocolException {
        switch (packet) {
            case Packet.StatusRequest ignored -> {
            }
            case Packet.StatusResponse status -> {
                writer.writeVarInt(status.protocolVersion());
                writer.writeString(status.serverVersion(), Protocol.MAX_VERSION_STRING_LENGTH);
                writer.writeString(status.motd(), Protocol.MAX_MOTD_LENGTH);
                writer.writeVarInt(status.players());
                writer.writeVarInt(status.maxPlayers());
            }
            case Packet.Hello hello -> {
                writer.writeInt(Protocol.MAGIC);
                writer.writeVarInt(hello.protocolVersion());
                writer.writeString(hello.username(), Protocol.MAX_USERNAME_WIRE_LENGTH);
                writer.writeString(hello.contentFingerprint(), Protocol.CONTENT_FINGERPRINT_LENGTH);
            }
            case Packet.LoginAccepted accepted -> {
                writer.writeLong(accepted.playerId());
                writer.writeLong(accepted.seed());
                writer.writeResourceLocation(accepted.dimensionId());
                writer.writeFiniteDouble(accepted.spawnX(), "spawnX");
                writer.writeFiniteDouble(accepted.spawnY(), "spawnY");
                writer.writeFiniteDouble(accepted.spawnZ(), "spawnZ");
            }
            case Packet.LoginRejected rejected ->
                    writer.writeString(rejected.reason(), Protocol.MAX_MOTD_LENGTH);
            case Packet.KeepaliveRequest keepalive -> writer.writeLong(keepalive.token());
            case Packet.KeepaliveResponse keepalive -> writer.writeLong(keepalive.token());
            case Packet.Disconnect disconnect ->
                    writer.writeString(disconnect.reason(), Protocol.MAX_MOTD_LENGTH);
            case Packet.ChatMessage chat -> {
                writer.writeString(chat.sender(), Protocol.MAX_USERNAME_WIRE_LENGTH);
                writer.writeString(chat.message(), Protocol.MAX_CHAT_LENGTH);
            }
            case Packet.ChatSend chat ->
                    writer.writeString(chat.message(), Protocol.MAX_CHAT_LENGTH);
            default -> throw new IllegalArgumentException(
                    "Packet " + packet.getClass().getSimpleName() + " is not a session packet");
        }
    }

    @Override
    public Packet read(PacketReader reader, int id) throws ProtocolException {
        return switch (id) {
            case PacketIds.STATUS_REQUEST -> new Packet.StatusRequest();
            case PacketIds.STATUS_RESPONSE -> new Packet.StatusResponse(
                    reader.readVarInt(),
                    reader.readString(Protocol.MAX_VERSION_STRING_LENGTH),
                    reader.readString(Protocol.MAX_MOTD_LENGTH),
                    PayloadValidation.readNonNegativeVarInt(reader, "players"),
                    PayloadValidation.readNonNegativeVarInt(reader, "maxPlayers"));
            case PacketIds.HELLO -> readHello(reader);
            case PacketIds.LOGIN_ACCEPTED -> new Packet.LoginAccepted(
                    reader.readLong(),
                    reader.readLong(),
                    reader.readResourceLocation(),
                    reader.readFiniteDouble("spawnX"),
                    reader.readFiniteDouble("spawnY"),
                    reader.readFiniteDouble("spawnZ"));
            case PacketIds.LOGIN_REJECTED ->
                    new Packet.LoginRejected(reader.readString(Protocol.MAX_MOTD_LENGTH));
            case PacketIds.KEEPALIVE_REQUEST -> new Packet.KeepaliveRequest(reader.readLong());
            case PacketIds.KEEPALIVE_RESPONSE -> new Packet.KeepaliveResponse(reader.readLong());
            case PacketIds.DISCONNECT ->
                    new Packet.Disconnect(reader.readString(Protocol.MAX_MOTD_LENGTH));
            case PacketIds.CHAT_MESSAGE -> new Packet.ChatMessage(
                    reader.readString(Protocol.MAX_USERNAME_WIRE_LENGTH),
                    reader.readString(Protocol.MAX_CHAT_LENGTH));
            case PacketIds.CHAT_SEND ->
                    new Packet.ChatSend(reader.readString(Protocol.MAX_CHAT_LENGTH));
            default -> throw new ProtocolException(
                    "Codec mismatch for session packet id 0x" + Integer.toHexString(id));
        };
    }

    private static Packet.Hello readHello(PacketReader reader) throws ProtocolException {
        int magic = reader.readInt();
        if (magic != Protocol.MAGIC) {
            throw new ProtocolException(
                    "Bad Hello magic 0x" + Integer.toHexString(magic)
                            + " (expected 0x" + Integer.toHexString(Protocol.MAGIC) + ")");
        }
        int version = reader.readVarInt();
        String username = reader.readString(Protocol.MAX_USERNAME_WIRE_LENGTH);
        String fingerprint = reader.readString(Protocol.CONTENT_FINGERPRINT_LENGTH);
        return new Packet.Hello(version, username, fingerprint);
    }
}
