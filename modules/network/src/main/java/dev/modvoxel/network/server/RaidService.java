package dev.modvoxel.network.server;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.EntityType;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.engine.ai.AiMovement;
import dev.modvoxel.engine.entity.Entity;
import dev.modvoxel.engine.raid.Raid;
import dev.modvoxel.engine.raid.RaidOutcome;
import dev.modvoxel.engine.world.World;
import dev.modvoxel.network.protocol.Packet;

import java.util.ArrayList;
import java.util.List;

/**
 * 服务端袭击调度与玩家交互：不祥之兆触发、玩家英雄效果、灾厄村民无防守目标时追击/攻击在线玩家，
 * 以及活动袭击列表的权威同步。波次生成与清场由引擎 {@link World#raids()} 负责。
 */
final class RaidService {

    private static final ResourceLocation HERO_EFFECT =
            ResourceLocation.of("modvoxel.base", "hero_of_the_village");
    private static final int HERO_DURATION_TICKS = 6_000;
    private static final double RAID_TRIGGER_RADIUS = 48.0;
    private static final double RAIDER_PLAYER_RANGE = 32.0;
    private static final double RAIDER_ATTACK_REACH = 2.9;
    private static final String KEY_ATTACK_TICK = "raid_attack_tick";

    private final DedicatedServer server;
    private long revision;
    private String lastSignature = "";
    private boolean published;

    RaidService(DedicatedServer server) {
        this.server = server;
    }

    void clear() {
        revision = 0L;
        lastSignature = "";
        published = false;
    }

    void tick(World world) {
        processOutcomes(world);
        if (world.currentTick() > 0L && world.currentTick() % 20L == 0L) {
            triggerFromBadOmen(world);
        }
        engagePlayers(world);
        sync(world);
    }

    void sendSnapshot(ClientSession session) {
        if (server.runtime == null) {
            return;
        }
        World world = server.runtime.world();
        List<Packet.RaidEntry> entries = currentEntries(world);
        String signature = signature(entries);
        if (!published || !signature.equals(lastSignature)) {
            revision++;
            lastSignature = signature;
            published = true;
        }
        session.sendPacket(new Packet.RaidUpdate(revision, entries));
    }

    private List<Packet.RaidEntry> currentEntries(World world) {
        List<Raid> raids = world.raids().activeRaids();
        List<Packet.RaidEntry> entries = new ArrayList<>(raids.size());
        for (Raid raid : raids) {
            entries.add(new Packet.RaidEntry(
                    raid.id(), raid.center(), raid.badOmenLevel(), raid.currentWave(),
                    raid.totalWaves(), raid.status().name(), raid.raidersAlive(),
                    raid.defendersAlive(), raid.totalHealth(), raid.durationTicks(), raid.radius()));
        }
        return List.copyOf(entries);
    }

    private static String signature(List<Packet.RaidEntry> entries) {
        StringBuilder builder = new StringBuilder();
        for (Packet.RaidEntry entry : entries) {
            builder.append(entry.raidId()).append(':')
                    .append(entry.center().x()).append(',').append(entry.center().y()).append(',')
                    .append(entry.center().z()).append(':')
                    .append(entry.badOmenLevel()).append(':')
                    .append(entry.currentWave()).append('/').append(entry.totalWaves()).append(':')
                    .append(entry.status()).append(':')
                    .append(entry.raidersAlive()).append(':').append(entry.defendersAlive()).append(':')
                    .append(Double.doubleToLongBits(entry.totalHealth())).append(':')
                    .append(entry.durationTicks() / 20L).append(':')
                    .append(Double.doubleToLongBits(entry.radius())).append(';');
        }
        return builder.toString();
    }

    private void sync(World world) {
        List<Packet.RaidEntry> entries = currentEntries(world);
        String signature = signature(entries);
        if (!published || !signature.equals(lastSignature)) {
            revision++;
            lastSignature = signature;
            published = true;
            Packet.RaidUpdate packet = new Packet.RaidUpdate(revision, entries);
            for (ClientSession session : server.players.values()) {
                if (session.loggedIn) {
                    session.sendPacket(packet);
                }
            }
        }
    }

    private void processOutcomes(World world) {
        for (RaidOutcome outcome : world.raids().drainOutcomes()) {
            if (!outcome.victory()) {
                continue;
            }
            Vec3 center = new Vec3(
                    outcome.center().x() + 0.5, outcome.center().y(), outcome.center().z() + 0.5);
            double radius = outcome.radius() + 16.0;
            for (ClientSession session : new ArrayList<>(server.players.values())) {
                if (!session.loggedIn || session.dead) {
                    continue;
                }
                Vec3 position = new Vec3(session.x, session.y, session.z);
                if (position.distanceTo(center) <= radius) {
                    server.potions.applyEffect(
                            session, world, HERO_EFFECT, HERO_DURATION_TICKS, 0, false, true);
                    session.raidsWon++;
                    server.persistence.record(session);
                }
            }
        }
    }

    private void triggerFromBadOmen(World world) {
        for (ClientSession session : new ArrayList<>(server.players.values())) {
            if (!session.loggedIn || session.dead) {
                continue;
            }
            ResourceLocation badOmen = null;
            int amplifier = 0;
            for (ResourceLocation id : session.effects.keySet()) {
                if ("bad_omen".equals(id.path())) {
                    badOmen = id;
                    amplifier = session.effects.get(id).amplifier();
                    break;
                }
            }
            if (badOmen == null) {
                continue;
            }
            Entity nearest = null;
            double nearestDistance = RAID_TRIGGER_RADIUS * RAID_TRIGGER_RADIUS;
            Vec3 player = new Vec3(session.x, session.y, session.z);
            for (Entity entity : world.entities()) {
                if (entity == null || !entity.isAlive() || !"villager".equals(pathOf(world, entity))) {
                    continue;
                }
                double distance = entity.position().distanceTo(player);
                if (distance <= nearestDistance
                        && (nearest == null || distance < nearestDistance
                        || (distance == nearestDistance && entity.id() < nearest.id()))) {
                    nearest = entity;
                    nearestDistance = distance;
                }
            }
            if (nearest == null) {
                continue;
            }
            BlockPos center = new BlockPos(
                    (int) Math.floor(nearest.position().x()),
                    (int) Math.floor(nearest.position().y()),
                    (int) Math.floor(nearest.position().z()));
            int level = Math.max(1, Math.min(5, amplifier + 1));
            var started = world.raids().startRaid(center, level);
            if (started.isPresent()) {
                server.potions.removeEffect(session, badOmen);
            }
        }
    }

    private void engagePlayers(World world) {
        List<Raid> raids = world.raids().activeRaids();
        if (raids.isEmpty()) {
            return;
        }
        long tick = world.currentTick();
        for (Raid raid : raids) {
            for (int entityId : raid.raiderIds()) {
                Entity raider = world.entityOrNull(entityId);
                if (raider == null || !raider.isAlive() || raider.targetOrNull(world) != null) {
                    continue;
                }
                ClientSession target = null;
                double bestDistance = RAIDER_PLAYER_RANGE * RAIDER_PLAYER_RANGE;
                Vec3 raiderPos = raider.position();
                for (ClientSession session : server.players.values()) {
                    if (!session.loggedIn || session.dead) {
                        continue;
                    }
                    Vec3 playerPos = new Vec3(session.x, session.y, session.z);
                    double distance = raiderPos.distanceTo(playerPos);
                    if (distance <= bestDistance
                            && (target == null || distance < bestDistance
                            || (distance == bestDistance && session.playerId < target.playerId))) {
                        target = session;
                        bestDistance = distance;
                    }
                }
                if (target == null) {
                    continue;
                }
                if (bestDistance <= RAIDER_ATTACK_REACH * RAIDER_ATTACK_REACH) {
                    if (raider.getLong(KEY_ATTACK_TICK, 0L) <= tick) {
                        double damage = Math.max(2.0, raider.type().settings().attackDamage());
                        raider.putLong(KEY_ATTACK_TICK, tick + 20L);
                        AiMovement.stop(world, raider);
                        server.survival.applyDamage(target, world, damage, "raid", false);
                    }
                } else {
                    AiMovement.travelToward(world, raider,
                            new Vec3(target.x, target.y, target.z),
                            Math.max(0.18, raider.type().settings().movementSpeed()));
                }
            }
        }
    }

    private static String pathOf(World world, Entity entity) {
        Registry<EntityType> types = world.registries().registry(Registries.ENTITY_TYPE);
        return types.keyOf(entity.type()).map(key -> key.location().path()).orElse("");
    }
}
