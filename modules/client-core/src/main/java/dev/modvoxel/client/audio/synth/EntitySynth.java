package dev.modvoxel.client.audio.synth;

import dev.modvoxel.api.sound.PcmBuffer;
import dev.modvoxel.client.audio.data.ArchetypeData;

/**
 * 确定性实体声音调度程序：标准化动作系列，解析 {@link SoundArchetype} 并导出每个主题的音调/共振峰变化，然后委托给 {@link EntityCreatureSynth}（生物风格/运动）、{@link EntityVoiceSynth}（共振峰声部）和 {@link EntityObjectSynth}（射弹、车辆、交互和爆炸）。
 * 动作家族标准化与对象路由来自核心音频资源。
 */
final class EntitySynth {

    private EntitySynth() {
    }

    static PcmBuffer synthesize(String subject, String family, int sampleRate, long seed) {
        ArchetypeData data = ArchetypeData.get();
        String fam = normalizeFamily(family, data);
        SoundArchetype archetype = SoundArchetype.classify(subject);
        long hash = Dsp.mixSeed(seed, Dsp.hashString(subject));
        Dsp.SplitMix64 rng = new Dsp.SplitMix64(hash);
        double subjectPitch = 0.86 + ((hash >>> 40) & 0xFF) / 255.0 * 0.28;
        double subjectFormant = 0.88 + ((hash >>> 24) & 0xFF) / 255.0 * 0.24;
        return switch (fam) {
            case "step", "jump" -> EntityCreatureSynth.movement(archetype, fam, sampleRate, rng, subjectPitch);
            case "explode" -> EntityObjectSynth.explosion(sampleRate, rng,
                    archetype == SoundArchetype.TNT ? 0.7 : 0.9);
            case "eat", "drink" -> EntityObjectSynth.consume(sampleRate, rng, fam.equals("drink"));
            case "swim", "splash" -> EntityObjectSynth.water(sampleRate, rng, fam.equals("swim"));
            case "equip" -> EntityObjectSynth.equip(sampleRate, rng);
            case "use" -> EntityObjectSynth.use(sampleRate, rng, archetype);
            default -> {
                ArchetypeData.ObjectHandler handler = data.objectHandler(archetype);
                if (handler == null) {
                    yield EntityCreatureSynth.creature(archetype, fam, sampleRate, rng, subjectPitch, subjectFormant);
                }
                yield switch (handler) {
                    case WHOOSH -> EntityObjectSynth.whoosh(sampleRate, rng, 0.24, 0.6);
                    case POTION_BREAK -> EntityObjectSynth.potionBreak(sampleRate, rng);
                    case THUNDER -> EntityObjectSynth.thunder(sampleRate, rng);
                    case WOOD_CLICK -> EntityObjectSynth.woodClick(sampleRate, rng);
                    case MINECART -> EntityObjectSynth.minecart(sampleRate, rng);
                    case WATER_SWIM -> EntityObjectSynth.water(sampleRate, rng, true);
                    case TNT -> EntityObjectSynth.tnt(sampleRate, rng);
                    case ITEM_CUE -> EntityObjectSynth.itemCue(sampleRate, rng);
                };
            }
        };
    }

    private static String normalizeFamily(String family, ArchetypeData data) {
        if (family == null || family.isBlank()) {
            return data.blankFamily();
        }
        String lower = family.toLowerCase(java.util.Locale.ROOT);
        for (ArchetypeData.FamilyRule rule : data.synthFamilyRules()) {
            for (String keyword : rule.matchAny()) {
                if (lower.contains(keyword)) {
                    return rule.family();
                }
            }
        }
        return data.defaultFamily();
    }
}
