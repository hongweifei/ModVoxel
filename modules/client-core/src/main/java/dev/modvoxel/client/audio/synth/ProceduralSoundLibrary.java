package dev.modvoxel.client.audio.synth;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.sound.PcmBuffer;
import dev.modvoxel.client.audio.SoundIds;
import dev.modvoxel.client.audio.data.CatalogData;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * 原始运行时程序合成的公共立面。按声音系列将 id 和调度标准化为内聚包专用合成器：{@link BlockSoundSynth}/{@link MaterialSynth}（材质）、{@link EntitySynth}
 * （实体）、{@link UiSynth}、{@link PlayerSynth}、{@link ItemSynth}、{@link CombatSynth}、{@link WeatherSynth}、{@link AmbientSynth}、{@link MusicSynth} 和 {@link EventSynth}；共享纹理住在 {@link SynthFx}。不使用 Mojang 资源。
 *
 * <p>对于给定的 id、采样率和种子，输出是确定的；未知的模组 ids 获得确定性的通用提示。合成仅在音频或预热线程上运行。</p>
 */
public final class ProceduralSoundLibrary {

    private ProceduralSoundLibrary() {
    }

    /** 程序合成器涵盖的所有内置 ID（用于自测试）。 */
    public static List<ResourceLocation> builtinIds() {
        CatalogData.ProceduralCatalog catalog = CatalogData.get().procedural();
        List<ResourceLocation> ids = new ArrayList<>();
        for (MaterialKind material : MaterialKind.values()) {
            for (String action : catalog.materialActions()) {
                ids.add(material.soundId(action));
            }
            if (material.interactive() || material == MaterialKind.WATER || material == MaterialKind.LAVA) {
                for (String action : catalog.interactiveActions()) {
                    ids.add(material.soundId(action));
                }
            }
        }
        ids.addAll(catalog.ui());
        ids.addAll(catalog.player());
        ids.addAll(catalog.item());
        ids.addAll(catalog.combat());
        ids.addAll(catalog.weather());
        ids.addAll(catalog.ambient());
        ids.addAll(catalog.music());
        ids.addAll(catalog.events());
        // 代表性的实体原型变体（支持所有实体/<subject>/<family> id）。
        for (SoundArchetype archetype : catalog.representativeArchetypes()) {
            for (String family : catalog.archetypeFamilies()) {
                ids.add(SoundIds.entity(archetype, family));
            }
        }
        ids.addAll(catalog.blockExtras());
        return List.copyOf(ids);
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
        CatalogData.ProceduralCatalog catalog = CatalogData.get().procedural();
        CatalogData.SynthRoute route = catalog.prefixRoutes().get(parts[0]);
        if (route == null) {
            return Optional.empty();
        }
        PcmBuffer result = switch (route) {
            case BLOCK -> BlockSoundSynth.synthesize(parts, sampleRate, soundSeed);
            case ENTITY -> synthesizeEntity(parts, sampleRate, soundSeed, catalog.entityDefaults());
            case UI -> UiSynth.synthesize(SynthPaths.join(parts, 1), sampleRate, soundSeed);
            case PLAYER -> PlayerSynth.synthesize(SynthPaths.join(parts, 1), sampleRate, soundSeed);
            case ITEM -> ItemSynth.synthesize(SynthPaths.join(parts, 1), sampleRate, soundSeed);
            case COMBAT -> CombatSynth.synthesize(SynthPaths.join(parts, 1), sampleRate, soundSeed);
            case WEATHER -> WeatherSynth.synthesize(SynthPaths.join(parts, 1), sampleRate, soundSeed);
            case AMBIENT -> AmbientSynth.synthesize(parts, sampleRate, soundSeed);
            case MUSIC -> MusicSynth.synthesize(SynthPaths.join(parts, 1), sampleRate, soundSeed);
            case MUSIC_DISC -> MusicSynth.synthesizeDisc(SynthPaths.join(parts, 1), sampleRate, soundSeed);
            case EVENT -> EventSynth.synthesize(SynthPaths.join(parts, 1), sampleRate, soundSeed);
            case FIXED -> synthesizeFixed(catalog.fixedRoutes().get(parts[0]), sampleRate, soundSeed);
        };
        return Optional.of(result);
    }

    /** 始终返回缓冲区：未知模组 ids 获得从 id 派生的确定性通用提示。 */
    public static PcmBuffer generateOrGeneric(ResourceLocation id, int sampleRate, long seed) {
        return generate(id, sampleRate, seed).orElseGet(() -> SynthFx.genericCue(id, sampleRate, seed));
    }

    private static PcmBuffer synthesizeEntity(String[] parts, int sampleRate, long seed,
            CatalogData.EntityDefaults defaults) {
        String subject = SynthPaths.part(parts, 1, defaults.defaultSubject());
        String family = parts.length > 2 ? SynthPaths.join(parts, 2) : defaults.defaultFamily();
        if (subject.equals(defaults.playerSubject())) {
            return PlayerSynth.synthesize(family, sampleRate, seed);
        }
        return EntitySynth.synthesize(subject, family, sampleRate, seed);
    }

    private static PcmBuffer synthesizeFixed(CatalogData.FixedRoute fixed, int sampleRate, long seed) {
        if (fixed == null) {
            throw new IllegalStateException("Missing fixed synth route");
        }
        return switch (fixed.family()) {
            case "combat" -> CombatSynth.synthesize(fixed.parts().get(0), sampleRate, seed);
            case "ambient" -> AmbientSynth.synthesize(fixed.parts().toArray(String[]::new), sampleRate, seed);
            default -> throw new IllegalStateException("Unknown fixed synth family: " + fixed.family());
        };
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
