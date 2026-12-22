package dev.modvoxel.network.server;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.app.GameRuntime;
import dev.modvoxel.engine.entity.Entity;
import dev.modvoxel.engine.entity.ItemEntity;
import dev.modvoxel.engine.entity.animal.TameableEntity;
import dev.modvoxel.engine.entity.vehicle.MountEntity;
import dev.modvoxel.engine.spawn.AnimalBreeding;
import dev.modvoxel.engine.world.World;
import dev.modvoxel.network.protocol.InventoryCodec;
import dev.modvoxel.network.protocol.Packet;
import dev.modvoxel.network.protocol.ProtocolException;
import dev.modvoxel.network.protocol.WireSlot;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;

/**
 * 刻-线程拥有的每客户端实体可见性跟踪。仅当实体进入、在 epsilon 内发生变化或离开客户端的可见半径时才发送生成/更新/删除数据包。
 */
final class EntitySyncService {

    private final DedicatedServer server;

    EntitySyncService(DedicatedServer server) {
        this.server = server;
    }

    void syncAllVisibleEntities(World world) {
        for (ClientSession session : new ArrayList<>(server.players.values())) {
            syncVisibleEntities(session);
        }
    }

    void syncVisibleEntities(ClientSession session) {
        GameRuntime current = server.runtime;
        if (current == null || !session.loggedIn) {
            return;
        }
        World world = current.world();
        double visibilitySquared =
                ServerConstants.ENTITY_VISIBILITY_DISTANCE * ServerConstants.ENTITY_VISIBILITY_DISTANCE;
        Map<Integer, SentEntity> visible = new HashMap<>();
        for (Entity entity : world.entities()) {
            Vec3 position = entity.position();
            double dx = position.x() - session.x;
            double dy = position.y() - session.y;
            double dz = position.z() - session.z;
            if (dx * dx + dy * dy + dz * dz > visibilitySquared) {
                continue;
            }
            SentEntity snapshot = snapshotEntity(world, entity);
            if (snapshot != null) {
                visible.put(entity.id(), snapshot);
            }
        }
        for (Integer entityId : new ArrayList<>(session.visibleEntities.keySet())) {
            if (!visible.containsKey(entityId)) {
                boolean stillExists = world.entity(entityId).isPresent();
                session.visibleEntities.remove(entityId);
                session.sendPacket(new Packet.EntityRemove(
                        entityId, stillExists ? "out_of_range" : "removed"));
            }
        }
        for (Map.Entry<Integer, SentEntity> entry : visible.entrySet()) {
            int entityId = entry.getKey();
            SentEntity next = entry.getValue();
            SentEntity previous = session.visibleEntities.get(entityId);
            if (previous == null) {
                WireSlot itemWire;
                try {
                    itemWire = InventoryCodec.toWire(current.registries(), next.itemStack());
                } catch (ProtocolException failure) {
                    server.log("Failed to encode entity item stack: " + failure.getMessage());
                    continue;
                }
                if (session.sendPacket(new Packet.EntitySpawn(
                        entityId, next.entityType(), next.x(), next.y(), next.z(),
                        next.yaw(), next.pitch(), next.velocityX(), next.velocityY(),
                        next.velocityZ(), next.health(), next.maxHealth(), next.flags(), itemWire))) {
                    session.visibleEntities.put(entityId, next);
                }
            } else if (entityChanged(previous, next)) {
                if (session.sendPacket(new Packet.EntityUpdate(
                        entityId, next.x(), next.y(), next.z(), next.yaw(), next.pitch(),
                        next.velocityX(), next.velocityY(), next.velocityZ(), next.health(),
                        next.flags(), next.itemCount()))) {
                    session.visibleEntities.put(entityId, next);
                }
            }
        }
    }

    private SentEntity snapshotEntity(World world, Entity entity) {
        ResourceLocation typeId = world.registries().registry(Registries.ENTITY_TYPE)
                .keyOf(entity.type()).map(key -> key.location()).orElse(null);
        if (typeId == null) {
            return null;
        }
        Vec3 position = entity.position();
        Vec3 velocity = entity.velocity();
        ItemStack stack = entity instanceof ItemEntity item ? item.stack() : ItemStack.EMPTY;
        int flags = (entity.isOnGround() ? ServerConstants.ENTITY_FLAG_ON_GROUND : 0)
                | (entity.isDead() ? ServerConstants.ENTITY_FLAG_DEAD : 0)
                | (entity instanceof ItemEntity ? ServerConstants.ENTITY_FLAG_ITEM : 0)
                | (entity instanceof TameableEntity tameable && tameable.isTamed()
                        ? ServerConstants.ENTITY_FLAG_TAMED : 0)
                | (entity instanceof TameableEntity tameable && tameable.isSitting()
                        ? ServerConstants.ENTITY_FLAG_SITTING : 0)
                | (entity instanceof MountEntity mount && mount.isSaddled()
                        ? ServerConstants.ENTITY_FLAG_SADDLED : 0)
                | (entity instanceof MountEntity mount && mount.hasChest()
                        ? ServerConstants.ENTITY_FLAG_CHESTED : 0)
                | (AnimalBreeding.isBaby(entity) ? ServerConstants.ENTITY_FLAG_BABY : 0);
        return new SentEntity(
                entity.id(), typeId, position.x(), position.y(), position.z(),
                entity.yaw(), entity.pitch(), velocity.x(), velocity.y(), velocity.z(),
                entity.health(), entity.maxHealth(), flags, stack);
    }

    private static boolean entityChanged(SentEntity previous, SentEntity next) {
        return Math.abs(previous.x() - next.x()) > ServerConstants.ENTITY_POSITION_EPSILON
                || Math.abs(previous.y() - next.y()) > ServerConstants.ENTITY_POSITION_EPSILON
                || Math.abs(previous.z() - next.z()) > ServerConstants.ENTITY_POSITION_EPSILON
                || Math.abs(previous.yaw() - next.yaw()) > ServerConstants.ENTITY_ROTATION_EPSILON
                || Math.abs(previous.pitch() - next.pitch()) > ServerConstants.ENTITY_ROTATION_EPSILON
                || Math.abs(previous.velocityX() - next.velocityX())
                        > ServerConstants.ENTITY_VELOCITY_EPSILON
                || Math.abs(previous.velocityY() - next.velocityY())
                        > ServerConstants.ENTITY_VELOCITY_EPSILON
                || Math.abs(previous.velocityZ() - next.velocityZ())
                        > ServerConstants.ENTITY_VELOCITY_EPSILON
                || Math.abs(previous.health() - next.health())
                        > ServerConstants.ENTITY_HEALTH_EPSILON
                || previous.flags() != next.flags()
                || !previous.itemStack().equals(next.itemStack());
    }
}
