package dev.modvoxel.client.audio.synth;

import dev.modvoxel.api.sound.PcmBuffer;

import java.util.Locale;

/**
 * 确定性实体声音调度程序：标准化动作系列，解析 {@link SoundArchetype} 并导出每个主题的音调/共振峰变化，然后委托给 {@link EntityCreatureSynth}（生物风格/运动）、{@link EntityVoiceSynth}（共振峰声部）和 {@link EntityObjectSynth}（射弹、车辆、交互和爆炸）。
 */
final class EntitySynth {

    private EntitySynth() {
    }

    static PcmBuffer synthesize(String subject, String family, int sampleRate, long seed) {
        String fam = normalizeFamily(family);
        SoundArchetype archetype = SoundArchetype.classify(subject);
        long hash = Dsp.mixSeed(seed, Dsp.hashString(subject));
        Dsp.SplitMix64 rng = new Dsp.SplitMix64(hash);
        double subjectPitch = 0.86 + ((hash >>> 40) & 0xFF) / 255.0 * 0.28;
        double subjectFormant = 0.88 + ((hash >>> 24) & 0xFF) / 255.0 * 0.24;
        return switch (fam) {
            case "step", "jump" -> EntityCreatureSynth.movement(archetype, fam, sampleRate, rng, subjectPitch);
            case "explode" -> EntityObjectSynth.explosion(sampleRate, rng, archetype == SoundArchetype.TNT ? 0.7 : 0.9);
            case "eat", "drink" -> EntityObjectSynth.consume(sampleRate, rng, fam.equals("drink"));
            case "swim", "splash" -> EntityObjectSynth.water(sampleRate, rng, fam.equals("swim"));
            case "equip" -> EntityObjectSynth.equip(sampleRate, rng);
            case "use" -> EntityObjectSynth.use(sampleRate, rng, archetype);
            default -> switch (archetype) {
                case ARROW, THROWABLE -> EntityObjectSynth.whoosh(sampleRate, rng, 0.24, 0.6);
                case SPLASH_POTION -> EntityObjectSynth.potionBreak(sampleRate, rng);
                case LIGHTNING -> EntityObjectSynth.thunder(sampleRate, rng);
                case ITEM_FRAME -> EntityObjectSynth.woodClick(sampleRate, rng);
                case MINECART -> EntityObjectSynth.minecart(sampleRate, rng);
                case BOAT -> EntityObjectSynth.water(sampleRate, rng, true);
                case TNT -> EntityObjectSynth.tnt(sampleRate, rng);
                case ITEM -> EntityObjectSynth.itemCue(sampleRate, rng);
                default -> EntityCreatureSynth.creature(archetype, fam, sampleRate, rng, subjectPitch, subjectFormant);
            };
        };
    }

    private static String normalizeFamily(String family) {
        if (family == null || family.isBlank()) {
            return "ambient";
        }
        String lower = family.toLowerCase(Locale.ROOT);
        if (lower.contains("death")) {
            return "death";
        }
        if (lower.contains("hurt") || lower.contains("damage")) {
            return "hurt";
        }
        if (lower.contains("attack") || lower.contains("angry") || lower.contains("growl")
                || lower.contains("roar") || lower.contains("bite") || lower.contains("sting")
                || lower.contains("shoot") || lower.contains("throw") || lower.contains("hiss")
                || lower.contains("scream") || lower.contains("howl") || lower.contains("sonic")) {
            return "attack";
        }
        if (lower.contains("step") || lower.contains("gallop") || lower.contains("shamble")) {
            return "step";
        }
        if (lower.contains("jump") || lower.contains("land") || lower.contains("fall")
                || lower.contains("roll") || lower.contains("flap") || lower.contains("swoop")) {
            return "jump";
        }
        if (lower.contains("eat") || lower.contains("milk")) {
            return "eat";
        }
        if (lower.contains("drink")) {
            return "drink";
        }
        if (lower.contains("swim")) {
            return "swim";
        }
        if (lower.contains("splash") || lower.contains("flop")) {
            return "splash";
        }
        if (lower.contains("equip") || lower.contains("saddle") || lower.contains("shear")
                || lower.contains("harness") || lower.contains("swag")) {
            return "equip";
        }
        if (lower.contains("explode") || lower.contains("explosion") || lower.contains("primed")
                || lower.contains("fuse")) {
            return "explode";
        }
        if (lower.contains("open") || lower.contains("close") || lower.contains("break")
                || lower.contains("place") || lower.contains("use") || lower.contains("add_item")
                || lower.contains("remove_item") || lower.contains("rotate_item") || lower.contains("chest")) {
            return "use";
        }
        return "ambient";
    }
}
