package dev.modvoxel.client.audio.synth;

import dev.modvoxel.api.ResourceLocation;

import java.util.Locale;

/**
 * 用于选择程序冲击/脚步/坠落/开放声音的语义方块材料。分类纯粹是关键字/属性驱动的；没有方块 id 或模组内容被硬编码。
 */
public enum MaterialKind {
    STONE,
    DEEPSLATE,
    TUFF,
    CALCITE,
    WOOD,
    OAK,
    BIRCH,
    SPRUCE,
    DARK_OAK,
    JUNGLE,
    ACACIA,
    CHERRY,
    BAMBOO,
    CRIMSON,
    WARPED,
    PALE_OAK,
    POPLAR,
    LEAVES,
    GRASS,
    SAND,
    GRAVEL,
    SNOW,
    ICE,
    GLASS,
    METAL,
    COPPER,
    WOOL,
    TERRACOTTA,
    CONCRETE,
    WATER,
    LAVA,
    PLANT,
    CROP,
    DOOR,
    TRAPDOOR,
    CHEST,
    BARREL,
    FURNACE,
    ANVIL,
    BREWING,
    ENCHANTING,
    PORTAL,
    COPPER_CHEST;

    /** 将关键字映射到材质；默认为 {@link #STONE}（或无类型液体的水）。 */
    public static MaterialKind classify(String path, boolean liquid) {
        return MaterialClassifier.classify(path, liquid);
    }

    public static MaterialKind parse(String value, MaterialKind fallback) {
        if (value == null || value.isBlank()) {
            return fallback;
        }
        try {
            return MaterialKind.valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException invalid) {
            return fallback;
        }
    }

    private final java.util.concurrent.ConcurrentHashMap<String, ResourceLocation> soundIds =
            new java.util.concurrent.ConcurrentHashMap<>();

    /** 此材质和动作的内置程序声音 ID（缓存：免分配命中）。 */
    public ResourceLocation soundId(String action) {
        ResourceLocation cached = soundIds.get(action);
        if (cached != null) {
            return cached;
        }
        ResourceLocation created = ResourceLocation.of(ResourceLocation.DEFAULT_NAMESPACE,
                "block/" + name().toLowerCase(Locale.ROOT) + "/" + action);
        ResourceLocation raced = soundIds.putIfAbsent(action, created);
        return raced != null ? raced : created;
    }

    /** 适用于主要行为为打开、关闭或使用的材料，区别于影响型材料。 */
    public boolean interactive() {
        return this == DOOR || this == TRAPDOOR || this == CHEST || this == BARREL || this == FURNACE
                || this == ANVIL || this == BREWING || this == ENCHANTING || this == PORTAL
                || this == COPPER_CHEST;
    }
}
