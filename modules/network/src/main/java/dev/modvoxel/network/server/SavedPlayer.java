package dev.modvoxel.network.server;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.EquipmentSlot;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.engine.advancement.PlayerProgress;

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
        PlayerRespawnPoint respawnPoint,
        PlayerProgress.Snapshot advancements,
        long experience,
        Map<ResourceLocation, ClientSession.SessionEffect> effects,
        int raidsWon) {

    SavedPlayer(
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
        this(x, y, z, yaw, pitch, heldSlot, inventory, equipment, survival, respawnPoint,
                new PlayerProgress.Snapshot(java.util.Set.of(), Map.of()), 0L, Map.of(), 0);
    }

    SavedPlayer(
            double x,
            double y,
            double z,
            float yaw,
            float pitch,
            int heldSlot,
            List<ItemStack> inventory,
            Map<EquipmentSlot, ItemStack> equipment,
            PlayerSurvival survival,
            PlayerRespawnPoint respawnPoint,
            PlayerProgress.Snapshot advancements) {
        this(x, y, z, yaw, pitch, heldSlot, inventory, equipment, survival, respawnPoint,
                advancements, 0L, Map.of(), 0);
    }

    SavedPlayer(
            double x,
            double y,
            double z,
            float yaw,
            float pitch,
            int heldSlot,
            List<ItemStack> inventory,
            Map<EquipmentSlot, ItemStack> equipment,
            PlayerSurvival survival,
            PlayerRespawnPoint respawnPoint,
            PlayerProgress.Snapshot advancements,
            long experience,
            Map<ResourceLocation, ClientSession.SessionEffect> effects) {
        this(x, y, z, yaw, pitch, heldSlot, inventory, equipment, survival, respawnPoint,
                advancements, experience, effects, 0);
    }
}
