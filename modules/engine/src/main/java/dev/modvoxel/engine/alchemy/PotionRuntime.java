package dev.modvoxel.engine.alchemy;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.DataComponents;
import dev.modvoxel.api.content.Item;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.content.MobEffect;
import dev.modvoxel.api.gameplay.DamageKind;
import dev.modvoxel.api.gameplay.DamageSource;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.engine.combat.Combat;
import dev.modvoxel.engine.entity.EffectRuntime;
import dev.modvoxel.engine.entity.Entity;
import dev.modvoxel.engine.world.World;

import java.util.Objects;

/** 药水效果应用辅助：饮用、飞溅/滞留区域与药箭命中。 */
public final class PotionRuntime {

    public static final int DRINK_TICKS = 32;
    public static final double SPLASH_RADIUS = 4.0;
    public static final double LINGERING_RADIUS = 3.0;

    private PotionRuntime() {
    }

    public static boolean isPotionItem(World world, Item item) {
        String path = itemPath(world, item);
        return "potion".equals(path) || "splash_potion".equals(path)
                || "lingering_potion".equals(path) || "tipped_arrow".equals(path);
    }

    public static boolean isDrinkable(World world, Item item) {
        return "potion".equals(itemPath(world, item));
    }

    public static boolean isThrowable(World world, Item item) {
        String path = itemPath(world, item);
        return "splash_potion".equals(path) || "lingering_potion".equals(path)
                || "tipped_arrow".equals(path);
    }

    public static String itemPath(World world, Item item) {
        return world.registries().registry(Registries.ITEM)
                .keyOf(item)
                .map(key -> key.location().path())
                .orElse("");
    }

    public static ResourceLocation potionId(ItemStack potion) {
        if (potion == null || potion.isEmpty()) {
            return Potions.water();
        }
        return potion.getComponent(DataComponents.POTION).orElse(Potions.water());
    }

    public static void apply(World world, Entity target, ItemStack potion) {
        apply(world, target, potion, 1.0, 0);
    }

    public static void applyPotion(World world, Entity target, ItemStack potion) {
        apply(world, target, potion, 1.0, 0);
    }

    public static void applyPotion(World world, Entity target, ItemStack potion,
            double durationMultiplier, int amplifierBonus) {
        apply(world, target, potion, durationMultiplier, amplifierBonus);
    }

    public static void apply(World world, Entity target, ItemStack potion, double durationMultiplier, int amplifierBonus) {
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(target, "target");
        if (potion.isEmpty() || !target.isAlive()) {
            return;
        }
        ResourceLocation potionId = potionId(potion);
        Potions.find(potionId).ifPresent(definition -> applyDefinition(
                world, target, definition, durationMultiplier, amplifierBonus));
    }

    public static void applyDefinition(World world, Entity target, PotionDefinition definition,
            double durationMultiplier, int amplifierBonus) {
        for (PotionEffectSpec spec : definition.effects()) {
            applyEffect(world, target, spec, durationMultiplier, amplifierBonus);
        }
    }

    public static void applyId(World world, Entity target, ResourceLocation effectId,
            int duration, int amplifier) {
        applyEffect(world, target,
                new PotionEffectSpec(effectId, Math.max(1, duration), Math.max(0, amplifier)), 1, 0);
    }

    private static void applyEffect(World world, Entity target, PotionEffectSpec spec,
            double durationMultiplier, int amplifierBonus) {
        if (!target.isAlive()) {
            return;
        }
        String path = spec.effectId().path();
        int amplifier = Math.min(255, spec.amplifier() + amplifierBonus);
        if ("instant_health".equals(path)) {
            double heal = 4.0 * (amplifier + 1);
            target.setHealth(Math.min(target.maxHealth(), target.health() + heal));
            return;
        }
        if ("instant_damage".equals(path)) {
            double amount = 3.0 * (amplifier + 1);
            Combat.damage(world, target, DamageSource.of(DamageKind.MAGIC), amount);
            return;
        }
        Registry<MobEffect> effects = world.registries().registry(Registries.MOB_EFFECT);
        MobEffect effect = effects.get(spec.effectId()).orElse(null);
        if (effect == null) {
            return;
        }
        int duration = Math.max(1, (int) Math.round(spec.durationTicks() * Math.max(0.0, durationMultiplier)));
        EffectRuntime.apply(world, target, effect, duration, amplifier);
    }

    public static int applyArea(World world, Vec3 center, double radius, ItemStack potion,
            double durationMultiplier, int amplifierBonus) {
        return applyArea(world, center, radius, potion, durationMultiplier, amplifierBonus, -1);
    }

    public static int applyArea(World world, Vec3 center, double radius, ItemStack potion,
            double durationMultiplier, int amplifierBonus, int sourceEntityId) {
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(center, "center");
        if (potion.isEmpty() || radius <= 0.0) {
            return 0;
        }
        int applied = 0;
        for (Entity entity : world.entities()) {
            if (entity.id() == sourceEntityId || !entity.isAlive()) {
                continue;
            }
            if (entity.position().distanceTo(center) <= radius) {
                apply(world, entity, potion, durationMultiplier, amplifierBonus);
                applied++;
            }
        }
        return applied;
    }
}
