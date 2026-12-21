package dev.modvoxel.client.audio.synth;

import java.util.Locale;

/**
 * 实体声音事件的合成原型（环境/伤害/死亡/攻击/脚步/吃/……）。实体事件名称通过 {@link SoundArchetypeClassifier}
 * 映射到原型；确切的实体主题贡献了确定性的音高/共振峰变化，因此每个实体听起来不同，同时保持连贯的生物特征。
 */
public enum SoundArchetype {
    HUMANOID_ZOMBIE,
    SKELETON,
    CREEPER,
    SPIDER,
    SLIME,
    MAGMA_CUBE,
    ENDERMAN,
    PIGLIN,
    VILLAGER,
    GOLEM,
    COW,
    MOOSHROOM,
    PIG,
    SHEEP,
    CHICKEN,
    CAT,
    WOLF,
    FOX,
    RABBIT,
    HORSE,
    LLAMA,
    CAMEL,
    BEE,
    PARROT,
    BAT,
    PHANTOM,
    FISH,
    DOLPHIN,
    SQUID,
    GUARDIAN,
    GHAST,
    BLAZE,
    WITHER,
    DRAGON,
    WARDEN,
    CREAKING,
    BREEZE,
    TURTLE,
    FROG,
    SNIFFER,
    ARMADILLO,
    ALLAY,
    VEX,
    PANDA,
    POLAR_BEAR,
    STRIDER,
    HOGLIN,
    NAUTILUS,
    SULFUR_CUBE,
    ITEM_FRAME,
    MINECART,
    BOAT,
    TNT,
    ARROW,
    THROWABLE,
    SPLASH_POTION,
    LIGHTNING,
    ITEM,
    GENERIC;

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static SoundArchetype classify(String subject) {
        return SoundArchetypeClassifier.classify(subject);
    }
}
