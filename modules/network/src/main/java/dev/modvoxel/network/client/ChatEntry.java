package dev.modvoxel.network.client;

/**
 * 从服务端收到一条聊天热线。
 */
public record ChatEntry(String sender, String message) {
}
