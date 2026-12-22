package dev.modvoxel.network.server;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.event.Event;
import dev.modvoxel.api.event.EventPriority;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.app.GameRuntime;
import dev.modvoxel.app.RuntimeOptions;
import dev.modvoxel.engine.block.BlockStateChangedEvent;
import dev.modvoxel.engine.world.GameRuleChangedEvent;
import dev.modvoxel.engine.world.World;
import dev.modvoxel.network.protocol.ContentFingerprint;
import dev.modvoxel.network.protocol.Packet;
import dev.modvoxel.network.protocol.Protocol;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * 专用的服务端生命周期和传输：世界运行时启动/加载，TCP 绑定和接受循环，生成计算，事件订阅，优雅关闭和持久刷新。
 */
final class ServerLifecycle {

    private final DedicatedServer server;

    ServerLifecycle(DedicatedServer server) {
        this.server = server;
    }

    void start() throws IOException {
        synchronized (server.lifecycleLock) {
            if (server.running) {
                throw new IllegalStateException("Server is already running");
            }
            if (server.stopped.get() || server.runtime != null) {
                throw new IllegalStateException("Server instance cannot be restarted");
            }
            Path saveFile = server.config().saveFile();
            RuntimeOptions runtimeOptions = RuntimeOptions.of(
                    server.config().modsDirectory(), server.config().seed())
                    .withDimension(ResourceLocation.parse("modvoxel.base:starter"));
            GameRuntime opened = saveFile != null && Files.isRegularFile(saveFile)
                    ? GameRuntime.load(runtimeOptions, saveFile, List.of(), null)
                    : GameRuntime.open(runtimeOptions, List.of(), null);
            ServerSocket socket = null;
            try {
                socket = new ServerSocket();
                socket.setReuseAddress(true);
                InetAddress address = InetAddress.getByName(server.config().bindHost());
                socket.bind(new InetSocketAddress(address, server.config().port()));
                server.runtime = opened;
                server.advancements = opened.advancements();
                server.serverSocket = socket;
                server.serverContentFingerprint = ContentFingerprint.compute(opened.registries());
                computeSpawn(opened.world());
                try {
                    server.accessLists.load(saveFile);
                } catch (IOException accessFailure) {
                    throw new IOException("Failed to load access lists: " + accessFailure.getMessage(), accessFailure);
                }
                server.persistence.load(opened);
                subscribeWorldEvents();
                server.running = true;
                server.tickThread = Thread.ofPlatform()
                        .name("modvoxel-server-tick")
                        .daemon(true)
                        .start(server.loop::tickLoop);
                server.acceptThread = Thread.ofVirtual()
                        .name("modvoxel-server-accept")
                        .start(this::acceptLoop);
                server.log("Listening on " + socket.getInetAddress().getHostAddress() + ":"
                        + socket.getLocalPort()
                        + " (" + Protocol.PROTOCOL_NAME + " v" + Protocol.VERSION + ", "
                        + protocolSummary() + ")");
            } catch (IOException | RuntimeException failure) {
                if (socket != null) {
                    try {
                        socket.close();
                    } catch (IOException closeFailure) {
                        failure.addSuppressed(closeFailure);
                    }
                }
                server.runtime = null;
                server.serverSocket = null;
                try {
                    opened.close();
                } catch (RuntimeException closeFailure) {
                    failure.addSuppressed(closeFailure);
                }
                throw failure;
            }
        }
    }

    private String protocolSummary() {
        return "maxPlayers=" + server.config().maxPlayers()
                + ", chunkRadius=" + server.config().chunkRadius();
    }

    private void subscribeWorldEvents() {
        server.runtime.events().subscribe(BlockStateChangedEvent.class, EventPriority.LOWEST, event -> {
            GameRuntime current = server.runtime;
            if (current != null && event.world() == current.world()
                    && !server.blockEdits.isBroadcastSuppressed()) {
                enqueueBlockEvent(event.position(), event);
            }
        });
        server.runtime.events().subscribe(GameRuleChangedEvent.class, event -> {
            GameRuntime current = server.runtime;
            if (current != null && event.world() == current.world()) {
                server.gameRuleRevision++;
                server.playerService.broadcastGameRules();
            }
        });
    }

    private void enqueueBlockEvent(BlockPos position, Event event) {
        if (!server.loop.enqueueBlockEvent(position, event)) {
            server.log("Dropping block event broadcast: command queue is full");
        }
    }

    private void computeSpawn(World world) {
        int maxY = world.maxYExclusive() - 1;
        int found = Integer.MIN_VALUE;
        for (int y = maxY; y >= world.minY(); y--) {
            BlockState state = world.getBlockState(8, y, 8);
            if (!state.equals(world.emptyState()) && state.block().settings().solid()) {
                found = y + 1;
                break;
            }
        }
        if (found == Integer.MIN_VALUE) {
            found = world.dimension().settings().seaLevel() + 2;
        }
        int spawn = Math.max(world.minY(), Math.min(maxY, found));
        while (spawn < maxY) {
            BlockState feet = world.getBlockState(8, spawn, 8);
            int headY = Math.min(
                    maxY, (int) Math.floor(spawn + ServerConstants.PLAYER_HEIGHT * 0.85));
            BlockState head = world.getBlockState(8, headY, 8);
            boolean feetBlocked = feet.block().settings().liquid() || feet.block().settings().solid();
            boolean headBlocked = head.block().settings().liquid() || head.block().settings().solid();
            if (!feetBlocked && !headBlocked) {
                break;
            }
            spawn++;
        }
        server.spawnY = spawn;
    }

    private void acceptLoop() {
        while (server.running) {
            Socket socket;
            try {
                ServerSocket listener = server.serverSocket;
                if (listener == null) {
                    break;
                }
                socket = listener.accept();
            } catch (IOException failure) {
                if (server.running) {
                    server.log("Accept failed: " + failure.getMessage());
                }
                break;
            }
            if (!server.running) {
                closeQuietly(socket);
                break;
            }
            try {
                if (server.allSessions.size() >= connectionLimit()) {
                    server.log("Rejecting connection from " + socket.getRemoteSocketAddress()
                            + ": connection limit reached");
                    closeQuietly(socket);
                    continue;
                }
                socket.setTcpNoDelay(true);
                ClientSession session = new ClientSession(server, socket);
                server.allSessions.add(session);
                session.start();
            } catch (IOException | RuntimeException failure) {
                server.log("Failed to initialize connection: " + failure.getMessage());
                closeQuietly(socket);
            }
        }
    }

    private int connectionLimit() {
        int maxPlayers = server.config().maxPlayers();
        return Math.max(maxPlayers + 16, maxPlayers * 2);
    }

    private static void closeQuietly(Socket socket) {
        try {
            socket.close();
        } catch (IOException ignored) {
            // 无事可做。
        }
    }

    void stop() {
        GameRuntime toClose;
        synchronized (server.lifecycleLock) {
            if (!server.running && server.runtime == null && server.serverSocket == null) {
                return;
            }
            if (!server.stopped.compareAndSet(false, true)) {
                return;
            }
            server.running = false;
            ServerSocket listener = server.serverSocket;
            if (listener != null) {
                try {
                    listener.close();
                } catch (IOException failure) {
                    server.log("Failed to close server socket: " + failure.getMessage());
                }
            }
            joinThread(server.acceptThread, 2000);
            Thread tick = server.tickThread;
            if (tick != null && tick != Thread.currentThread()) {
                java.util.concurrent.locks.LockSupport.unpark(tick);
                tick.interrupt();
                joinThread(tick, 3000);
            }
            server.loop.drainPending();
            for (ClientSession session : new ArrayList<>(server.players.values())) {
                server.merchants.detachSilently(session);
                server.containers.detachSilently(session);
                server.persistence.recordForShutdown(session);
            }
            server.merchants.clear();
            server.containers.clear();
            server.raids.clear();
            for (ClientSession session : List.copyOf(server.allSessions)) {
                try {
                    session.sendAndClose(new Packet.Disconnect("Server shutting down"));
                } catch (RuntimeException failure) {
                    server.log("Failed to disconnect session: " + failure.getMessage());
                    session.closeNow();
                }
            }
            server.allSessions.clear();
            server.players.clear();
            server.loggedInCount.set(0);
            toClose = server.runtime;
            server.runtime = null;
            server.serverSocket = null;
            server.tickThread = null;
            server.acceptThread = null;
        }
        if (toClose == null) {
            return;
        }
        RuntimeException failure = null;
        if (server.config().saveFile() != null) {
            try {
                toClose.save(server.config().saveFile());
                server.log("Saved world to " + server.config().saveFile());
            } catch (RuntimeException saveFailure) {
                server.log("Failed to save world: " + saveFailure);
                failure = saveFailure;
            }
            try {
                server.persistence.save(toClose.registries());
                server.log("Saved player data to " + server.persistence.sidecarPath());
            } catch (IOException playerFailure) {
                server.log("Failed to save player data: " + playerFailure.getMessage());
                RuntimeException wrapped = new IllegalStateException(
                        "Failed to save player data: " + playerFailure.getMessage(), playerFailure);
                if (failure == null) {
                    failure = wrapped;
                } else {
                    failure.addSuppressed(playerFailure);
                }
            }
        }
        try {
            toClose.close();
        } catch (RuntimeException closeFailure) {
            server.log("Failed to close runtime: " + closeFailure);
            if (failure == null) {
                failure = closeFailure;
            } else {
                failure.addSuppressed(closeFailure);
            }
        }
        if (failure != null) {
            throw failure;
        }
    }

    private static void joinThread(Thread thread, long millis) {
        if (thread == null || thread == Thread.currentThread()) {
            return;
        }
        try {
            thread.join(millis);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        }
    }
}
