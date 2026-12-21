package dev.modvoxel.engine.alchemy;

import dev.modvoxel.api.ResourceLocation;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * 官方基础药水定义表与运行时注册入口。默认定义覆盖 26.4.1 的 48 个官方基础药水路径；
 * 药水效果 id 指向效果注册表路径（含 Deep Freeze 的 {@code modvoxel.deepfreeze:freezing}）。
 */
public final class Potions {

    private static final String NS = "modvoxel.base";
    private static final String DEEP_FREEZE = "modvoxel.deepfreeze";
    private static final Map<ResourceLocation, PotionDefinition> DEFINITIONS = new LinkedHashMap<>();

    static {
        add("water", 0x385DC6);
        add("mundane", 0x385DC6);
        add("thick", 0x385DC6);
        add("awkward", 0x385DC6);

        timed("night_vision", 0xC2A0FF, true, false, "night_vision", 3600, 0);
        timed("invisibility", 0xF6F6F6, true, false, "invisibility", 3600, 0);
        timed("leaping", 0x8FFB7F, true, true, "jump_boost", 3600, 0);
        timed("fire_resistance", 0xFFA56B, true, false, "fire_resistance", 3600, 0);
        timed("swiftness", 0x7FA9FF, true, true, "speed", 3600, 0);
        timed("slowness", 0x8C8C8C, true, true, "slowness", 1800, 0);
        add("strong_slowness", 0x8C8C8C,
                new Effect("slowness", 400, 3));
        timed("turtle_master", 0xA7D4C1, true, true,
                new Effect("slowness", 400, 3), new Effect("resistance", 400, 2));
        timed("water_breathing", 0x7FFFE4, true, false, "water_breathing", 3600, 0);
        add("healing", 0xFF5A7A, new Effect("instant_health", 1, 0));
        add("strong_healing", 0xFF5A7A, new Effect("instant_health", 1, 1));
        add("harming", 0x7A2030, new Effect("instant_damage", 1, 0));
        add("strong_harming", 0x7A2030, new Effect("instant_damage", 1, 1));
        timed("poison", 0x7A9A3A, true, true, "poison", 900, 0);
        timed("regeneration", 0xFF7AA8, true, true, "regeneration", 900, 0);
        timed("strength", 0xFF6B3A, true, true, "strength", 3600, 0);
        timed("weakness", 0x8A8A8A, true, false, "weakness", 1800, 0);
        add("luck", 0x8FE08F, new Effect("luck", 6000, 0));
        timed("slow_falling", 0xC8C8E8, true, false, "slow_falling", 1800, 0);
        add("wind_charged", 0xB8E8FF, new Effect("wind_charged", 3600, 0));
        add("weaving", 0xC0A0FF, new Effect("weaving", 3600, 0));
        add("oozing", 0x8FD48F, new Effect("oozing", 3600, 0));
        add("infested", 0xA8C070, new Effect("infested", 3600, 0));
        add("freezing", 0x8FB6E8,
                new PotionEffectSpec(ResourceLocation.of(DEEP_FREEZE, "freezing"), 900, 0));
        add("long_freezing", 0x8FB6E8,
                new PotionEffectSpec(ResourceLocation.of(DEEP_FREEZE, "freezing"), 1800, 0));
    }

    private Potions() {
    }

    public static Optional<PotionDefinition> find(ResourceLocation id) {
        Objects.requireNonNull(id, "id");
        return Optional.ofNullable(DEFINITIONS.get(id));
    }

    public static PotionDefinition require(ResourceLocation id) {
        return find(id).orElseThrow(() -> new IllegalArgumentException("Unknown potion '" + id + "'"));
    }

    public static List<PotionDefinition> registered() {
        return List.copyOf(DEFINITIONS.values());
    }

    /** 注册自定义药水定义；同一 id 重复注册立即失败。 */
    public static synchronized PotionDefinition register(PotionDefinition definition) {
        Objects.requireNonNull(definition, "definition");
        if (DEFINITIONS.putIfAbsent(definition.id(), definition) != null) {
            throw new IllegalArgumentException("Duplicate potion definition '" + definition.id() + "'");
        }
        return definition;
    }

    public static ResourceLocation water() {
        return ResourceLocation.of(NS, "water");
    }

    public static ResourceLocation awkward() {
        return ResourceLocation.of(NS, "awkward");
    }

    private static void add(String path, int color, Effect... effects) {
        List<PotionEffectSpec> specs = new ArrayList<>();
        for (Effect effect : effects) {
            ResourceLocation effectId = effect.effectPath().contains(":")
                    ? ResourceLocation.parse(effect.effectPath())
                    : ResourceLocation.of(NS, effect.effectPath());
            specs.add(new PotionEffectSpec(effectId, effect.duration(), effect.amplifier()));
        }
        ResourceLocation id = ResourceLocation.of(NS, path);
        DEFINITIONS.put(id, new PotionDefinition(id, specs, color));
    }

    private static void add(String path, int color, PotionEffectSpec spec) {
        ResourceLocation id = ResourceLocation.of(NS, path);
        DEFINITIONS.put(id, new PotionDefinition(id, List.of(spec), color));
    }

    private static void timed(String path, int color, boolean longVariant, boolean strongVariant,
            String effect, int duration, int amplifier) {
        timed(path, color, longVariant, strongVariant, new Effect(effect, duration, amplifier));
    }

    private static void timed(String path, int color, boolean longVariant, boolean strongVariant,
            Effect... effects) {
        add(path, color, effects);
        if (longVariant) {
            List<Effect> longEffects = new ArrayList<>();
            for (Effect effect : effects) {
                longEffects.add(new Effect(effect.effectPath(),
                        effect.duration() * 2 + (path.equals("slowness") ? 1200 : 0),
                        effect.amplifier()));
            }
            add("long_" + path, color, longEffects.toArray(Effect[]::new));
        }
        if (strongVariant) {
            List<Effect> strongEffects = new ArrayList<>();
            for (Effect effect : effects) {
                int strongDuration = path.equals("slowness") ? 400
                        : path.equals("poison") ? 432
                        : path.equals("regeneration") ? 450
                        : Math.max(1, effect.duration() / 2);
                strongEffects.add(new Effect(effect.effectPath(), strongDuration,
                        Math.min(255, effect.amplifier() + 1)));
            }
            add("strong_" + path, color, strongEffects.toArray(Effect[]::new));
        }
    }

    private record Effect(String effectPath, int duration, int amplifier) {
    }
}
