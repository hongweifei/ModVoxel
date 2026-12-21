package dev.modvoxel.network.server;

import dev.modvoxel.api.content.EquipmentSlot;
import dev.modvoxel.api.content.ItemStack;

import java.util.List;
import java.util.Map;

/**
 * 一名离线玩家的快照不变。
 */
record SavedPlayer(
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
