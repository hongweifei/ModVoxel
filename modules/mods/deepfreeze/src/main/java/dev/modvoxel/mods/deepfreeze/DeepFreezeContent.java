package dev.modvoxel.mods.deepfreeze;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Axis;
import dev.modvoxel.api.content.Biome;
import dev.modvoxel.api.content.BiomeSettings;
import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.BlockEntitySettings;
import dev.modvoxel.api.content.BlockEntityType;
import dev.modvoxel.api.content.BlockProperty;
import dev.modvoxel.api.content.BlockSettings;
import dev.modvoxel.api.content.EntityCategory;
import dev.modvoxel.api.content.EntitySettings;
import dev.modvoxel.api.content.EntityType;
import dev.modvoxel.api.content.Item;
import dev.modvoxel.api.content.ItemIngredient;
import dev.modvoxel.api.content.ItemSettings;
import dev.modvoxel.api.content.LootTable;
import dev.modvoxel.api.content.MobEffect;
import dev.modvoxel.api.content.Particle;
import dev.modvoxel.api.content.MobEffectSettings;
import dev.modvoxel.api.content.Recipe;
import dev.modvoxel.api.content.ShapedRecipe;
import dev.modvoxel.api.content.ShapelessRecipe;
import dev.modvoxel.api.content.StonecuttingRecipe;
import dev.modvoxel.api.content.TagIngredient;
import dev.modvoxel.api.content.ToolClass;
import dev.modvoxel.api.math.Direction;
import dev.modvoxel.api.mod.ModContext;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.api.registry.RegistryKey;
import dev.modvoxel.api.registry.RegistryType;
import dev.modvoxel.api.registry.TagKey;
import dev.modvoxel.mods.kit.BaseBlockShapes;
import dev.modvoxel.mods.kit.ContentIds;

import java.util.List;
import java.util.Map;

/**
 * 在 {@code modvoxel.deepfreeze} 下注册原始的 Deep Freeze 主题内容集：脆冰，冰晶体，冰柱，包装冰砖，雪砖，方解石系列，凿刻灵魂页岩，冰球/疾风盘/冻伤生成蛋物品，{@code frostbite}实体类型，{@code freezing} 状态效果，冷表面生物群系和 {@code ice_caves}生物群系。
 *
 * <p>支持配方和世界生成所需的方块（方解石、包装冰、雪方块、灵魂页岩、冰川矿石）以及点唱机/光盘箱容器也在这里注册。所有定义均为通过公开 API 独家注册的原始数据。</p>
 */
public final class DeepFreezeContent {

    /** 板状属性值。 */
    public enum SlabType {
        BOTTOM,
        TOP,
        DOUBLE
    }

    /** 冰柱链的一段，从受支撑的底座到自由尖端。 */
    public enum IciclePart {
        BASE,
        MIDDLE,
        TIP
    }

    /** 注册表数据驱动点唱机歌曲定义类型。 */
    public static final RegistryType<JukeboxSong> JUKEBOX_SONG =
            RegistryType.of(ContentIds.DEEP_FREEZE, "jukebox_song");

    /** 硫立方体原型数据记录的注册表类型。 */
    public static final RegistryType<SulfurCubeArchetype> SULFUR_CUBE_ARCHETYPE =
            RegistryType.of(ContentIds.DEEP_FREEZE, "sulfur_cube_archetype");

    /** 冰冻药水数据条目注册表类型。 */
    public static final RegistryType<PotionEntry> POTION_ENTRY =
            RegistryType.of(ContentIds.DEEP_FREEZE, "potion");

    /** 进度条目数据注册表类型。 */
    public static final RegistryType<ProgressEntry> PROGRESS_ENTRY =
            RegistryType.of(ContentIds.DEEP_FREEZE, "progress");

    public static final TagKey<Block> TAG_ICE = TagKey.of(Registries.BLOCK, ContentIds.NAMESPACE, "ice");
    public static final TagKey<Block> TAG_FACE_OCCLUDING_ICE_BLOCKS =
            TagKey.of(Registries.BLOCK, ContentIds.NAMESPACE, "face_occluding_ice_blocks");
    public static final TagKey<Block> TAG_MELTS_ICICLE_ABOVE =
            TagKey.of(Registries.BLOCK, ContentIds.NAMESPACE, "melts_icicle_above");
    public static final TagKey<Block> TAG_JUKEBOX_CONTAINERS =
            TagKey.of(Registries.BLOCK, ContentIds.NAMESPACE, "jukebox_containers");
    public static final TagKey<Block> TAG_TRIGGERS_AMBIENT_ICE_CRYSTAL_SOUNDS =
            TagKey.of(Registries.BLOCK, ContentIds.NAMESPACE, "triggers_ambient_ice_crystal_sounds");
    public static final TagKey<Block> TAG_ICE_CAVE_ORE_REPLACEABLES =
            TagKey.of(Registries.BLOCK, ContentIds.NAMESPACE, "ice_cave_ore_replaceables");
    public static final TagKey<Item> TAG_MUSIC_DISCS =
            TagKey.of(Registries.ITEM, ContentIds.NAMESPACE, "music_discs");
    public static final TagKey<Item> TAG_SULFUR_CUBE_ARCHETYPE_COLD =
            TagKey.of(Registries.ITEM, ContentIds.NAMESPACE, "sulfur_cube_archetype/cold");
    public static final TagKey<EntityType> TAG_DOES_NOT_BREAK_BRITTLE_ICE =
            TagKey.of(Registries.ENTITY_TYPE, ContentIds.NAMESPACE, "does_not_break_brittle_ice");
    public static final TagKey<EntityType> TAG_FREEZE_IMMUNE =
            TagKey.of(Registries.ENTITY_TYPE, ContentIds.NAMESPACE, "immune_to_freezing");
    public static final TagKey<EntityType> TAG_FREEZE_VULNERABLE =
            TagKey.of(Registries.ENTITY_TYPE, ContentIds.NAMESPACE, "vulnerable_to_freezing");

    public static final ResourceLocation FREEZING_SHAKING_FLAG =
            ContentIds.FREEZING_SHAKING_FLAG;

    // 方块

    public final RegistryKey<Block> ice = RegistryKey.of(Registries.BLOCK, id("ice"));
    public final RegistryKey<Block> blueIce = RegistryKey.of(Registries.BLOCK, id("blue_ice"));
    public final RegistryKey<Block> frostedIce = RegistryKey.of(Registries.BLOCK, id("frosted_ice"));
    public final RegistryKey<Block> calcite = RegistryKey.of(Registries.BLOCK, id("calcite"));
    public final RegistryKey<Block> packedIce = RegistryKey.of(Registries.BLOCK, id("packed_ice"));
    public final RegistryKey<Block> snowBlock = RegistryKey.of(Registries.BLOCK, id("snow_block"));
    public final RegistryKey<Block> soulshale = RegistryKey.of(Registries.BLOCK, id("soulshale"));
    public final RegistryKey<Block> glacialOre = RegistryKey.of(Registries.BLOCK, id("glacial_ore"));
    public final RegistryKey<Block> brittleIce = RegistryKey.of(Registries.BLOCK, id("brittle_ice"));
    public final RegistryKey<Block> iceCrystal = RegistryKey.of(Registries.BLOCK, id("ice_crystal"));
    public final RegistryKey<Block> icicle = RegistryKey.of(Registries.BLOCK, id("icicle"));
    public final RegistryKey<Block> packedIceBricks = RegistryKey.of(Registries.BLOCK, id("packed_ice_bricks"));
    public final RegistryKey<Block> packedIceBrickSlab = RegistryKey.of(Registries.BLOCK, id("packed_ice_brick_slab"));
    public final RegistryKey<Block> packedIceBrickStairs = RegistryKey.of(Registries.BLOCK, id("packed_ice_brick_stairs"));
    public final RegistryKey<Block> packedIceBrickWall = RegistryKey.of(Registries.BLOCK, id("packed_ice_brick_wall"));
    public final RegistryKey<Block> chiseledPackedIce = RegistryKey.of(Registries.BLOCK, id("chiseled_packed_ice"));
    public final RegistryKey<Block> snowBricks = RegistryKey.of(Registries.BLOCK, id("snow_bricks"));
    public final RegistryKey<Block> snowBrickSlab = RegistryKey.of(Registries.BLOCK, id("snow_brick_slab"));
    public final RegistryKey<Block> snowBrickStairs = RegistryKey.of(Registries.BLOCK, id("snow_brick_stairs"));
    public final RegistryKey<Block> snowBrickWall = RegistryKey.of(Registries.BLOCK, id("snow_brick_wall"));
    public final RegistryKey<Block> calcitePillar = RegistryKey.of(Registries.BLOCK, id("calcite_pillar"));
    public final RegistryKey<Block> calciteSlab = RegistryKey.of(Registries.BLOCK, id("calcite_slab"));
    public final RegistryKey<Block> calciteStairs = RegistryKey.of(Registries.BLOCK, id("calcite_stairs"));
    public final RegistryKey<Block> calciteWall = RegistryKey.of(Registries.BLOCK, id("calcite_wall"));
    public final RegistryKey<Block> polishedCalcite = RegistryKey.of(Registries.BLOCK, id("polished_calcite"));
    public final RegistryKey<Block> polishedCalciteSlab = RegistryKey.of(Registries.BLOCK, id("polished_calcite_slab"));
    public final RegistryKey<Block> polishedCalciteStairs = RegistryKey.of(Registries.BLOCK, id("polished_calcite_stairs"));
    public final RegistryKey<Block> polishedCalciteWall = RegistryKey.of(Registries.BLOCK, id("polished_calcite_wall"));
    public final RegistryKey<Block> polishedCalciteBricks = RegistryKey.of(Registries.BLOCK, id("polished_calcite_bricks"));
    public final RegistryKey<Block> polishedCalciteBrickSlab = RegistryKey.of(Registries.BLOCK, id("polished_calcite_brick_slab"));
    public final RegistryKey<Block> polishedCalciteBrickStairs = RegistryKey.of(Registries.BLOCK, id("polished_calcite_brick_stairs"));
    public final RegistryKey<Block> polishedCalciteBrickWall = RegistryKey.of(Registries.BLOCK, id("polished_calcite_brick_wall"));
    public final RegistryKey<Block> chiseledSoulshale = RegistryKey.of(Registries.BLOCK, id("chiseled_soulshale"));
    public final RegistryKey<Block> jukebox = RegistryKey.of(Registries.BLOCK, id("jukebox"));
    public final RegistryKey<Block> discChest = RegistryKey.of(Registries.BLOCK, id("disc_chest"));

    // 物品

    public final RegistryKey<Item> iceBall = RegistryKey.of(Registries.ITEM, id("ice_ball"));
    public final RegistryKey<Item> musicDiscFlurry = RegistryKey.of(Registries.ITEM, id("music_disc_flurry"));
    public final RegistryKey<Item> frostbiteSpawnEgg = RegistryKey.of(Registries.ITEM, id("frostbite_spawn_egg"));

    // 实体类型、效果、方块实体类型

    public final RegistryKey<EntityType> frostbite = RegistryKey.of(Registries.ENTITY_TYPE, id("frostbite"));
    public final RegistryKey<EntityType> iceBallEntity = RegistryKey.of(Registries.ENTITY_TYPE, id("ice_ball"));
    public final RegistryKey<MobEffect> freezing = RegistryKey.of(Registries.MOB_EFFECT, id("freezing"));
    public final RegistryKey<BlockEntityType> jukeboxBlockEntity = RegistryKey.of(Registries.BLOCK_ENTITY_TYPE, id("jukebox"));
    public final RegistryKey<BlockEntityType> discChestBlockEntity = RegistryKey.of(Registries.BLOCK_ENTITY_TYPE, id("disc_chest"));

    // 生物群系

    public final RegistryKey<Biome> coldPeaks = RegistryKey.of(Registries.BIOME, id("cold_peaks"));
    public final RegistryKey<Biome> iceCaves = RegistryKey.of(Registries.BIOME, id("ice_caves"));

    // 数据记录

    public final RegistryKey<JukeboxSong> flurrySong = RegistryKey.of(JUKEBOX_SONG, id("flurry"));
    public final RegistryKey<SulfurCubeArchetype> coldArchetype = RegistryKey.of(SULFUR_CUBE_ARCHETYPE, id("cold"));
    public final RegistryKey<Particle> freezingParticle = RegistryKey.of(Registries.PARTICLE, id("freezing"));

    public DeepFreezeContent() {
    }

    static DeepFreezeContent register(ModContext context) {
        return new DeepFreezeRegistrar(context).registerAll();
    }

    private static ResourceLocation id(String path) {
        return ContentIds.id(ContentIds.DEEP_FREEZE, path);
    }
}
