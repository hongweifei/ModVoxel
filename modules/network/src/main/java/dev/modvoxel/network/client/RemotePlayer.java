package dev.modvoxel.network.client;

/**
 * 客户端已知的另一位玩家的不可变快照。
 */
public record RemotePlayer(
        long playerId,
        String username,
        double x,
        double y,
        double z,
        float yaw,
        float pitch) {
}
