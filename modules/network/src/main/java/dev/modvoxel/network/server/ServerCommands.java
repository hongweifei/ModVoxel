package dev.modvoxel.network.server;

import dev.modvoxel.api.event.Event;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.engine.world.World;
import dev.modvoxel.network.protocol.Packet;

import java.util.concurrent.CompletableFuture;
import java.util.function.Function;

/**
 * 命令从读取器线程和运行时事件监听器排队等待刻线程执行。
 */
final class ServerCommands {

    private ServerCommands() {
    }

    sealed interface ServerCommand permits ClientCommand, BlockEventCommand, SessionClosedCommand,
            CallCommand {
    }

    sealed interface ClientCommand extends ServerCommand permits HelloCommand, MoveCommand,
            ChunkRequestCommand, ChatCommand, KeepaliveResponseCommand, HeldSlotCommand, BlockEditCommand,
            RespawnCommand, EquipCommand, ContainerOpenCommand, ContainerClickCommand, ContainerCloseCommand,
            UseItemCommand, UseBlockCommand {
        ClientSession session();
    }

    record HelloCommand(ClientSession session, Packet.Hello hello) implements ClientCommand {
    }

    record MoveCommand(ClientSession session, Packet.ClientMove move) implements ClientCommand {
    }

    record ChunkRequestCommand(ClientSession session, Packet.ChunkRequest request)
            implements ClientCommand {
    }

    record ChatCommand(ClientSession session, Packet.ChatSend chat) implements ClientCommand {
    }

    record KeepaliveResponseCommand(ClientSession session, Packet.KeepaliveResponse response)
            implements ClientCommand {
    }

    record HeldSlotCommand(ClientSession session, Packet.HeldSlot held) implements ClientCommand {
    }

    record BlockEditCommand(ClientSession session, Packet.BlockEditRequest request)
            implements ClientCommand {
    }

    record RespawnCommand(ClientSession session) implements ClientCommand {
    }

    record EquipCommand(ClientSession session, Packet.EquipRequest request) implements ClientCommand {
    }

    record ContainerOpenCommand(ClientSession session, Packet.ContainerOpenRequest request)
            implements ClientCommand {
    }

    record ContainerClickCommand(ClientSession session, Packet.ContainerClick click)
            implements ClientCommand {
    }

    record ContainerCloseCommand(ClientSession session, Packet.ContainerClose close)
            implements ClientCommand {
    }

    record UseItemCommand(ClientSession session, Packet.UseItemRequest request)
            implements ClientCommand {
    }

    record UseBlockCommand(ClientSession session, Packet.UseBlockRequest request)
            implements ClientCommand {
    }

    record BlockEventCommand(BlockPos position, Event event) implements ServerCommand {
    }

    record SessionClosedCommand(ClientSession session) implements ServerCommand {
    }

    record CallCommand<T>(Function<World, T> action, CompletableFuture<T> future)
            implements ServerCommand {
    }
}
