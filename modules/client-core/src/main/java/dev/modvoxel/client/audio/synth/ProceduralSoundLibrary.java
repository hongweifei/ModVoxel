package dev.modvoxel.client.audio.synth;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.sound.PcmBuffer;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * 原始运行时程序合成的公共立面。按声音系列将 id 和调度标准化为内聚包专用合成器：{@link BlockSoundSynth}/{@link MaterialSynth}/{@link MaterialProfiles}（材质）、{@link EntitySynth}
 * （实体）、{@link UiSynth}、{@link PlayerSynth}、{@link ItemSynth}、{@link CombatSynth}、{@link WeatherSynth}、{@link AmbientSynth}、{@link MusicSynth} 和 {@link EventSynth}；共享纹理住在 {@link SynthFx}。不使用 Mojang 资源。
 *
 * <p>对于给定的 id、采样率和种子，输出是确定的；未知的模组 ids 获得确定性的通用提示。合成仅在音频或预热线程上运行。</p>
 */
public final class ProceduralSoundLibrary {

    private static final String[] MATERIAL_ACTIONS = {"break", "place", "step", "hit", "fall", "land"};
    private static final String[] INTERACTIVE_ACTIONS = {"open", "close", "use", "chime", "click", "fill", "empty"};

    private ProceduralSoundLibrary() {
    }

    /** 程序合成器涵盖的所有内置 ID（用于自测试）。 */
    public static List<ResourceLocation> builtinIds() {
        List<ResourceLocation> ids = new ArrayList<>();
        for (MaterialKind material : MaterialKind.values()) {
            for (String action : MATERIAL_ACTIONS) {
                ids.add(material.soundId(action));
            }
            if (material.interactive() || material == MaterialKind.WATER || material == MaterialKind.LAVA) {
                for (String action : INTERACTIVE_ACTIONS) {
                    ids.add(material.soundId(action));
                }
            }
        }
        for (String ui : new String[] {"hover", "click", "confirm", "error", "open", "close", "navigate",
                "tab", "scroll", "pop", "page_turn", "toggle_on", "toggle_off"}) {
            ids.add(builtin("ui/" + ui));
        }
        for (String player : new String[] {"pickup", "hurt", "hurt_drown", "hurt_freeze", "hurt_fire",
                "hurt_berry", "death", "burp", "breath", "hit", "attack_weak", "attack_strong", "attack_crit",
                "attack_sweep", "attack_knockback", "fall_small", "fall_big", "land", "step", "eat", "drink",
                "bowl", "splash", "splash_high", "swim", "levelup", "teleport", "equip", "unequip", "wings"}) {
            ids.add(builtin("player/" + player));
        }
        for (String item : new String[] {"equip", "equip_metal", "equip_leather", "equip_generic", "unequip",
                "axe", "bone_meal", "bottle", "brush", "bucket_fill", "bucket_empty", "bucket_lava", "bundle",
                "plant", "dye", "ignite", "horn", "tool_dig", "wax", "shears", "spyglass", "totem"}) {
            ids.add(builtin("item/" + item));
        }
        for (String combat : new String[] {"hit", "hit_metal", "hit_wood", "hit_flesh", "swing", "explosion",
                "explosion_small", "arrow_shoot", "arrow_hit", "bow_shoot", "crossbow_load", "crossbow_shoot",
                "crossbow_hit", "sword_swing", "sword_hit", "shield_block", "shield_break", "mace_smash",
                "trident_throw", "trident_hit", "trident_riptide", "thorns", "armor_equip", "firework",
                "wind_charge", "potion_throw", "potion_break"}) {
            ids.add(builtin("combat/" + combat));
        }
        for (String weather : new String[] {"rain", "snow", "thunder", "lightning"}) {
            ids.add(builtin("weather/" + weather));
        }
        for (String ambient : new String[] {"wind", "water", "lava", "cave", "underwater", "rain", "nether",
                "forest", "desert", "snow", "deepfreeze", "portal", "soul_escape"}) {
            ids.add(builtin("ambient/" + ambient));
        }
        for (String music : new String[] {"menu", "overworld_day", "overworld_night", "deepfreeze",
                "underwater", "jukebox_1", "jukebox_2", "jukebox_3", "jukebox_4"}) {
            ids.add(builtin("music/" + music));
        }
        ids.add(builtin("event/omen"));
        ids.add(builtin("event/horn"));
        // 代表性的实体原型变体（支持所有实体/<subject>/<family> id）。
        for (SoundArchetype archetype : new SoundArchetype[] {SoundArchetype.HUMANOID_ZOMBIE,
                SoundArchetype.SKELETON, SoundArchetype.CREEPER, SoundArchetype.SPIDER, SoundArchetype.SLIME,
                SoundArchetype.VILLAGER, SoundArchetype.COW, SoundArchetype.PIG, SoundArchetype.SHEEP,
                SoundArchetype.WOLF, SoundArchetype.CAT, SoundArchetype.CHICKEN, SoundArchetype.BEE,
                SoundArchetype.PARROT, SoundArchetype.FISH, SoundArchetype.GUARDIAN, SoundArchetype.GHAST,
                SoundArchetype.BLAZE, SoundArchetype.WITHER, SoundArchetype.DRAGON, SoundArchetype.WARDEN,
                SoundArchetype.BREEZE, SoundArchetype.GOLEM, SoundArchetype.HORSE, SoundArchetype.TNT,
                SoundArchetype.ARROW, SoundArchetype.LIGHTNING, SoundArchetype.SULFUR_CUBE}) {
            for (String family : new String[] {"ambient", "hurt", "death", "attack", "step"}) {
                ids.add(builtin("entity/" + archetype.id() + "/" + family));
            }
        }
        ids.addAll(List.of(
                builtin("block/stone/open"), builtin("block/door/open"), builtin("block/chest/open"),
                builtin("block/copper_chest/close"), builtin("block/anvil/use"), builtin("block/portal/use"),
                builtin("block/enchanting/use"), builtin("block/brewing/use")));
        return List.copyOf(ids);
    }

    private static ResourceLocation builtin(String path) {
        return ResourceLocation.of(ResourceLocation.DEFAULT_NAMESPACE, path);
    }

    /**
     * 合成声音 ID。识别内置 ID、奇偶校验样式事件 id 和实体原型模式；仅对于真正无法识别的输入返回空（模组可以提供源）。
     */
    public static Optional<PcmBuffer> generate(ResourceLocation id, int sampleRate, long seed) {
        if (id == null || sampleRate <= 0) {
            return Optional.empty();
        }
        String normalized = normalizePath(id.path());
        String[] parts = normalized.isEmpty() ? new String[] {""} : normalized.split("/");
        long soundSeed = Dsp.mixSeed(seed, Dsp.hashString(id.toString()));
        PcmBuffer result = switch (parts[0]) {
            case "block" -> BlockSoundSynth.synthesize(parts, sampleRate, soundSeed);
            case "entity" -> synthesizeEntity(parts, sampleRate, soundSeed);
            case "ui" -> UiSynth.synthesize(SynthPaths.join(parts, 1), sampleRate, soundSeed);
            case "player" -> PlayerSynth.synthesize(SynthPaths.join(parts, 1), sampleRate, soundSeed);
            case "item" -> ItemSynth.synthesize(SynthPaths.join(parts, 1), sampleRate, soundSeed);
            case "combat" -> CombatSynth.synthesize(SynthPaths.join(parts, 1), sampleRate, soundSeed);
            case "weather" -> WeatherSynth.synthesize(SynthPaths.join(parts, 1), sampleRate, soundSeed);
            case "ambient" -> AmbientSynth.synthesize(parts, sampleRate, soundSeed);
            case "music" -> MusicSynth.synthesize(SynthPaths.join(parts, 1), sampleRate, soundSeed);
            case "music_disc" -> MusicSynth.synthesizeDisc(SynthPaths.join(parts, 1), sampleRate, soundSeed);
            case "event" -> EventSynth.synthesize(SynthPaths.join(parts, 1), sampleRate, soundSeed);
            case "enchant" -> CombatSynth.synthesize("thorns", sampleRate, soundSeed);
            case "particle" -> AmbientSynth.synthesize(new String[] {"ambient", "soul_escape"}, sampleRate, soundSeed);
            default -> null;
        };
        return result == null ? Optional.empty() : Optional.of(result);
    }

    /** 始终返回缓冲区：未知模组 ids 获得从 id 派生的确定性通用提示。 */
    public static PcmBuffer generateOrGeneric(ResourceLocation id, int sampleRate, long seed) {
        return generate(id, sampleRate, seed).orElseGet(() -> SynthFx.genericCue(id, sampleRate, seed));
    }

    private static PcmBuffer synthesizeEntity(String[] parts, int sampleRate, long seed) {
        String subject = SynthPaths.part(parts, 1, "generic");
        String family = parts.length > 2 ? SynthPaths.join(parts, 2) : "ambient";
        if (subject.equals("player")) {
            return PlayerSynth.synthesize(family, sampleRate, seed);
        }
        return EntitySynth.synthesize(subject, family, sampleRate, seed);
    }

    private static String normalizePath(String path) {
        String lower = path.toLowerCase(Locale.ROOT).replace('.', '/');
        while (lower.startsWith("/")) {
            lower = lower.substring(1);
        }
        while (lower.endsWith("/")) {
            lower = lower.substring(0, lower.length() - 1);
        }
        return lower;
    }
}
