package dev.modvoxel.network.server;

import dev.modvoxel.api.content.EquipmentSlot;
import dev.modvoxel.api.content.ItemStack;

import java.util.List;
import java.util.Map;

/**
 * 在线服务端玩家的不可变完整快照，包括位置和生存状态。
 */
public record PlayerSnapshot(
        long playerId,
        String username,
        double x,
        double y,
        double z,
        float yaw,
        float pitch,
        int heldSlot,
        List<ItemStack> inventory,
        Map<EquipmentSlot, ItemStack> equipment,
        PlayerSurvival survival,
        PlayerRespawnPoint respawnPoint) {
}
