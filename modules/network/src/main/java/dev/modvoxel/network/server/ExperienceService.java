package dev.modvoxel.network.server;

import dev.modvoxel.api.content.EquipmentSlot;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.engine.enchant.EnchantmentRuntime;
import dev.modvoxel.engine.experience.Experience;
import dev.modvoxel.engine.experience.ExperienceOrbEntity;
import dev.modvoxel.engine.experience.ExperienceOrbs;
import dev.modvoxel.engine.world.World;
import dev.modvoxel.network.protocol.Packet;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * 刻线程权威经验服务：经验球磁吸/拾取、经验修补消耗、玩家经验持久化更新与同步。
 */
final class ExperienceService {

    private final DedicatedServer server;

    ExperienceService(DedicatedServer server) {
        this.server = server;
    }

    void sendExperienceUpdate(ClientSession session) {
        Packet.PlayerExperienceUpdate packet = new Packet.PlayerExperienceUpdate(
                session.playerId,
                session.experienceRevision,
                session.experience,
                Experience.levelForTotal(session.experience),
                Experience.progressForTotal(session.experience),
                Experience.nextLevelCostForTotal(session.experience));
        session.sendPacket(packet);
    }

    void broadcastExperience(ClientSession subject) {
        Packet.PlayerExperienceUpdate packet = new Packet.PlayerExperienceUpdate(
                subject.playerId,
                subject.experienceRevision,
                subject.experience,
                Experience.levelForTotal(subject.experience),
                Experience.progressForTotal(subject.experience),
                Experience.nextLevelCostForTotal(subject.experience));
        for (ClientSession viewer : server.players.values()) {
            viewer.sendPacket(packet);
        }
    }

    /** 直接设置经验总值并同步；范围校验严格。 */
    void setExperience(ClientSession session, long total) {
        if (total < 0 || total > Experience.MAX_TOTAL) {
            throw new IllegalArgumentException("Experience total out of range: " + total);
        }
        if (session.experience == total) {
            return;
        }
        session.experience = total;
        session.experienceRevision++;
        broadcastExperience(session);
    }

    /** 修改经验点数（负数扣除当前等级内点数但不会低于当前等级的起点）；返回变化后的总值。 */
    long addExperience(ClientSession session, World world, int amount) {
        if (amount == 0) {
            return session.experience;
        }
        if (amount < 0) {
            long next = Experience.add(session.experience, 0);
            long levelBase = Experience.totalForLevel(Experience.levelForTotal(session.experience));
            next = Math.max(levelBase, session.experience + amount);
            setExperience(session, next);
            return session.experience;
        }
        return grantExperience(session, world, amount);
    }

    /** 授予经验并优先使用经验修补修复受损附魔物品；返回最终累计经验。 */
    long grantExperience(ClientSession session, World world, int amount) {
        if (amount <= 0) {
            return session.experience;
        }
        int remaining = applyMending(session, amount);
        if (remaining <= 0) {
            return session.experience;
        }
        long next = Experience.add(session.experience, remaining);
        session.experience = next;
        session.experienceRevision++;
        broadcastExperience(session);
        return next;
    }

    private int applyMending(ClientSession session, int amount) {
        int remaining = amount;
        List<ItemStack> inventory = new ArrayList<>(session.inventory.snapshot());
        boolean inventoryChanged = false;
        for (int slot = 0; slot < inventory.size() && remaining > 0; slot++) {
            ItemStack stack = inventory.get(slot);
            if (stack.isEmpty()) {
                continue;
            }
            EnchantmentRuntime.MendingResult result = EnchantmentRuntime.mend(stack, remaining);
            if (result.experienceUsed() > 0) {
                remaining -= result.experienceUsed();
                session.inventory.setStack(slot, result.stack());
                inventoryChanged = true;
            }
        }
        if (inventoryChanged) {
            session.inventoryRevision++;
            server.playerService.sendInventorySnapshot(session);
        }
        boolean equipmentChanged = false;
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            if (remaining <= 0) {
                break;
            }
            ItemStack stack = session.equipment.getOrDefault(slot, ItemStack.EMPTY);
            if (stack.isEmpty()) {
                continue;
            }
            EnchantmentRuntime.MendingResult result = EnchantmentRuntime.mend(stack, remaining);
            if (result.experienceUsed() > 0) {
                remaining -= result.experienceUsed();
                session.equipment.put(slot, result.stack());
                equipmentChanged = true;
            }
        }
        if (equipmentChanged) {
            server.survival.broadcastEquipmentChanged(session);
        }
        return remaining;
    }

    void tick(World world) {
        List<ExperienceOrbEntity> orbs = new ArrayList<>();
        for (var entity : world.entities()) {
            if (entity instanceof ExperienceOrbEntity orb && !orb.isDead()) {
                orbs.add(orb);
            }
        }
        if (orbs.isEmpty() || server.players.isEmpty()) {
            return;
        }
        orbs.sort(Comparator.comparingInt(ExperienceOrbEntity::id));
        for (ExperienceOrbEntity orb : orbs) {
            ClientSession nearest = null;
            double best = Double.MAX_VALUE;
            Vec3 orbPosition = orb.position();
            for (ClientSession session : server.players.values()) {
                if (session.dead || !session.loggedIn) {
                    continue;
                }
                Vec3 position = new Vec3(session.x, session.y, session.z);
                double distance = position.distanceTo(orbPosition);
                if (distance <= ExperienceOrbs.MAGNET_RADIUS && distance < best) {
                    best = distance;
                    nearest = session;
                }
            }
            if (nearest == null) {
                continue;
            }
            Vec3 playerPosition = new Vec3(nearest.x, nearest.y, nearest.z);
            boolean picked = ExperienceOrbs.attract(world, orb, playerPosition, ExperienceOrbs.MAGNET_RADIUS);
            if (picked) {
                int amount = ExperienceOrbs.collect(world, orb);
                grantExperience(nearest, world, amount);
            }
        }
    }
}
