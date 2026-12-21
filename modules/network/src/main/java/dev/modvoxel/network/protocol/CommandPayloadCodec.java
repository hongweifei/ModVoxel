package dev.modvoxel.network.protocol;

import dev.modvoxel.api.ResourceLocation;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 命令目录/反馈/补全、游戏规则、时间天气与进度同步数据包的有效负载编解码器。
 */
final class CommandPayloadCodec implements PayloadCodec {

    static final CommandPayloadCodec INSTANCE = new CommandPayloadCodec();

    private CommandPayloadCodec() {
    }

    @Override
    public boolean handles(int id) {
        return switch (id) {
            case PacketIds.COMMAND_CATALOG,
                    PacketIds.COMMAND_FEEDBACK,
                    PacketIds.COMMAND_SUGGEST_REQUEST,
                    PacketIds.COMMAND_SUGGEST_RESPONSE,
                    PacketIds.GAME_RULE_UPDATE,
                    PacketIds.WORLD_TIME_UPDATE,
                    PacketIds.ADVANCEMENT_UPDATE,
                    PacketIds.ADVANCEMENT_SNAPSHOT -> true;
            default -> false;
        };
    }

    @Override
    public void write(PacketWriter writer, Packet packet) throws ProtocolException {
        switch (packet) {
            case Packet.CommandCatalog catalog -> {
                writer.writeVarLong(catalog.revision());
                writer.writeVarInt(catalog.commands().size());
                for (Packet.CommandCatalog.CommandInfo info : catalog.commands()) {
                    writer.writeString(info.name(), Protocol.MAX_COMMAND_TEXT_LENGTH);
                    writer.writeVarInt(info.aliases().size());
                    for (String alias : info.aliases()) {
                        writer.writeString(alias, Protocol.MAX_COMMAND_TEXT_LENGTH);
                    }
                    writer.writeString(info.usage(), Protocol.MAX_COMMAND_TEXT_LENGTH);
                    writer.writeString(info.description(), Protocol.MAX_COMMAND_TEXT_LENGTH);
                    writer.writeVarInt(info.permissionLevel());
                }
            }
            case Packet.CommandFeedback feedback -> {
                writer.writeBoolean(feedback.success());
                writer.writeString(feedback.message(), Protocol.MAX_CHAT_LENGTH);
            }
            case Packet.CommandSuggestRequest request -> {
                writer.writeVarLong(request.sequenceId());
                writer.writeString(request.input(), Protocol.MAX_CHAT_LENGTH);
            }
            case Packet.CommandSuggestResponse response -> {
                writer.writeVarLong(response.sequenceId());
                writer.writeString(response.prefix(), Protocol.MAX_CHAT_LENGTH);
                writer.writeVarInt(response.suggestions().size());
                for (String suggestion : response.suggestions()) {
                    writer.writeString(suggestion, Protocol.MAX_COMMAND_TEXT_LENGTH);
                }
            }
            case Packet.GameRuleUpdate update -> {
                writer.writeVarLong(update.revision());
                writer.writeVarInt(update.values().size());
                for (Map.Entry<String, String> entry : update.values().entrySet()) {
                    writer.writeString(entry.getKey(), 64);
                    writer.writeString(entry.getValue(), 64);
                }
            }
            case Packet.WorldTimeUpdate update -> {
                writer.writeVarLong(update.timeOfDay());
                writer.writeString(update.weather(), 32);
                writer.writeVarInt(update.weatherTicksRemaining());
            }
            case Packet.AdvancementUpdate update -> {
                writer.writeVarLong(update.revision());
                writer.writeResourceLocation(update.advancementId());
                writer.writeBoolean(update.completed());
            }
            case Packet.AdvancementSnapshot snapshot -> {
                writer.writeVarLong(snapshot.revision());
                writer.writeVarInt(snapshot.completed().size());
                for (ResourceLocation id : snapshot.completed()) {
                    writer.writeResourceLocation(id);
                }
            }
            default -> throw new IllegalArgumentException(
                    "Packet " + packet.getClass().getSimpleName() + " is not a command packet");
        }
    }

    @Override
    public Packet read(PacketReader reader, int id) throws ProtocolException {
        return switch (id) {
            case PacketIds.COMMAND_CATALOG -> {
                long revision = PayloadValidation.readNonNegativeVarLong(reader, "command catalog revision");
                int count = reader.readVarInt();
                if (count < 0 || count > Protocol.MAX_COMMAND_ENTRIES) {
                    throw new ProtocolException("Invalid command catalog entry count " + count);
                }
                List<Packet.CommandCatalog.CommandInfo> infos = new ArrayList<>(count);
                for (int index = 0; index < count; index++) {
                    String name = reader.readString(Protocol.MAX_COMMAND_TEXT_LENGTH);
                    int aliasCount = reader.readVarInt();
                    if (aliasCount < 0 || aliasCount > 16) {
                        throw new ProtocolException("Invalid command alias count " + aliasCount);
                    }
                    List<String> aliases = new ArrayList<>(aliasCount);
                    for (int alias = 0; alias < aliasCount; alias++) {
                        aliases.add(reader.readString(Protocol.MAX_COMMAND_TEXT_LENGTH));
                    }
                    String usage = reader.readString(Protocol.MAX_COMMAND_TEXT_LENGTH);
                    String description = reader.readString(Protocol.MAX_COMMAND_TEXT_LENGTH);
                    int permissionLevel = reader.readVarInt();
                    infos.add(new Packet.CommandCatalog.CommandInfo(
                            name, aliases, usage, description, permissionLevel));
                }
                yield new Packet.CommandCatalog(revision, infos);
            }
            case PacketIds.COMMAND_FEEDBACK -> new Packet.CommandFeedback(
                    reader.readBoolean(), reader.readString(Protocol.MAX_CHAT_LENGTH));
            case PacketIds.COMMAND_SUGGEST_REQUEST -> new Packet.CommandSuggestRequest(
                    reader.readVarLong(), reader.readString(Protocol.MAX_CHAT_LENGTH));
            case PacketIds.COMMAND_SUGGEST_RESPONSE -> {
                long sequenceId = reader.readVarLong();
                String prefix = reader.readString(Protocol.MAX_CHAT_LENGTH);
                int count = reader.readVarInt();
                if (count < 0 || count > Protocol.MAX_COMMAND_SUGGESTIONS) {
                    throw new ProtocolException("Invalid command suggestion count " + count);
                }
                List<String> suggestions = new ArrayList<>(count);
                for (int index = 0; index < count; index++) {
                    suggestions.add(reader.readString(Protocol.MAX_COMMAND_TEXT_LENGTH));
                }
                yield new Packet.CommandSuggestResponse(sequenceId, prefix, suggestions);
            }
            case PacketIds.GAME_RULE_UPDATE -> {
                long revision = PayloadValidation.readNonNegativeVarLong(reader, "game rule revision");
                int count = reader.readVarInt();
                if (count < 0 || count > Protocol.MAX_GAME_RULES) {
                    throw new ProtocolException("Invalid game rule count " + count);
                }
                Map<String, String> values = new LinkedHashMap<>();
                for (int index = 0; index < count; index++) {
                    String name = reader.readString(64);
                    String value = reader.readString(64);
                    if (values.put(name, value) != null) {
                        throw new ProtocolException("Duplicate game rule '" + name + "'");
                    }
                }
                yield new Packet.GameRuleUpdate(revision, values);
            }
            case PacketIds.WORLD_TIME_UPDATE -> new Packet.WorldTimeUpdate(
                    reader.readVarLong(), reader.readString(32), reader.readVarInt());
            case PacketIds.ADVANCEMENT_UPDATE -> new Packet.AdvancementUpdate(
                    PayloadValidation.readNonNegativeVarLong(reader, "advancement revision"),
                    reader.readResourceLocation(), reader.readBoolean());
            case PacketIds.ADVANCEMENT_SNAPSHOT -> {
                long revision = PayloadValidation.readNonNegativeVarLong(reader, "advancement revision");
                int count = reader.readVarInt();
                if (count < 0 || count > Protocol.MAX_ADVANCEMENT_ENTRIES) {
                    throw new ProtocolException("Invalid advancement snapshot count " + count);
                }
                List<ResourceLocation> completed = new ArrayList<>(count);
                for (int index = 0; index < count; index++) {
                    completed.add(reader.readResourceLocation());
                }
                yield new Packet.AdvancementSnapshot(revision, completed);
            }
            default -> throw new ProtocolException(
                    "Codec mismatch for command packet id 0x" + Integer.toHexString(id));
        };
    }
}
