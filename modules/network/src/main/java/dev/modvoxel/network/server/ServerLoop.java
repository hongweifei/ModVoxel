package dev.modvoxel.network.server;

import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.app.GameRuntime;
import dev.modvoxel.engine.world.World;
import dev.modvoxel.network.protocol.Packet;
import dev.modvoxel.network.protocol.Protocol;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Function;

import static dev.modvoxel.network.server.ServerCommands.BlockEditCommand;
import static dev.modvoxel.network.server.ServerCommands.BlockEventCommand;
import static dev.modvoxel.network.server.ServerCommands.CallCommand;
import static dev.modvoxel.network.server.ServerCommands.ChatCommand;
import static dev.modvoxel.network.server.ServerCommands.ChunkRequestCommand;
import static dev.modvoxel.network.server.ServerCommands.ClientCommand;
import static dev.modvoxel.network.server.ServerCommands.CommandSuggestCommand;
import static dev.modvoxel.network.server.ServerCommands.ContainerClickCommand;
import static dev.modvoxel.network.server.ServerCommands.ContainerCloseCommand;
import static dev.modvoxel.network.server.ServerCommands.ContainerDragCommand;
import static dev.modvoxel.network.server.ServerCommands.ContainerDropCommand;
import static dev.modvoxel.network.server.ServerCommands.ContainerEnchantCommand;
import static dev.modvoxel.network.server.ServerCommands.ContainerOpenCommand;
import static dev.modvoxel.network.server.ServerCommands.ContainerSelectCommand;
import static dev.modvoxel.network.server.ServerCommands.ContainerSwapHotbarCommand;
import static dev.modvoxel.network.server.ServerCommands.EntityInteractCommand;
import static dev.modvoxel.network.server.ServerCommands.EquipCommand;
import static dev.modvoxel.network.server.ServerCommands.HeldSlotCommand;
import static dev.modvoxel.network.server.ServerCommands.HelloCommand;
import static dev.modvoxel.network.server.ServerCommands.KeepaliveResponseCommand;
import static dev.modvoxel.network.server.ServerCommands.MerchantCloseCommand;
import static dev.modvoxel.network.server.ServerCommands.MerchantOpenCommand;
import static dev.modvoxel.network.server.ServerCommands.MerchantSelectCommand;
import static dev.modvoxel.network.server.ServerCommands.MerchantTradeCommand;
import static dev.modvoxel.network.server.ServerCommands.MoveCommand;
import static dev.modvoxel.network.server.ServerCommands.RespawnCommand;
import static dev.modvoxel.network.server.ServerCommands.ServerCommand;
import static dev.modvoxel.network.server.ServerCommands.SessionClosedCommand;
import static dev.modvoxel.network.server.ServerCommands.UseBlockCommand;
import static dev.modvoxel.network.server.ServerCommands.UseItemCommand;
import static dev.modvoxel.network.server.ServerCommands.VehicleControlCommand;

/**
 * 有界命令队列和固定频率刻循环。读取器线程将解码后的数据包作为命令提交；所有命令执行和世界维护都发生在单个刻线程上。
 */
final class ServerLoop {

    private final DedicatedServer server;
    private final BlockingQueue<ServerCommand> commands =
            new LinkedBlockingQueue<>(ServerConstants.MAX_QUEUED_COMMANDS);

    ServerLoop(DedicatedServer server) {
        this.server = server;
    }

    <T> T callOnServer(Function<World, T> action) {
        Objects.requireNonNull(action, "action");
        if (!server.running || server.runtime == null) {
            throw new IllegalStateException("Server is not running");
        }
        CompletableFuture<T> future = new CompletableFuture<>();
        if (!commands.offer(new CallCommand<>(action, future))) {
            throw new IllegalStateException("Server command queue is full");
        }
        unparkTickThread();
        try {
            return future.get(5, TimeUnit.SECONDS);
        } catch (ExecutionException failure) {
            Throwable cause = failure.getCause();
            if (cause instanceof RuntimeException runtimeFailure) {
                throw runtimeFailure;
            }
            if (cause instanceof Error error) {
                throw error;
            }
            throw new IllegalStateException("Server action failed", cause);
        } catch (TimeoutException timeout) {
            future.cancel(false);
            throw new IllegalStateException("Timed out waiting for the server tick thread", timeout);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            future.cancel(false);
            throw new IllegalStateException(
                    "Interrupted while waiting for the server tick thread", interrupted);
        }
    }

    boolean enqueue(ServerCommand command) {
        if (!commands.offer(command)) {
            return false;
        }
        unparkTickThread();
        return true;
    }

    /** 由读取器线程调用；当读取器循环必须停止时返回 false。 */
    boolean handlePacket(ClientSession session, Packet packet) {
        if (packet instanceof Packet.StatusRequest) {
            session.sendPacket(new Packet.StatusResponse(
                    Protocol.VERSION,
                    DedicatedServer.SERVER_VERSION,
                    server.config().motd(),
                    server.loggedInCount.get(),
                    server.config().maxPlayers()));
            return !session.isTerminated();
        }
        if (!session.loggedIn) {
            if (packet instanceof Packet.Hello hello) {
                if (!session.markHelloSubmitted()) {
                    failSession(session, "Duplicate login request");
                    return false;
                }
                return submitClientCommand(session, new HelloCommand(session, hello));
            }
            failSession(session, "Unexpected packet before login: " + packet.getClass().getSimpleName());
            return false;
        }
        return switch (packet) {
            case Packet.ClientMove move -> submitClientCommand(session, new MoveCommand(session, move));
            case Packet.ChunkRequest request ->
                    submitClientCommand(session, new ChunkRequestCommand(session, request));
            case Packet.ChatSend chat -> submitClientCommand(session, new ChatCommand(session, chat));
            case Packet.CommandSuggestRequest request ->
                    submitClientCommand(session, new CommandSuggestCommand(session, request));
            case Packet.KeepaliveResponse response ->
                    submitClientCommand(session, new KeepaliveResponseCommand(session, response));
            case Packet.HeldSlot held -> submitClientCommand(session, new HeldSlotCommand(session, held));
            case Packet.BlockEditRequest request ->
                    submitClientCommand(session, new BlockEditCommand(session, request));
            case Packet.RespawnRequest ignored -> submitClientCommand(session, new RespawnCommand(session));
            case Packet.EquipRequest request ->
                    submitClientCommand(session, new EquipCommand(session, request));
            case Packet.ContainerOpenRequest request ->
                    submitClientCommand(session, new ContainerOpenCommand(session, request));
            case Packet.ContainerClick click ->
                    submitClientCommand(session, new ContainerClickCommand(session, click));
            case Packet.ContainerClose close ->
                    submitClientCommand(session, new ContainerCloseCommand(session, close));
            case Packet.ContainerDrag drag ->
                    submitClientCommand(session, new ContainerDragCommand(session, drag));
            case Packet.ContainerDrop drop ->
                    submitClientCommand(session, new ContainerDropCommand(session, drop));
            case Packet.ContainerSelect select ->
                    submitClientCommand(session, new ContainerSelectCommand(session, select));
            case Packet.ContainerSwapHotbar swap ->
                    submitClientCommand(session, new ContainerSwapHotbarCommand(session, swap));
            case Packet.ContainerEnchant enchant ->
                    submitClientCommand(session, new ContainerEnchantCommand(session, enchant));
            case Packet.MerchantOpenRequest request ->
                    submitClientCommand(session, new MerchantOpenCommand(session, request));
            case Packet.MerchantSelect select ->
                    submitClientCommand(session, new MerchantSelectCommand(session, select));
            case Packet.MerchantTrade trade ->
                    submitClientCommand(session, new MerchantTradeCommand(session, trade));
            case Packet.MerchantClose close ->
                    submitClientCommand(session, new MerchantCloseCommand(session, close));
            case Packet.UseItemRequest request ->
                    submitClientCommand(session, new UseItemCommand(session, request));
            case Packet.UseBlockRequest request ->
                    submitClientCommand(session, new UseBlockCommand(session, request));
            case Packet.EntityInteractRequest request ->
                    submitClientCommand(session, new EntityInteractCommand(session, request));
            case Packet.VehicleControl control ->
                    submitClientCommand(session, new VehicleControlCommand(session, control));
            case Packet.Disconnect ignored -> {
                // Reader 关闭 socket；SessionClosedCommand 移除刻线程上的玩家。
                yield false;
            }
            default -> {
                failSession(session, "Unexpected packet from client: " + packet.getClass().getSimpleName());
                yield false;
            }
        };
    }

    private boolean submitClientCommand(ClientSession session, ClientCommand command) {
        if (!session.tryReserveCommand()) {
            failSession(session, "Too many pending packets");
            return false;
        }
        if (!commands.offer(command)) {
            session.releaseCommand();
            failSession(session, "Server command queue is full");
            return false;
        }
        unparkTickThread();
        return true;
    }

    private void failSession(ClientSession session, String reason) {
        server.log("Protocol violation from " + DedicatedServer.remoteName(session) + ": " + reason);
        session.sendAndClose(new Packet.Disconnect(reason));
    }

    void onSessionClosed(ClientSession session) {
        if (!server.running) {
            server.allSessions.remove(session);
            session.closeNow();
            return;
        }
        if (!commands.offer(new SessionClosedCommand(session))) {
            server.allSessions.remove(session);
            session.closeNow();
        }
    }

    void unparkTickThread() {
        Thread tick = server.tickThread;
        if (tick != null) {
            java.util.concurrent.locks.LockSupport.unpark(tick);
        }
    }

    void tickLoop() {
        long tickNanos = server.config().tickNanos();
        long nextTick = System.nanoTime() + tickNanos;
        while (server.running) {
            try {
                processCommands();
                long now = System.nanoTime();
                int catchUp = 0;
                while (server.running && now >= nextTick
                        && catchUp < ServerConstants.MAX_CATCHUP_TICKS) {
                    tickOnce();
                    nextTick += tickNanos;
                    catchUp++;
                    now = System.nanoTime();
                }
                if (now >= nextTick) {
                    // 有界追赶：丢弃多余的整刻，避免陷入追赶螺旋。
                    nextTick = now + tickNanos;
                }
                long sleepNanos = nextTick - System.nanoTime();
                if (sleepNanos > 0) {
                    java.util.concurrent.locks.LockSupport.parkNanos(
                            server, Math.min(sleepNanos, 5_000_000L));
                }
            } catch (Throwable failure) {
                server.log("Tick loop error: " + failure);
                try {
                    Thread.sleep(10);
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                }
            }
        }
    }

    private void tickOnce() {
        server.incrementServerTick();
        GameRuntime current = server.runtime;
        if (current == null) {
            return;
        }
        try {
            current.tick();
        } catch (Throwable failure) {
            server.log("World tick failed: " + failure);
        }
        try {
            server.playerService.updateKeepalives();
            World world = current.world();
            server.survival.tickPlayersSurvival(world, current.currentTick());
            server.experience.tick(world);
            server.potions.tick(world);
            server.merchants.maintainOpen(world);
            server.raids.tick(world);
            server.containers.maintainOpen(world);
            server.entityInteractions.tick(world);
            for (ClientSession session : new ArrayList<>(server.players.values())) {
                server.chunks.drainPending(session, ServerConstants.CHUNKS_PER_TICK);
            }
            server.entities.syncAllVisibleEntities(world);
            if (server.serverTickCount() % 20L == 0L) {
                server.playerService.broadcastWorldTime();
            }
        } catch (Throwable failure) {
            server.log("Server maintenance failed: " + failure);
        }
    }

    private void processCommands() {
        for (int index = 0; index < ServerConstants.MAX_COMMANDS_PER_ITERATION; index++) {
            ServerCommand command = commands.poll();
            if (command == null) {
                return;
            }
            executeCommand(command);
        }
    }

    private void executeCommand(ServerCommand command) {
        try {
            if (command instanceof ClientCommand clientCommand) {
                try {
                    executeClientCommand(clientCommand);
                } catch (Throwable failure) {
                    server.log("Error handling packet from " + DedicatedServer.remoteName(
                            clientCommand.session()) + ": " + failure);
                    server.playerService.removeSession(
                            clientCommand.session(), "Internal server error", true);
                } finally {
                    clientCommand.session().releaseCommand();
                }
            } else if (command instanceof BlockEventCommand blockEvent) {
                if (!blockEvent.event().isCanceled() && server.runtime != null) {
                    BlockState state = server.runtime.world().getBlockState(blockEvent.position());
                    server.playerService.broadcastBlockChange(blockEvent.position(), state);
                }
            } else if (command instanceof SessionClosedCommand closed) {
                server.playerService.handleSessionClosed(closed.session());
            } else if (command instanceof CallCommand<?> call) {
                executeCall(call);
            }
        } catch (Throwable failure) {
            server.log("Server command failed: " + failure);
        }
    }

    private <T> void executeCall(CallCommand<T> call) {
        try {
            if (server.runtime == null) {
                call.future().completeExceptionally(new IllegalStateException("Server is stopped"));
                return;
            }
            call.future().complete(call.action().apply(server.runtime.world()));
        } catch (Throwable failure) {
            call.future().completeExceptionally(failure);
        }
    }

    private void executeClientCommand(ClientCommand command) {
        switch (command) {
            case HelloCommand hello -> server.playerService.handleHello(hello.session(), hello.hello());
            case MoveCommand move -> server.playerService.handleMove(move.session(), move.move());
            case ChunkRequestCommand request ->
                    server.chunks.handleRequest(request.session(), request.request());
            case ChatCommand chat -> server.playerService.handleChat(chat.session(), chat.chat());
            case KeepaliveResponseCommand response ->
                    server.playerService.handleKeepaliveResponse(response.session(), response.response());
            case HeldSlotCommand held -> server.playerService.handleHeldSlot(held.session(), held.held());
            case BlockEditCommand edit -> server.blockEdits.handleEdit(edit.session(), edit.request());
            case RespawnCommand respawn -> server.survival.handleRespawnRequest(respawn.session());
            case EquipCommand equip -> server.survival.handleEquipRequest(equip.session(), equip.request());
            case ContainerOpenCommand open -> server.containers.handleOpen(open.session(), open.request());
            case ContainerClickCommand click -> server.containers.handleClick(click.session(), click.click());
            case ContainerCloseCommand close ->
                    server.containers.handleCloseRequest(close.session(), close.close());
            case ContainerDragCommand drag -> server.containers.handleDrag(drag.session(), drag.drag());
            case ContainerDropCommand drop -> server.containers.handleDrop(drop.session(), drop.drop());
            case ContainerSelectCommand select ->
                    server.containers.handleSelect(select.session(), select.select());
            case ContainerSwapHotbarCommand swap ->
                    server.containers.handleSwapHotbar(swap.session(), swap.swap());
            case ContainerEnchantCommand enchant ->
                    server.containers.handleEnchant(enchant.session(), enchant.enchant());
            case MerchantOpenCommand open ->
                    server.merchants.handleOpen(open.session(), open.request());
            case MerchantSelectCommand select ->
                    server.merchants.handleSelect(select.session(), select.select());
            case MerchantTradeCommand trade ->
                    server.merchants.handleTrade(trade.session(), trade.trade());
            case MerchantCloseCommand close ->
                    server.merchants.handleCloseRequest(close.session(), close.close());
            case UseItemCommand useItem ->
                    server.survival.handleUseItemRequest(useItem.session(), useItem.request());
            case UseBlockCommand useBlock ->
                    server.survival.handleUseBlockRequest(useBlock.session(), useBlock.request());
            case EntityInteractCommand interact ->
                    server.entityInteractions.handleInteract(interact.session(), interact.request());
            case VehicleControlCommand control ->
                    server.entityInteractions.handleControl(control.session(), control.control());
            case CommandSuggestCommand suggest ->
                    suggest.session().sendPacket(
                            server.commandService.suggest(suggest.session(), suggest.request()));
        }
    }

    /** 排队呼叫未来失败并在关闭期间释放保留命令槽位。 */
    void drainPending() {
        List<ServerCommand> pending = new ArrayList<>();
        commands.drainTo(pending);
        for (ServerCommand command : pending) {
            if (command instanceof CallCommand<?> call) {
                call.future().completeExceptionally(new IllegalStateException("Server stopped"));
            } else if (command instanceof ClientCommand client) {
                client.session().releaseCommand();
            }
        }
    }

    boolean enqueueBlockEvent(BlockPos position, dev.modvoxel.api.event.Event event) {
        return enqueue(new BlockEventCommand(position, event));
    }
}
