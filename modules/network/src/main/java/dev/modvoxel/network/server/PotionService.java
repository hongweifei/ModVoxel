package dev.modvoxel.network.server;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.DataComponents;
import dev.modvoxel.api.content.EntityType;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.content.MobEffect;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.engine.alchemy.PotionDefinition;
import dev.modvoxel.engine.alchemy.PotionEffectSpec;
import dev.modvoxel.engine.alchemy.PotionRuntime;
import dev.modvoxel.engine.alchemy.Potions;
import dev.modvoxel.engine.entity.Projectile;
import dev.modvoxel.engine.entity.ProjectileHit;
import dev.modvoxel.engine.entity.ProjectileProperties;
import dev.modvoxel.engine.entity.Projectiles;
import dev.modvoxel.engine.world.World;
import dev.modvoxel.network.protocol.Packet;
import dev.modvoxel.network.protocol.Protocol;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * 刻线程权威服务端药水/状态效果运行时：玩家效果同步、持续时间刻、滞留药水区域云、
 * 投掷药水与药箭的命中效果结算。
 */
final class PotionService {

    private record LingeringCloud(
            Vec3 center, ItemStack potion, int remainingTicks, int ownerEntityId) {
    }

    private final DedicatedServer server;
    private final List<LingeringCloud> clouds = new ArrayList<>();

    PotionService(DedicatedServer server) {
        this.server = server;
    }

    void clear() {
        clouds.clear();
    }

    void sendEffectsSnapshot(ClientSession session) {
        session.sendPacket(effectsPacket(session));
    }

    private Packet.PlayerEffectsUpdate effectsPacket(ClientSession session) {
        List<Packet.PlayerEffectsUpdate.EffectEntry> entries = new ArrayList<>();
        List<ResourceLocation> ids = new ArrayList<>(session.effects.keySet());
        ids.sort(Comparator.comparing(ResourceLocation::toString));
        for (ResourceLocation id : ids) {
            ClientSession.SessionEffect effect = session.effects.get(id);
            if (effect == null || effect.remainingTicks() <= 0) {
                continue;
            }
            entries.add(new Packet.PlayerEffectsUpdate.EffectEntry(
                    id,
                    Math.min(Protocol.MAX_EFFECT_DURATION_TICKS, effect.remainingTicks()),
                    Math.max(0, Math.min(Protocol.MAX_EFFECT_AMPLIFIER, effect.amplifier())),
                    false,
                    true));
        }
        return new Packet.PlayerEffectsUpdate(session.playerId, session.effectsRevision, entries);
    }

    void broadcastEffects(ClientSession subject) {
        subject.effectsRevision++;
        Packet.PlayerEffectsUpdate packet = effectsPacket(subject);
        for (ClientSession viewer : server.players.values()) {
            viewer.sendPacket(packet);
        }
    }

    void clearEffects(ClientSession session, boolean notify) {
        if (session.effects.isEmpty()) {
            return;
        }
        session.effects.clear();
        if (notify) {
            broadcastEffects(session);
        }
    }

    boolean removeEffect(ClientSession session, ResourceLocation effectId) {
        boolean removed = session.effects.remove(effectId) != null;
        if (removed) {
            broadcastEffects(session);
        }
        return removed;
    }

    void applyEffect(
            ClientSession session,
            World world,
            ResourceLocation effectId,
            int durationTicks,
            int amplifier,
            boolean ambient,
            boolean showParticles) {
        Objects.requireNonNull(session, "session");
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(effectId, "effectId");
        MobEffect effect = world.registries().registry(Registries.MOB_EFFECT).get(effectId).orElse(null);
        if (effect == null) {
            return;
        }
        int clampedAmplifier = Math.max(0, Math.min(effect.settings().maxAmplifier(), amplifier));
        String path = effectId.path();
        if (path.equals("instant_health")) {
            session.health = Math.min(Protocol.MAX_HEALTH,
                    session.health + 4.0 * (clampedAmplifier + 1));
            server.survival.updateSurvivalBroadcast(session);
            return;
        }
        if (path.equals("instant_damage")) {
            server.survival.applyDamage(session, world,
                    3.0 * (clampedAmplifier + 1), "potion", true);
            return;
        }
        int duration = Math.max(1, Math.min(Protocol.MAX_EFFECT_DURATION_TICKS, durationTicks));
        ClientSession.SessionEffect existing = session.effects.get(effectId);
        if (existing == null) {
            session.effects.put(effectId, new ClientSession.SessionEffect(clampedAmplifier, duration));
        } else if (clampedAmplifier > existing.amplifier()) {
            session.effects.put(effectId, new ClientSession.SessionEffect(clampedAmplifier, duration));
        } else {
            session.effects.put(effectId, new ClientSession.SessionEffect(
                    existing.amplifier(), Math.max(existing.remainingTicks(), duration)));
        }
        broadcastEffects(session);
    }

    void applyPotion(ClientSession session, World world, ItemStack potion,
            double durationScale, int amplifierBonus) {
        if (potion.isEmpty()) {
            return;
        }
        ResourceLocation potionId = potion.getComponent(DataComponents.POTION).orElse(Potions.water());
        PotionDefinition definition = Potions.find(potionId).orElse(null);
        if (definition == null) {
            return;
        }
        for (PotionEffectSpec spec : definition.effects()) {
            int duration = Math.max(1, (int) Math.round(spec.durationTicks() * Math.max(0.0, durationScale)));
            applyEffect(session, world, spec.effectId(), duration,
                    Math.min(255, spec.amplifier() + amplifierBonus), false, true);
        }
    }

    void applyAreaToPlayers(World world, Vec3 center, double radius, ItemStack potion,
            double durationScale, int amplifierBonus, int excludedPlayerId) {
        for (ClientSession session : new ArrayList<>(server.players.values())) {
            if (session.dead || !session.loggedIn) {
                continue;
            }
            if (session.playerId == excludedPlayerId) {
                continue;
            }
            Vec3 position = new Vec3(session.x, session.y, session.z);
            if (position.distanceTo(center) <= radius) {
                applyPotion(session, world, potion, durationScale, amplifierBonus);
            }
        }
    }

    void tick(World world) {
        for (ClientSession session : new ArrayList<>(server.players.values())) {
            if (!session.loggedIn || session.dead || session.effects.isEmpty()) {
                continue;
            }
            boolean changed = false;
            boolean removed = false;
            boolean syncPoint = false;
            for (ResourceLocation id : new ArrayList<>(session.effects.keySet())) {
                ClientSession.SessionEffect effect = session.effects.get(id);
                if (effect == null) {
                    continue;
                }
                int remaining = effect.remainingTicks() - 1;
                if (remaining <= 0) {
                    session.effects.remove(id);
                    changed = true;
                    removed = true;
                    continue;
                }
                session.effects.put(id, new ClientSession.SessionEffect(effect.amplifier(), remaining));
                tickPeriodic(session, world, id, effect.amplifier(), remaining);
                if (session.dead) {
                    break;
                }
                if (remaining % 20 == 0) {
                    syncPoint = true;
                }
            }
            if (changed || syncPoint) {
                broadcastEffects(session);
            }
        }
        tickClouds(world);
    }

    private void tickPeriodic(ClientSession session, World world, ResourceLocation id,
            int amplifier, int remainingTicks) {
        String path = id.path();
        if (path.equals("poison") && remainingTicks % 25 == 0) {
            if (session.health > 1.0) {
                server.survival.applyDamage(session, world, 0.5, "poison", true);
            }
        } else if (path.equals("wither") && remainingTicks % 40 == 0) {
            server.survival.applyDamage(session, world, 1.0, "wither", true);
        } else if (path.equals("regeneration") && remainingTicks % 50 == 0) {
            if (session.health > 0.0 && session.health < Protocol.MAX_HEALTH) {
                session.health = Math.min(Protocol.MAX_HEALTH, session.health + 1.0);
                server.survival.updateSurvivalBroadcast(session);
            }
        }
    }

    private void tickClouds(World world) {
        if (clouds.isEmpty()) {
            return;
        }
        List<LingeringCloud> next = new ArrayList<>();
        for (LingeringCloud cloud : clouds) {
            int remaining = cloud.remainingTicks() - 1;
            if (remaining <= 0) {
                continue;
            }
            if (remaining % 20 == 0) {
                PotionRuntime.applyArea(world, cloud.center(), PotionRuntime.LINGERING_RADIUS,
                        cloud.potion(), 0.25, 0, cloud.ownerEntityId());
                applyAreaToPlayers(world, cloud.center(), PotionRuntime.LINGERING_RADIUS,
                        cloud.potion(), 0.25, 0, cloud.ownerEntityId());
            }
            next.add(new LingeringCloud(cloud.center(), cloud.potion(), remaining, cloud.ownerEntityId()));
        }
        clouds.clear();
        clouds.addAll(next);
    }

    /** 投掷药水或药箭；返回是否成功生成投掷物。 */
    boolean throwPotion(ClientSession session, World world, ItemStack stack, Vec3 direction) {
        if (stack.isEmpty() || direction.lengthSquared() == 0.0) {
            return false;
        }
        String path = world.registries().registry(Registries.ITEM)
                .keyOf(stack.item()).map(key -> key.location().path()).orElse("");
        String entityPath;
        double speed;
        if (path.equals("splash_potion")) {
            entityPath = "splash_potion";
            speed = 0.55;
        } else if (path.equals("lingering_potion")) {
            entityPath = "lingering_potion";
            speed = 0.45;
        } else if (path.equals("tipped_arrow")) {
            entityPath = "tipped_arrow";
            speed = 1.1;
        } else {
            return false;
        }
        EntityType type = findEntityType(world, entityPath);
        if (type == null && path.equals("tipped_arrow")) {
            type = findEntityType(world, "arrow");
        }
        if (type == null) {
            return false;
        }
        ItemStack potion = stack.withCount(1);
        Vec3 position = new Vec3(session.x, session.y + 1.5, session.z);
        Vec3 velocity = direction.normalize().scale(speed);
        ProjectileProperties properties = new ProjectileProperties(0.03, 0.98, 300);
        int owner = (int) Math.min(Integer.MAX_VALUE, session.playerId);
        Optional<Projectile> spawned = Projectiles.spawn(world, type, position, velocity,
                properties, owner, (impactWorld, projectile, hit) -> onImpact(
                        session, impactWorld, projectile, hit, potion, path));
        if (spawned.isPresent()) {
            return true;
        }
        return false;
    }

    private void onImpact(
            ClientSession session,
            World world,
            Projectile projectile,
            ProjectileHit hit,
            ItemStack potion,
            String path) {
        Vec3 center = projectile.position();
        if (path.equals("splash_potion")) {
            PotionRuntime.applyArea(world, center, PotionRuntime.SPLASH_RADIUS, potion, 0.75, 0, -1);
            applyAreaToPlayers(world, center, PotionRuntime.SPLASH_RADIUS, potion, 0.75, 0, -1);
            return;
        }
        if (path.equals("lingering_potion")) {
            PotionRuntime.applyArea(world, center, PotionRuntime.LINGERING_RADIUS, potion, 0.25, 0, -1);
            applyAreaToPlayers(world, center, PotionRuntime.LINGERING_RADIUS, potion, 0.25, 0, -1);
            clouds.add(new LingeringCloud(center, potion, 200, -1));
            return;
        }
        // 药箭：命中实体时直接应用，否则在落点很小的范围结算。
        if (hit.hitEntity().isPresent()) {
            PotionRuntime.apply(world, hit.hitEntity().get(), potion, 0.125, 0);
        } else {
            PotionRuntime.applyArea(world, center, 0.5, potion, 0.125, 0, -1);
        }
    }

    private static EntityType findEntityType(World world, String path) {
        Registry<EntityType> types = world.registries().registry(Registries.ENTITY_TYPE);
        for (ResourceLocation id : types.locations().stream().sorted().toList()) {
            if (id.path().equals(path)) {
                return types.get(id).orElse(null);
            }
        }
        return null;
    }
}
