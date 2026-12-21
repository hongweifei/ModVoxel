package dev.modvoxel.network.server;

import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.engine.command.CommandSource;
import dev.modvoxel.engine.world.World;
import dev.modvoxel.network.protocol.Packet;

import java.util.Objects;

/**
 * 网络玩家命令源：权限来源于操作员列表，反馈通过 {@link Packet.CommandFeedback} 发送。
 * 非操作员拥有等级 2（基础世界与物品命令），操作员等级 4。
 */
final class ServerCommandSource implements CommandSource {

    private final DedicatedServer server;
    private final ClientSession session;

    ServerCommandSource(DedicatedServer server, ClientSession session) {
        this.server = Objects.requireNonNull(server, "server");
        this.session = Objects.requireNonNull(session, "session");
    }

    ClientSession session() {
        return session;
    }

    @Override
    public String name() {
        return session.username;
    }

    @Override
    public boolean hasPermission(int level) {
        if (level <= 0) {
            return true;
        }
        if (server.isOperator(session.username)) {
            return level <= 4;
        }
        return level <= 2;
    }

    @Override
    public World world() {
        return server.world();
    }

    @Override
    public Vec3 position() {
        return new Vec3(session.x, session.y, session.z);
    }

    @Override
    public void feedback(boolean success, String message) {
        String text = Objects.requireNonNullElse(message, "");
        if (text.length() > 256) {
            text = text.substring(0, 253) + "...";
        }
        session.sendPacket(new Packet.CommandFeedback(success, text));
    }
}
