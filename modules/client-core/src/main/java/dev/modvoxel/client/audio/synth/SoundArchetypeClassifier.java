package dev.modvoxel.client.audio.synth;

import java.util.Locale;

/**
 * 关键字分类器将实体主题 ID 映射到 {@link SoundArchetype}。从特定生物/物体家族到通用后备排序，在匹配之前去除婴儿/体型前缀。
 */
final class SoundArchetypeClassifier {

    private SoundArchetypeClassifier() {
    }

    static SoundArchetype classify(String subject) {
        if (subject == null || subject.isBlank()) {
            return SoundArchetype.GENERIC;
        }
        String key = subject.toLowerCase(Locale.ROOT);
        if (key.contains("baby_")) {
            key = key.substring(key.indexOf("baby_") + 5);
        }
        if (key.contains("zombie") || key.contains("husk") || key.contains("drowned") || key.contains("parched")
                || key.contains("zombified") || key.equals("hostile")) {
            return SoundArchetype.HUMANOID_ZOMBIE;
        }
        if (key.contains("skeleton") || key.contains("stray") || key.contains("bogged")) {
            return SoundArchetype.SKELETON;
        }
        if (key.contains("creeper")) {
            return SoundArchetype.CREEPER;
        }
        if (key.contains("magma_cube")) {
            return SoundArchetype.MAGMA_CUBE;
        }
        if (key.contains("slime")) {
            return SoundArchetype.SLIME;
        }
        if (key.contains("spider") || key.contains("silverfish") || key.contains("endermite")) {
            return SoundArchetype.SPIDER;
        }
        if (key.contains("enderman")) {
            return SoundArchetype.ENDERMAN;
        }
        if (key.contains("piglin") || key.contains("zoglin")) {
            return SoundArchetype.PIGLIN;
        }
        if (key.contains("hoglin")) {
            return SoundArchetype.HOGLIN;
        }
        if (key.contains("villager") || key.contains("trader") || key.contains("evoker")
                || key.contains("vindicator") || key.contains("illusioner") || key.contains("pillager")
                || key.contains("witch")) {
            return SoundArchetype.VILLAGER;
        }
        if (key.contains("golem")) {
            return SoundArchetype.GOLEM;
        }
        if (key.contains("mooshroom")) {
            return SoundArchetype.MOOSHROOM;
        }
        if (key.contains("cow")) {
            return SoundArchetype.COW;
        }
        if (key.contains("pig")) {
            return SoundArchetype.PIG;
        }
        if (key.contains("sheep") || key.contains("goat")) {
            return SoundArchetype.SHEEP;
        }
        if (key.contains("chicken")) {
            return SoundArchetype.CHICKEN;
        }
        if (key.contains("cat") || key.contains("ocelot")) {
            return SoundArchetype.CAT;
        }
        if (key.contains("wolf")) {
            return SoundArchetype.WOLF;
        }
        if (key.contains("fox")) {
            return SoundArchetype.FOX;
        }
        if (key.contains("rabbit")) {
            return SoundArchetype.RABBIT;
        }
        if (key.contains("horse") || key.contains("donkey") || key.contains("mule")) {
            return SoundArchetype.HORSE;
        }
        if (key.contains("llama")) {
            return SoundArchetype.LLAMA;
        }
        if (key.contains("camel")) {
            return SoundArchetype.CAMEL;
        }
        if (key.contains("bee")) {
            return SoundArchetype.BEE;
        }
        if (key.contains("parrot")) {
            return SoundArchetype.PARROT;
        }
        if (key.contains("bat")) {
            return SoundArchetype.BAT;
        }
        if (key.contains("phantom")) {
            return SoundArchetype.PHANTOM;
        }
        if (key.contains("dolphin")) {
            return SoundArchetype.DOLPHIN;
        }
        if (key.contains("squid")) {
            return SoundArchetype.SQUID;
        }
        if (key.contains("guardian")) {
            return SoundArchetype.GUARDIAN;
        }
        if (key.contains("fish") || key.contains("cod") || key.contains("salmon") || key.contains("tadpole")
                || key.contains("axolotl")) {
            return SoundArchetype.FISH;
        }
        if (key.contains("ghast")) {
            return SoundArchetype.GHAST;
        }
        if (key.contains("blaze")) {
            return SoundArchetype.BLAZE;
        }
        if (key.contains("wither_skeleton")) {
            return SoundArchetype.SKELETON;
        }
        if (key.contains("wither")) {
            return SoundArchetype.WITHER;
        }
        if (key.contains("dragon")) {
            return SoundArchetype.DRAGON;
        }
        if (key.contains("warden")) {
            return SoundArchetype.WARDEN;
        }
        if (key.contains("creaking")) {
            return SoundArchetype.CREAKING;
        }
        if (key.contains("breeze")) {
            return SoundArchetype.BREEZE;
        }
        if (key.contains("turtle")) {
            return SoundArchetype.TURTLE;
        }
        if (key.contains("frog")) {
            return SoundArchetype.FROG;
        }
        if (key.contains("sniffer")) {
            return SoundArchetype.SNIFFER;
        }
        if (key.contains("armadillo")) {
            return SoundArchetype.ARMADILLO;
        }
        if (key.contains("allay")) {
            return SoundArchetype.ALLAY;
        }
        if (key.contains("vex")) {
            return SoundArchetype.VEX;
        }
        if (key.contains("panda")) {
            return SoundArchetype.PANDA;
        }
        if (key.contains("polar_bear")) {
            return SoundArchetype.POLAR_BEAR;
        }
        if (key.contains("strider")) {
            return SoundArchetype.STRIDER;
        }
        if (key.contains("nautilus")) {
            return SoundArchetype.NAUTILUS;
        }
        if (key.contains("sulfur_cube")) {
            return SoundArchetype.SULFUR_CUBE;
        }
        if (key.contains("item_frame") || key.contains("painting")) {
            return SoundArchetype.ITEM_FRAME;
        }
        if (key.contains("minecart")) {
            return SoundArchetype.MINECART;
        }
        if (key.contains("boat") || key.contains("raft")) {
            return SoundArchetype.BOAT;
        }
        if (key.contains("tnt")) {
            return SoundArchetype.TNT;
        }
        if (key.contains("arrow") || key.contains("dart")) {
            return SoundArchetype.ARROW;
        }
        if (key.contains("splash_potion") || key.contains("lingering_potion")) {
            return SoundArchetype.SPLASH_POTION;
        }
        if (key.contains("snowball") || key.contains("egg") || key.contains("pearl")
                || key.contains("experience_bottle") || key.contains("firework") || key.contains("wind_charge")) {
            return SoundArchetype.THROWABLE;
        }
        if (key.contains("lightning")) {
            return SoundArchetype.LIGHTNING;
        }
        if (key.equals("item")) {
            return SoundArchetype.ITEM;
        }
        return SoundArchetype.GENERIC;
    }
}
