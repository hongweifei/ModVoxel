package dev.modvoxel.network.server;

import dev.modvoxel.app.GameRuntime;
import dev.modvoxel.engine.world.ChunkColumn;
import dev.modvoxel.engine.world.ChunkPos;
import dev.modvoxel.engine.world.World;
import dev.modvoxel.network.protocol.ChunkCodec;
import dev.modvoxel.network.protocol.Packet;
import dev.modvoxel.network.protocol.ProtocolException;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 刻-线程拥有区块订阅和流媒体状态供在线玩家使用。区块按玩家当前区块周围的切比雪夫半径排队，并以每刻的有限速率耗尽。
 */
final class ChunkStreamService {

    private final DedicatedServer server;

    ChunkStreamService(DedicatedServer server) {
        this.server = server;
    }

    void handleRequest(ClientSession session, Packet.ChunkRequest request) {
        GameRuntime current = server.runtime;
        if (!session.loggedIn || current == null) {
            return;
        }
        ChunkPos center = session.lastChunk != null
                ? session.lastChunk
                : ServerGeometry.chunkOf(session.x, session.z);
        ChunkPos requested = new ChunkPos(request.chunkX(), request.chunkZ());
        int distance = Math.max(
                Math.abs(requested.x() - center.x()), Math.abs(requested.z() - center.z()));
        if (distance > ServerConstants.MAX_CHUNK_REQUEST_DISTANCE) {
            server.playerService.protocolViolation(session,
                    "Chunk request (" + requested.x() + ", " + requested.z()
                            + ") is " + distance + " chunks away (limit "
                            + ServerConstants.MAX_CHUNK_REQUEST_DISTANCE + ")");
            return;
        }
        if (session.subscribedChunks.contains(requested)) {
            return;
        }
        if (session.subscribedChunks.size() >= ServerConstants.MAX_SUBSCRIBED_CHUNKS) {
            server.playerService.protocolViolation(session,
                    "Chunk subscription limit " + ServerConstants.MAX_SUBSCRIBED_CHUNKS + " exceeded");
            return;
        }
        session.pendingChunks.remove(requested);
        session.queuedChunks.remove(requested);
        sendChunk(session, requested);
    }

    void queueAround(ClientSession session) {
        int radius = server.config().chunkRadius();
        if (radius <= 0 || session.lastChunk == null) {
            return;
        }
        ChunkPos center = session.lastChunk;
        int retention = radius + 4;
        session.subscribedChunks.removeIf(pos -> Math.max(
                Math.abs(pos.x() - center.x()), Math.abs(pos.z() - center.z())) > retention);
        if (!session.pendingChunks.isEmpty()) {
            ArrayDeque<ChunkPos> kept = new ArrayDeque<>();
            Set<ChunkPos> keptSet = new HashSet<>();
            for (ChunkPos pos : session.pendingChunks) {
                if (Math.max(Math.abs(pos.x() - center.x()), Math.abs(pos.z() - center.z())) <= radius
                        && session.subscribedChunks.size() + kept.size()
                                < ServerConstants.MAX_SUBSCRIBED_CHUNKS) {
                    kept.add(pos);
                    keptSet.add(pos);
                }
            }
            session.pendingChunks.clear();
            session.pendingChunks.addAll(kept);
            session.queuedChunks.clear();
            session.queuedChunks.addAll(keptSet);
        }
        List<ChunkPos> wanted = new ArrayList<>();
        for (int dz = -radius; dz <= radius; dz++) {
            for (int dx = -radius; dx <= radius; dx++) {
                ChunkPos pos = new ChunkPos(center.x() + dx, center.z() + dz);
                if (!session.subscribedChunks.contains(pos) && !session.queuedChunks.contains(pos)
                        && session.subscribedChunks.size() + session.pendingChunks.size()
                                < ServerConstants.MAX_SUBSCRIBED_CHUNKS) {
                    wanted.add(pos);
                }
            }
        }
        wanted.sort(Comparator.comparingInt(pos -> {
            int dx = pos.x() - center.x();
            int dz = pos.z() - center.z();
            return dx * dx + dz * dz;
        }));
        for (ChunkPos pos : wanted) {
            if (session.subscribedChunks.size() + session.pendingChunks.size()
                    >= ServerConstants.MAX_SUBSCRIBED_CHUNKS) {
                break;
            }
            if (session.queuedChunks.add(pos)) {
                session.pendingChunks.add(pos);
            }
        }
    }

    void drainPending(ClientSession session, int limit) {
        if (!session.loggedIn) {
            return;
        }
        int sent = 0;
        while (sent < limit && !session.pendingChunks.isEmpty() && !session.isTerminated()) {
            ChunkPos pos = session.pendingChunks.poll();
            session.queuedChunks.remove(pos);
            if (session.subscribedChunks.contains(pos)) {
                continue;
            }
            if (session.subscribedChunks.size() >= ServerConstants.MAX_SUBSCRIBED_CHUNKS) {
                break;
            }
            if (sendChunk(session, pos)) {
                sent++;
            }
        }
    }

    private boolean sendChunk(ClientSession session, ChunkPos pos) {
        GameRuntime current = server.runtime;
        if (current == null) {
            return false;
        }
        try {
            World world = current.world();
            ChunkColumn chunk = world.getOrCreateChunk(pos.x(), pos.z());
            Packet.ChunkData data = ChunkCodec.encode(chunk, current.registries(), world.minY());
            if (session.sendPacket(data)) {
                session.subscribedChunks.add(pos);
                return true;
            }
            return false;
        } catch (ProtocolException failure) {
            server.log("Failed to encode chunk (" + pos.x() + ", " + pos.z() + "): "
                    + failure.getMessage());
            server.playerService.protocolViolation(session, "Server failed to encode chunk");
            return false;
        } catch (RuntimeException failure) {
            server.log("Failed to generate chunk (" + pos.x() + ", " + pos.z() + "): " + failure);
            server.playerService.protocolViolation(session, "Server failed to generate chunk");
            return false;
        }
    }
}
