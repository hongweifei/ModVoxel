package dev.modvoxel.network.server;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.EquipmentSlot;
import dev.modvoxel.api.content.Item;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.app.GameRuntime;
import dev.modvoxel.engine.entity.Entity;
import dev.modvoxel.engine.entity.EntityInventoryHolder;
import dev.modvoxel.engine.entity.animal.TameableEntity;
import dev.modvoxel.engine.entity.vehicle.BoatEntity;
import dev.modvoxel.engine.entity.vehicle.MinecartEntity;
import dev.modvoxel.engine.entity.vehicle.MountEntity;
import dev.modvoxel.engine.spawn.AnimalBreeding;
import dev.modvoxel.engine.world.World;
import dev.modvoxel.network.protocol.EntityInteractAction;
import dev.modvoxel.network.protocol.Packet;

import java.util.Set;

/**
 * 刻线程拥有的实体交互与骑乘服务：驯服、坐下、喂食繁殖、鞍/箱子/马铠、船与矿车骑乘及载具控制。
 *
 * <p>客户端仅提交实体 id、动作和有限控制输入；所有状态由服务端实体数据键持有。玩家骑乘位置由
 * 载具座位每刻计算并写入会话，客户端移动包在骑乘时被忽略。</p>
 */
final class EntityInteractionService {

    private static final Set<String> PET_FOODS = Set.of(
            "bone", "cod", "salmon", "cookie", "tropical_fish", "pufferfish");
    private static final Set<String> MOUNT_FOODS = Set.of(
            "wheat", "hay_block", "sugar", "apple", "golden_carrot", "golden_apple",
            "enchanted_golden_apple", "wheat_seeds", "carrot");
    private static final Set<String> DYES = Set.of(
            "white_dye", "orange_dye", "magenta_dye", "light_blue_dye", "yellow_dye",
            "lime_dye", "pink_dye", "gray_dye", "light_gray_dye", "cyan_dye", "purple_dye",
            "blue_dye", "brown_dye", "green_dye", "red_dye", "black_dye");

    private final DedicatedServer server;

    EntityInteractionService(DedicatedServer server) {
        this.server = server;
    }

    void handleInteract(ClientSession session, Packet.EntityInteractRequest request) {
        GameRuntime current = server.runtime;
        if (!session.loggedIn || current == null) {
            return;
        }
        if (session.dead) {
            reject(session, request, "Player is dead");
            return;
        }
        World world = current.world();
        Entity entity = world.entity(request.entityId()).orElse(null);
        if (entity == null || entity.isDead()) {
            reject(session, request, "Entity is not available");
            return;
        }
        if (!withinReach(session, entity)) {
            reject(session, request, "Entity is out of reach");
            return;
        }
        switch (request.action()) {
            case DISMOUNT -> {
                if (session.ridingEntityId == 0) {
                    reject(session, request, "Player is not riding an entity");
                } else {
                    dismount(session, world, request);
                }
            }
            case MOUNT -> mount(session, world, entity, request);
            case OPEN_INVENTORY -> openInventory(session, entity, request);
            case INTERACT -> interact(session, world, entity, request);
        }
    }

    private void interact(
            ClientSession session, World world, Entity entity, Packet.EntityInteractRequest request) {
        ItemStack held = session.inventory.getStack(session.heldSlot);
        String path = itemPath(world, held);
        if (entity instanceof TameableEntity tameable) {
            if (handleTameable(session, world, entity, tameable, held, path, request)) {
                return;
            }
        }
        if (entity instanceof BoatEntity || entity instanceof MinecartEntity) {
            if (held.isEmpty()) {
                mount(session, world, entity, request);
            } else {
                reject(session, request, "Use an empty hand to ride this vehicle");
            }
            return;
        }
        accept(session, request);
    }

    private boolean handleTameable(
            ClientSession session,
            World world,
            Entity entity,
            TameableEntity tameable,
            ItemStack held,
            String path,
            Packet.EntityInteractRequest request) {
        if (!tameable.isTamed()) {
            boolean pet = entity instanceof TameableEntity && !(entity instanceof MountEntity);
            boolean acceptedFood = pet ? PET_FOODS.contains(path) : MOUNT_FOODS.contains(path);
            if (held.isEmpty() || acceptedFood) {
                tameable.tame(session.username);
                tameable.setSitting(false);
                entity.setVisualFlag(ResourceLocation.of("modvoxel.base", "tamed"), true);
                if (!held.isEmpty()) {
                    consumeHeld(session, held);
                }
                accept(session, request);
                return true;
            }
            return false;
        }
        if (world.currentTick() > 0L) {
            // 交互在刻线程运行；过期求偶状态由动物刻清理。
        }
        if (path.endsWith("_horse_armor") && entity instanceof MountEntity mount) {
            mount.setArmor(held);
            consumeHeld(session, held);
            accept(session, request);
            return true;
        }
        if (path.equals("wolf_armor") && entity instanceof TameableEntity wolfPet) {
            wolfPet.setEquipment(EquipmentSlot.CHEST, held);
            consumeHeld(session, held);
            accept(session, request);
            return true;
        }
        if (path.equals("saddle") && entity instanceof MountEntity mount) {
            if (!mount.setSaddled(true)) {
                reject(session, request, "This mount cannot be saddled");
                return true;
            }
            entity.setVisualFlag(ResourceLocation.of("modvoxel.base", "saddled"), true);
            consumeHeld(session, held);
            accept(session, request);
            return true;
        }
        if (path.equals("chest") && entity instanceof MountEntity mount) {
            if (!mount.setChested(true)) {
                reject(session, request, "This mount cannot carry a chest");
                return true;
            }
            entity.setVisualFlag(ResourceLocation.of("modvoxel.base", "chested"), true);
            consumeHeld(session, held);
            accept(session, request);
            return true;
        }
        if (DYES.contains(path) && entity instanceof TameableEntity pet) {
            int color = DYE_COLORS.getOrDefault(path, 0);
            pet.setCollarColor(color);
            consumeHeld(session, held);
            accept(session, request);
            return true;
        }
        if (!held.isEmpty() && (PET_FOODS.contains(path) || MOUNT_FOODS.contains(path))) {
            AnimalBreeding.markInLove(entity, world.currentTick()
                    + AnimalBreeding.BREED_COOLDOWN_TICKS);
            Entity partner = nearestPartner(world, entity);
            if (partner != null) {
                AnimalBreeding.breedInLove(world, entity, partner,
                        AnimalBreeding.DEFAULT_GROWTH_TICKS);
            }
            consumeHeld(session, held);
            accept(session, request);
            return true;
        }
        if (held.isEmpty()) {
            if (entity instanceof MountEntity mount && mount.isSaddled()) {
                mount(session, world, entity, request);
                return true;
            }
            if (entity instanceof TameableEntity pet && !(entity instanceof MountEntity)) {
                pet.toggleSitting();
                entity.setVisualFlag(ResourceLocation.of("modvoxel.base", "sitting"),
                        pet.isSitting());
                accept(session, request);
                return true;
            }
        }
        return false;
    }

    private static final java.util.Map<String, Integer> DYE_COLORS = java.util.Map.ofEntries(
            java.util.Map.entry("white_dye", 0),
            java.util.Map.entry("orange_dye", 1),
            java.util.Map.entry("magenta_dye", 2),
            java.util.Map.entry("light_blue_dye", 3),
            java.util.Map.entry("yellow_dye", 4),
            java.util.Map.entry("lime_dye", 5),
            java.util.Map.entry("pink_dye", 6),
            java.util.Map.entry("gray_dye", 7),
            java.util.Map.entry("light_gray_dye", 8),
            java.util.Map.entry("cyan_dye", 9),
            java.util.Map.entry("purple_dye", 10),
            java.util.Map.entry("blue_dye", 11),
            java.util.Map.entry("brown_dye", 12),
            java.util.Map.entry("green_dye", 13),
            java.util.Map.entry("red_dye", 14),
            java.util.Map.entry("black_dye", 15));

    private static Entity nearestPartner(World world, Entity entity) {
        Entity best = null;
        double bestDistance = 4.0;
        for (Entity candidate : world.entities()) {
            if (candidate == entity || candidate.type() != entity.type() || candidate.isDead()
                    || AnimalBreeding.isBaby(candidate)
                    || !AnimalBreeding.isInLove(candidate, world.currentTick())) {
                continue;
            }
            double distance = entity.position().distanceTo(candidate.position());
            if (distance < bestDistance) {
                best = candidate;
                bestDistance = distance;
            }
        }
        return best;
    }

    private void mount(
            ClientSession session, World world, Entity entity, Packet.EntityInteractRequest request) {
        if (session.ridingEntityId != 0) {
            reject(session, request, "Player is already riding an entity");
            return;
        }
        if (entity instanceof MountEntity mount
                && (!mount.isTamed() || !mount.isSaddled())) {
            reject(session, request, "Mount must be tamed and saddled");
            return;
        }
        if (!(entity instanceof BoatEntity || entity instanceof MinecartEntity
                || entity instanceof MountEntity)) {
            reject(session, request, "Entity is not rideable");
            return;
        }
        int occupied = entity.passengers().size();
        for (ClientSession other : server.players.values()) {
            if (other.ridingEntityId == entity.id()) {
                occupied++;
            }
        }
        if (occupied >= entity.maxPassengers()) {
            reject(session, request, "Vehicle has no free seat");
            return;
        }
        int seat = occupied;
        session.ridingEntityId = entity.id();
        session.ridingSeat = seat;
        session.mountRevision++;
        Vec3 seatPosition = entity.seatPosition(world, seat);
        session.x = seatPosition.x();
        session.y = seatPosition.y();
        session.z = seatPosition.z();
        session.yaw = entity.yaw();
        session.pitch = entity.pitch();
        session.onGround = false;
        session.flying = false;
        session.lastChunk = ServerGeometry.chunkOf(session.x, session.z);
        sendMountUpdate(session);
        broadcastMove(session);
        accept(session, request);
    }

    private void dismount(
            ClientSession session, World world, Packet.EntityInteractRequest request) {
        Entity vehicle = world.entity(session.ridingEntityId).orElse(null);
        int previous = session.ridingEntityId;
        session.ridingEntityId = 0;
        session.ridingSeat = 0;
        session.mountRevision++;
        if (vehicle != null) {
            Vec3 position = vehicle.seatPosition(world, 0);
            session.x = position.x();
            session.y = position.y();
            session.z = position.z();
            session.yaw = vehicle.yaw();
            session.pitch = vehicle.pitch();
        }
        session.onGround = ServerGeometry.hasSupportAt(world, session.x, session.y, session.z);
        session.fallTracker.reset(session.y);
        session.lastChunk = ServerGeometry.chunkOf(session.x, session.z);
        sendMountUpdate(session);
        broadcastMove(session);
        accept(session, request);
    }

    void handleControl(ClientSession session, Packet.VehicleControl control) {
        GameRuntime current = server.runtime;
        if (!session.loggedIn || current == null
                || session.ridingEntityId == 0
                || control.entityId() != session.ridingEntityId) {
            return;
        }
        World world = current.world();
        Entity vehicle = world.entity(control.entityId()).orElse(null);
        if (vehicle == null || vehicle.isDead()) {
            return;
        }
        vehicle.control(control.forward(), control.strafe(), control.jumping());
    }

    /** 车主刻钩子：校验载具并同步玩家座位位置。 */
    void tick(World world) {
        for (ClientSession session : new java.util.ArrayList<>(server.players.values())) {
            if (session.ridingEntityId == 0) {
                continue;
            }
            if (session.dead) {
                session.ridingEntityId = 0;
                session.ridingSeat = 0;
                session.mountRevision++;
                sendMountUpdate(session);
                continue;
            }
            Entity vehicle = world.entity(session.ridingEntityId).orElse(null);
            if (vehicle == null || vehicle.isDead()) {
                session.ridingEntityId = 0;
                session.ridingSeat = 0;
                session.mountRevision++;
                sendMountUpdate(session);
                session.onGround = ServerGeometry.hasSupportAt(world, session.x, session.y, session.z);
                broadcastMove(session);
                continue;
            }
            Vec3 seat = vehicle.seatPosition(world, Math.min(
                    session.ridingSeat, vehicle.maxPassengers() - 1));
            session.x = seat.x();
            session.y = seat.y();
            session.z = seat.z();
            session.yaw = vehicle.yaw();
            session.pitch = vehicle.pitch();
            session.onGround = false;
            session.lastChunk = ServerGeometry.chunkOf(session.x, session.z);
            broadcastMove(session);
        }
    }

    private void openInventory(
            ClientSession session, Entity entity, Packet.EntityInteractRequest request) {
        if (!(entity instanceof EntityInventoryHolder holder) || !holder.hasInventory()) {
            reject(session, request, "Entity has no inventory");
            return;
        }
        server.containers.handleOpenEntity(session, entity, holder);
        accept(session, request);
    }

    void sendMountUpdate(ClientSession session) {
        session.sendPacket(new Packet.PlayerMountUpdate(
                session.playerId, session.mountRevision, session.ridingEntityId, session.ridingSeat));
    }

    private void broadcastMove(ClientSession session) {
        server.playerService.broadcast(new Packet.PlayerMove(
                session.playerId, session.x, session.y, session.z, session.yaw, session.pitch), session);
    }

    private void accept(ClientSession session, Packet.EntityInteractRequest request) {
        session.sendPacket(new Packet.EntityInteractResult(request.sequenceId(), true, ""));
    }

    private void reject(ClientSession session, Packet.EntityInteractRequest request, String reason) {
        session.sendPacket(new Packet.EntityInteractResult(
                request.sequenceId(), false, reason == null ? "" : reason));
    }

    private void consumeHeld(ClientSession session, ItemStack held) {
        session.inventory.setStack(session.heldSlot, held.shrink(1));
        session.inventoryRevision++;
        server.playerService.sendInventorySnapshot(session);
    }

    private static boolean withinReach(ClientSession session, Entity entity) {
        Vec3 position = entity.position();
        double dx = position.x() - session.x;
        double dy = position.y() - session.y;
        double dz = position.z() - session.z;
        return dx * dx + dy * dy + dz * dz
                <= DedicatedServer.MAX_REACH * DedicatedServer.MAX_REACH;
    }

    private static String itemPath(World world, ItemStack stack) {
        if (stack.isEmpty()) {
            return "";
        }
        Registry<Item> items = world.registries().registry(Registries.ITEM);
        return items.keyOf(stack.item()).map(key -> key.location().path()).orElse("");
    }
}
