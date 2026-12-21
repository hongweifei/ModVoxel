package dev.modvoxel.network.client;

import dev.modvoxel.network.protocol.Packet;

/**
 * 服务端状态 ping 的结果。
 */
public record ServerStatus(int protocolVersion, String serverVersion, String motd, int players, int maxPlayers) {

    static ServerStatus from(Packet.StatusResponse response) {
        return new ServerStatus(
                response.protocolVersion(),
                response.serverVersion(),
                response.motd(),
                response.players(),
                response.maxPlayers());
    }
}
