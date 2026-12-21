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
import dev.modvoxel.api.registry.RegistryKey;
import dev.modvoxel.api.registry.TagKey;
import dev.modvoxel.mods.kit.BaseBlockShapes;
import dev.modvoxel.mods.kit.ContentIds;
import dev.modvoxel.mods.kit.ContentRecipes;
import dev.modvoxel.mods.kit.ContentRegistrations;

import java.util.List;
import java.util.Map;

import static dev.modvoxel.mods.deepfreeze.DeepFreezeContent.*;

/** 直接注册表填充 Deep Freeze 内容密钥。 */
final class DeepFreezeRegistrar {

    private final ModContext context;
    private final DeepFreezeContent content = new DeepFreezeContent();

    private static ResourceLocation id(String path) {
        return ContentIds.id(ContentIds.DEEP_FREEZE, path);
    }

    DeepFreezeRegistrar(ModContext context) {
        this.context = context;
    }

    DeepFreezeContent registerAll() {
        RegistryKey<BlockEntityType> jukeboxBe = registerBlockEntityType("jukebox",
                new BlockEntitySettings(true, 1));
        RegistryKey<BlockEntityType> discChestBe = registerBlockEntityType("disc_chest",
                new BlockEntitySettings(false, 27));

        // 支持方块。
        RegistryKey<Block> calciteKey = registerBlock("calcite", BlockSettings.builder()
                .hardness(0.75f).requiredTool(ToolClass.PICKAXE).lootTable(id("blocks/calcite")).build());
        RegistryKey<Block> packedIceKey = registerBlock("packed_ice", BlockSettings.builder()
                .hardness(0.75f).requiredTool(ToolClass.PICKAXE).lootTable(id("blocks/packed_ice")).build());
        RegistryKey<Block> snowBlockKey = registerBlock("snow_block", BlockSettings.builder()
                .hardness(0.2f).requiredTool(ToolClass.SHOVEL).lootTable(id("blocks/snow_block")).build());
        RegistryKey<Block> soulshaleKey = registerBlock("soulshale", BlockSettings.builder()
                .hardness(2.0f).requiredTool(ToolClass.PICKAXE).lootTable(id("blocks/soulshale")).build());
        RegistryKey<Block> glacialOreKey = registerBlock("glacial_ore", BlockSettings.builder()
                .hardness(3.0f).requiredTool(ToolClass.PICKAXE).lootTable(id("blocks/glacial_ore")).build());

        // 深度冷冻方块。
        RegistryKey<Block> brittleIceKey = registerBlock("brittle_ice", BlockSettings.builder()
                .hardness(0.5f)
                .property(BlockProperty.integer("crack", 0, 3, 0))
                .lootTable(id("blocks/brittle_ice"))
                .build());
        RegistryKey<Block> iceCrystalKey = registerBlock("ice_crystal", BlockSettings.builder()
                .hardness(0.5f).fullCube(false).opaque(false).lightEmission(4)
                .property(BlockProperty.enumOf("facing", Direction.class, Direction.UP))
                .lootTable(id("blocks/ice_crystal"))
                .collisionShape(BaseBlockShapes::crystal).outlineShape(BaseBlockShapes::crystal)
                .build());
        RegistryKey<Block> icicleKey = registerBlock("icicle", BlockSettings.builder()
                .hardness(0.8f).fullCube(false).opaque(false)
                .property(BlockProperty.enumOf("part", IciclePart.class, IciclePart.BASE))
                .property(BlockProperty.enumOf("facing", Direction.class, Direction.DOWN))
                .lootTable(id("blocks/icicle"))
                .collisionShape(BaseBlockShapes::icicle).outlineShape(BaseBlockShapes::icicle)
                .build());
        RegistryKey<Block> packedIceBricksKey = registerBlock("packed_ice_bricks", BlockSettings.builder()
                .hardness(1.5f).requiredTool(ToolClass.PICKAXE)
                .lootTable(id("blocks/packed_ice_bricks")).build());
        RegistryKey<Block> packedIceBrickSlabKey = registerBlock("packed_ice_brick_slab",
                slabSettings("blocks/packed_ice_brick_slab", 1.5f, ToolClass.PICKAXE));
        RegistryKey<Block> packedIceBrickStairsKey = registerBlock("packed_ice_brick_stairs",
                stairsSettings("blocks/packed_ice_brick_stairs", 1.5f, ToolClass.PICKAXE));
        RegistryKey<Block> packedIceBrickWallKey = registerBlock("packed_ice_brick_wall",
                wallSettings("blocks/packed_ice_brick_wall", 1.5f, ToolClass.PICKAXE));
        RegistryKey<Block> chiseledPackedIceKey = registerBlock("chiseled_packed_ice", BlockSettings.builder()
                .hardness(1.5f).requiredTool(ToolClass.PICKAXE)
                .lootTable(id("blocks/chiseled_packed_ice")).build());
        RegistryKey<Block> snowBricksKey = registerBlock("snow_bricks", BlockSettings.builder()
                .hardness(0.6f).requiredTool(ToolClass.SHOVEL)
                .lootTable(id("blocks/snow_bricks")).build());
        RegistryKey<Block> snowBrickSlabKey = registerBlock("snow_brick_slab",
                slabSettings("blocks/snow_brick_slab", 0.6f, ToolClass.SHOVEL));
        RegistryKey<Block> snowBrickStairsKey = registerBlock("snow_brick_stairs",
                stairsSettings("blocks/snow_brick_stairs", 0.6f, ToolClass.SHOVEL));
        RegistryKey<Block> snowBrickWallKey = registerBlock("snow_brick_wall",
                wallSettings("blocks/snow_brick_wall", 0.6f, ToolClass.SHOVEL));
        RegistryKey<Block> calcitePillarKey = registerBlock("calcite_pillar", BlockSettings.builder()
                .hardness(0.75f).requiredTool(ToolClass.PICKAXE)
                .property(BlockProperty.enumOf("axis", Axis.class, Axis.Y))
                .lootTable(id("blocks/calcite_pillar")).build());
        RegistryKey<Block> calciteSlabKey = registerBlock("calcite_slab",
                slabSettings("blocks/calcite_slab", 0.75f, ToolClass.PICKAXE));
        RegistryKey<Block> calciteStairsKey = registerBlock("calcite_stairs",
                stairsSettings("blocks/calcite_stairs", 0.75f, ToolClass.PICKAXE));
        RegistryKey<Block> calciteWallKey = registerBlock("calcite_wall",
                wallSettings("blocks/calcite_wall", 0.75f, ToolClass.PICKAXE));
        RegistryKey<Block> polishedCalciteKey = registerBlock("polished_calcite", BlockSettings.builder()
                .hardness(0.75f).requiredTool(ToolClass.PICKAXE)
                .lootTable(id("blocks/polished_calcite")).build());
        RegistryKey<Block> polishedCalciteSlabKey = registerBlock("polished_calcite_slab",
                slabSettings("blocks/polished_calcite_slab", 0.75f, ToolClass.PICKAXE));
        RegistryKey<Block> polishedCalciteStairsKey = registerBlock("polished_calcite_stairs",
                stairsSettings("blocks/polished_calcite_stairs", 0.75f, ToolClass.PICKAXE));
        RegistryKey<Block> polishedCalciteWallKey = registerBlock("polished_calcite_wall",
                wallSettings("blocks/polished_calcite_wall", 0.75f, ToolClass.PICKAXE));
        RegistryKey<Block> polishedCalciteBricksKey = registerBlock("polished_calcite_bricks",
                BlockSettings.builder().hardness(0.75f).requiredTool(ToolClass.PICKAXE)
                        .lootTable(id("blocks/polished_calcite_bricks")).build());
        RegistryKey<Block> polishedCalciteBrickSlabKey = registerBlock("polished_calcite_brick_slab",
                slabSettings("blocks/polished_calcite_brick_slab", 0.75f, ToolClass.PICKAXE));
        RegistryKey<Block> polishedCalciteBrickStairsKey = registerBlock("polished_calcite_brick_stairs",
                stairsSettings("blocks/polished_calcite_brick_stairs", 0.75f, ToolClass.PICKAXE));
        RegistryKey<Block> polishedCalciteBrickWallKey = registerBlock("polished_calcite_brick_wall",
                wallSettings("blocks/polished_calcite_brick_wall", 0.75f, ToolClass.PICKAXE));
        RegistryKey<Block> chiseledSoulshaleKey = registerBlock("chiseled_soulshale", BlockSettings.builder()
                .hardness(2.0f).requiredTool(ToolClass.PICKAXE)
                .lootTable(id("blocks/chiseled_soulshale")).build());
        RegistryKey<Block> jukeboxKey = registerBlock("jukebox", BlockSettings.builder()
                .hardness(2.0f).requiredTool(ToolClass.PICKAXE)
                .blockEntityType(jukeboxBe.location())
                .lootTable(id("blocks/jukebox")).build());
        RegistryKey<Block> discChestKey = registerBlock("disc_chest", BlockSettings.builder()
                .hardness(2.5f).lootTable(id("blocks/disc_chest"))
                .blockEntityType(discChestBe.location())
                .collisionShape(BaseBlockShapes::chest).outlineShape(BaseBlockShapes::chest).build());

        // 方块物品。
        RegistryKey<Item> calciteItem = registerBlockItem("calcite", calciteKey);
        RegistryKey<Item> packedIceItem = registerBlockItem("packed_ice", packedIceKey);
        RegistryKey<Item> snowBlockItem = registerBlockItem("snow_block", snowBlockKey);
        RegistryKey<Item> soulshaleItem = registerBlockItem("soulshale", soulshaleKey);
        registerBlockItem("glacial_ore", glacialOreKey);
        registerBlockItem("brittle_ice", brittleIceKey);
        registerBlockItem("ice_crystal", iceCrystalKey);
        registerBlockItem("icicle", icicleKey);
        RegistryKey<Item> packedIceBricksItem = registerBlockItem("packed_ice_bricks", packedIceBricksKey);
        RegistryKey<Item> packedIceBrickSlabItem = registerBlockItem("packed_ice_brick_slab", packedIceBrickSlabKey);
        RegistryKey<Item> packedIceBrickStairsItem =
                registerBlockItem("packed_ice_brick_stairs", packedIceBrickStairsKey);
        RegistryKey<Item> packedIceBrickWallItem = registerBlockItem("packed_ice_brick_wall", packedIceBrickWallKey);
        RegistryKey<Item> chiseledPackedIceItem = registerBlockItem("chiseled_packed_ice", chiseledPackedIceKey);
        RegistryKey<Item> snowBricksItem = registerBlockItem("snow_bricks", snowBricksKey);
        RegistryKey<Item> snowBrickSlabItem = registerBlockItem("snow_brick_slab", snowBrickSlabKey);
        RegistryKey<Item> snowBrickStairsItem = registerBlockItem("snow_brick_stairs", snowBrickStairsKey);
        RegistryKey<Item> snowBrickWallItem = registerBlockItem("snow_brick_wall", snowBrickWallKey);
        RegistryKey<Item> calcitePillarItem = registerBlockItem("calcite_pillar", calcitePillarKey);
        RegistryKey<Item> calciteSlabItem = registerBlockItem("calcite_slab", calciteSlabKey);
        RegistryKey<Item> calciteStairsItem = registerBlockItem("calcite_stairs", calciteStairsKey);
        RegistryKey<Item> calciteWallItem = registerBlockItem("calcite_wall", calciteWallKey);
        RegistryKey<Item> polishedCalciteItem = registerBlockItem("polished_calcite", polishedCalciteKey);
        RegistryKey<Item> polishedCalciteSlabItem =
                registerBlockItem("polished_calcite_slab", polishedCalciteSlabKey);
        RegistryKey<Item> polishedCalciteStairsItem =
                registerBlockItem("polished_calcite_stairs", polishedCalciteStairsKey);
        RegistryKey<Item> polishedCalciteWallItem =
                registerBlockItem("polished_calcite_wall", polishedCalciteWallKey);
        RegistryKey<Item> polishedCalciteBricksItem =
                registerBlockItem("polished_calcite_bricks", polishedCalciteBricksKey);
        RegistryKey<Item> polishedCalciteBrickSlabItem =
                registerBlockItem("polished_calcite_brick_slab", polishedCalciteBrickSlabKey);
        RegistryKey<Item> polishedCalciteBrickStairsItem =
                registerBlockItem("polished_calcite_brick_stairs", polishedCalciteBrickStairsKey);
        RegistryKey<Item> polishedCalciteBrickWallItem =
                registerBlockItem("polished_calcite_brick_wall", polishedCalciteBrickWallKey);
        registerBlockItem("chiseled_soulshale", chiseledSoulshaleKey);
        registerBlockItem("jukebox", jukeboxKey);
        registerBlockItem("disc_chest", discChestKey);

        // 特别物品。
        RegistryKey<Item> iceBallKey = registerItem("ice_ball",
                ItemSettings.builder().maxStackSize(16).build());
        RegistryKey<Item> musicDiscFlurryKey = registerItem("music_disc_flurry",
                ItemSettings.builder().maxStackSize(1).build());
        RegistryKey<Item> spawnEggKey = registerItem("frostbite_spawn_egg",
                ItemSettings.builder().spawnEntity(id("frostbite")).build());
        RegistryKey<Item> rottenFleshKey = registerItem("rotten_flesh",
                ItemSettings.builder().build());

        // 每个新的方块都有战利品表。
        registerLootTable("blocks/calcite", "calcite", 1);
        registerLootTable("blocks/packed_ice", "packed_ice", 1);
        registerLootTable("blocks/snow_block", "snow_block", 1);
        registerLootTable("blocks/soulshale", "soulshale", 1);
        registerLootTable("blocks/glacial_ore", "glacial_ore", 1);
        // 脆性冰要求目标设计中有丝触感；目前还没有丝触工具模型。
        context.registries().register(Registries.LOOT_TABLE, id("blocks/brittle_ice"),
                new LootTable(List.of()));
        registerLootTable("blocks/ice_crystal", "ice_crystal", 1);
        registerLootTable("blocks/icicle", "icicle", 1);
        registerLootTable("blocks/packed_ice_bricks", "packed_ice_bricks", 1);
        registerLootTable("blocks/packed_ice_brick_slab", "packed_ice_brick_slab", 1);
        registerLootTable("blocks/packed_ice_brick_stairs", "packed_ice_brick_stairs", 1);
        registerLootTable("blocks/packed_ice_brick_wall", "packed_ice_brick_wall", 1);
        registerLootTable("blocks/chiseled_packed_ice", "chiseled_packed_ice", 1);
        registerLootTable("blocks/snow_bricks", "snow_bricks", 1);
        registerLootTable("blocks/snow_brick_slab", "snow_brick_slab", 1);
        registerLootTable("blocks/snow_brick_stairs", "snow_brick_stairs", 1);
        registerLootTable("blocks/snow_brick_wall", "snow_brick_wall", 1);
        registerLootTable("blocks/calcite_pillar", "calcite_pillar", 1);
        registerLootTable("blocks/calcite_slab", "calcite_slab", 1);
        registerLootTable("blocks/calcite_stairs", "calcite_stairs", 1);
        registerLootTable("blocks/calcite_wall", "calcite_wall", 1);
        registerLootTable("blocks/polished_calcite", "polished_calcite", 1);
        registerLootTable("blocks/polished_calcite_slab", "polished_calcite_slab", 1);
        registerLootTable("blocks/polished_calcite_stairs", "polished_calcite_stairs", 1);
        registerLootTable("blocks/polished_calcite_wall", "polished_calcite_wall", 1);
        registerLootTable("blocks/polished_calcite_bricks", "polished_calcite_bricks", 1);
        registerLootTable("blocks/polished_calcite_brick_slab", "polished_calcite_brick_slab", 1);
        registerLootTable("blocks/polished_calcite_brick_stairs", "polished_calcite_brick_stairs", 1);
        registerLootTable("blocks/polished_calcite_brick_wall", "polished_calcite_brick_wall", 1);
        registerLootTable("blocks/chiseled_soulshale", "chiseled_soulshale", 1);
        registerLootTable("blocks/jukebox", "jukebox", 1);
        registerLootTable("blocks/disc_chest", "disc_chest", 1);

        // 配方。
        registerRecipe("packed_ice_bricks", shapeless2x2("packed_ice", "packed_ice_bricks", 4));
        registerRecipe("packed_ice_brick_slab", slabRecipe("packed_ice_bricks", "packed_ice_brick_slab"));
        registerRecipe("packed_ice_brick_stairs",
                stairsRecipe("packed_ice_bricks", "packed_ice_brick_stairs"));
        registerRecipe("packed_ice_brick_wall", wallRecipe("packed_ice_bricks", "packed_ice_brick_wall"));
        registerRecipe("chiseled_packed_ice", vertical2Recipe("packed_ice_brick_slab", "chiseled_packed_ice", 1));
        registerRecipe("snow_bricks", shapeless2x2("snow_block", "snow_bricks", 4));
        registerRecipe("snow_brick_slab", slabRecipe("snow_bricks", "snow_brick_slab"));
        registerRecipe("snow_brick_stairs", stairsRecipe("snow_bricks", "snow_brick_stairs"));
        registerRecipe("snow_brick_wall", wallRecipe("snow_bricks", "snow_brick_wall"));
        registerRecipe("polished_calcite", shapeless2x2("calcite", "polished_calcite", 4));
        registerRecipe("polished_calcite_slab", slabRecipe("polished_calcite", "polished_calcite_slab"));
        registerRecipe("polished_calcite_stairs", stairsRecipe("polished_calcite", "polished_calcite_stairs"));
        registerRecipe("polished_calcite_wall", wallRecipe("polished_calcite", "polished_calcite_wall"));
        registerRecipe("polished_calcite_bricks", shapeless2x2("polished_calcite", "polished_calcite_bricks", 4));
        registerRecipe("polished_calcite_brick_slab",
                slabRecipe("polished_calcite_bricks", "polished_calcite_brick_slab"));
        registerRecipe("polished_calcite_brick_stairs",
                stairsRecipe("polished_calcite_bricks", "polished_calcite_brick_stairs"));
        registerRecipe("polished_calcite_brick_wall",
                wallRecipe("polished_calcite_bricks", "polished_calcite_brick_wall"));
        registerRecipe("calcite_pillar", vertical2Recipe("calcite", "calcite_pillar", 2));
        registerRecipe("calcite_slab", slabRecipe("calcite", "calcite_slab"));
        registerRecipe("calcite_stairs", stairsRecipe("calcite", "calcite_stairs"));
        registerRecipe("calcite_wall", wallRecipe("calcite", "calcite_wall"));
        registerRecipe("chiseled_soulshale", vertical2Recipe("soulshale", "chiseled_soulshale", 1));
        registerRecipe("jukebox", new ShapedRecipe(
                List.of("PPP", "PSP", "PPP"),
                Map.of('P', new TagIngredient(ContentIds.PLANKS), 'S', new TagIngredient(ContentIds.STICKS)),
                id("jukebox"), 1));
        registerRecipe("disc_chest", new ShapedRecipe(
                List.of("PPP", "PDP", "PPP"),
                Map.of('P', new TagIngredient(ContentIds.PLANKS),
                        'D', ItemIngredient.of(id("music_disc_flurry"))),
                id("disc_chest"), 1));

        // 深度冷冻石料切割配方。
        registerStonecutting("stonecut_packed_ice_bricks_slab", "packed_ice_bricks", "packed_ice_brick_slab", 2);
        registerStonecutting("stonecut_packed_ice_bricks_stairs", "packed_ice_bricks", "packed_ice_brick_stairs", 1);
        registerStonecutting("stonecut_packed_ice_bricks_wall", "packed_ice_bricks", "packed_ice_brick_wall", 1);
        registerStonecutting("stonecut_packed_ice_bricks_chiseled", "packed_ice_bricks", "chiseled_packed_ice", 1);
        registerStonecutting("stonecut_calcite_pillar", "calcite", "calcite_pillar", 1);
        registerStonecutting("stonecut_calcite_slab", "calcite", "calcite_slab", 2);
        registerStonecutting("stonecut_calcite_stairs", "calcite", "calcite_stairs", 1);
        registerStonecutting("stonecut_calcite_wall", "calcite", "calcite_wall", 1);
        registerStonecutting("stonecut_polished_calcite_slab", "polished_calcite", "polished_calcite_slab", 2);
        registerStonecutting("stonecut_polished_calcite_stairs", "polished_calcite", "polished_calcite_stairs", 1);
        registerStonecutting("stonecut_polished_calcite_wall", "polished_calcite", "polished_calcite_wall", 1);
        registerStonecutting("stonecut_polished_calcite_bricks_slab", "polished_calcite_bricks",
                "polished_calcite_brick_slab", 2);
        registerStonecutting("stonecut_polished_calcite_bricks_stairs", "polished_calcite_bricks",
                "polished_calcite_brick_stairs", 1);
        registerStonecutting("stonecut_polished_calcite_bricks_wall", "polished_calcite_bricks",
                "polished_calcite_brick_wall", 1);

        // 实体类型，效果，方块实体类型。
        RegistryKey<EntityType> frostbiteType = context.registries().register(Registries.ENTITY_TYPE,
                id("frostbite"), new EntityType(new EntitySettings(
                        24.0, 0.6, 1.95, 0.21, EntityCategory.HOSTILE, 3.0, 2.0, 30)));
        RegistryKey<EntityType> iceBallType = context.registries().register(Registries.ENTITY_TYPE,
                id("ice_ball"), new EntityType(new EntitySettings(
                        1.0, 0.25, 0.25, 0.0, EntityCategory.MISC, 0.0, 0.0, 20)));
        RegistryKey<MobEffect> freezingKey = context.registries().register(Registries.MOB_EFFECT,
                id("freezing"), new MobEffect(
                        new MobEffectSettings(0x8FB6E8, 0, false),
                        new FreezingBehavior(TAG_FREEZE_IMMUNE, TAG_FREEZE_VULNERABLE)));

        // 标签。
        bindTag(TAG_ICE, packedIceKey, packedIceBricksKey, chiseledPackedIceKey,
                packedIceBrickSlabKey, packedIceBrickStairsKey, packedIceBrickWallKey, brittleIceKey);
        bindTag(TAG_FACE_OCCLUDING_ICE_BLOCKS, brittleIceKey, packedIceKey, packedIceBricksKey,
                chiseledPackedIceKey);
        bindTag(TAG_MELTS_ICICLE_ABOVE,
                RegistryKey.of(Registries.BLOCK, ContentIds.base("torch")));
        bindTag(TAG_JUKEBOX_CONTAINERS, discChestKey);
        bindTag(TAG_TRIGGERS_AMBIENT_ICE_CRYSTAL_SOUNDS, packedIceKey);
        bindTag(TAG_ICE_CAVE_ORE_REPLACEABLES, RegistryKey.of(Registries.BLOCK, ContentIds.base("stone")),
                packedIceKey, calciteKey, snowBlockKey, soulshaleKey);
        bindTag(TAG_MUSIC_DISCS, musicDiscFlurryKey);
        bindTag(TAG_SULFUR_CUBE_ARCHETYPE_COLD, packedIceItem);
        bindTag(TAG_DOES_NOT_BREAK_BRITTLE_ICE, frostbiteType);
        bindTag(TAG_FREEZE_IMMUNE, frostbiteType);

        // 生物群系。
        RegistryKey<Biome> coldPeaksKey = context.registries().register(Registries.BIOME, id("cold_peaks"),
                new Biome(BiomeSettings.builder()
                        .surfaceBlock(snowBlockKey.location())
                        .subsurfaceBlock(RegistryKey.of(Registries.BLOCK, ContentIds.base("stone")).location())
                        .surfaceDepth(3)
                        .temperature(-0.5)
                        .humidity(0.4)
                        .grassColor(0x8FB0C0)
                        .fogColor(0xD8E8F5)
                        .build()));
        RegistryKey<Biome> iceCavesKey = context.registries().register(Registries.BIOME, id("ice_caves"),
                new Biome(BiomeSettings.builder()
                        .surfaceBlock(packedIceKey.location())
                        .subsurfaceBlock(calciteKey.location())
                        .surfaceDepth(2)
                        .temperature(0.0)
                        .humidity(0.1)
                        .grassColor(0x7FA1FF)
                        .fogColor(0x14559B)
                        .build()));

        // 数据记录：自动点唱机歌曲和冷硫磺立方体原型。
        RegistryKey<JukeboxSong> flurrySongKey = context.registries().register(JUKEBOX_SONG,
                id("flurry"), new JukeboxSong(id("flurry"), 1200, 7));
        RegistryKey<SulfurCubeArchetype> coldArchetypeKey = context.registries().register(
                SULFUR_CUBE_ARCHETYPE, id("cold"),
                new SulfurCubeArchetype(id("cold"), 0.6, true, TAG_SULFUR_CUBE_ARCHETYPE_COLD));

        return content;
    }

    private BlockSettings slabSettings(String lootTable, float hardness, ToolClass tool) {
        return BlockSettings.builder()
                .fullCube(false)
                .hardness(hardness)
                .requiredTool(tool)
                .property(BlockProperty.enumOf("type", SlabType.class, SlabType.BOTTOM))
                .lootTable(id(lootTable))
                .collisionShape(BaseBlockShapes::slab)
                .outlineShape(BaseBlockShapes::slab)
                .build();
    }

    private BlockSettings stairsSettings(String lootTable, float hardness, ToolClass tool) {
        return BlockSettings.builder()
                .fullCube(false)
                .hardness(hardness)
                .requiredTool(tool)
                .property(BlockProperty.enumOf("facing", Direction.class, Direction.NORTH))
                .property(BlockProperty.bool("top", false))
                .lootTable(id(lootTable))
                .collisionShape(BaseBlockShapes::stairs)
                .outlineShape(BaseBlockShapes::stairs)
                .build();
    }

    private BlockSettings wallSettings(String lootTable, float hardness, ToolClass tool) {
        return BlockSettings.builder()
                .fullCube(false)
                .hardness(hardness)
                .requiredTool(tool)
                .property(BlockProperty.bool("up", true))
                .lootTable(id(lootTable))
                .collisionShape(BaseBlockShapes::wall)
                .outlineShape(BaseBlockShapes::wall)
                .build();
    }

    private RegistryKey<Block> registerBlock(String path, BlockSettings settings) {
        return ContentRegistrations.block(context, ContentIds.DEEP_FREEZE, path, settings);
    }

    private RegistryKey<Item> registerItem(String path, ItemSettings settings) {
        return ContentRegistrations.item(context, ContentIds.DEEP_FREEZE, path, settings);
    }

    private RegistryKey<Item> registerBlockItem(String path, RegistryKey<Block> block) {
        return ContentRegistrations.blockItem(context, ContentIds.DEEP_FREEZE, path, block);
    }

    private RegistryKey<BlockEntityType> registerBlockEntityType(String path, BlockEntitySettings settings) {
        return ContentRegistrations.blockEntityType(context, ContentIds.DEEP_FREEZE, path, settings);
    }

    private void registerLootTable(String path, String itemPath, int count) {
        ContentRegistrations.loot(context, ContentIds.DEEP_FREEZE, path, itemPath, count);
    }

    private void registerRecipe(String path, Recipe recipe) {
        ContentRegistrations.recipe(context, ContentIds.DEEP_FREEZE, path, recipe);
    }

    private void registerStonecutting(
            String path, String ingredientPath, String resultPath, int resultCount) {
        registerRecipe(path, ContentRecipes.stonecutting(id(ingredientPath), id(resultPath), resultCount));
    }

    @SafeVarargs
    private <T> void bindTag(TagKey<T> tag, RegistryKey<T>... members) {
        for (RegistryKey<T> member : members) {
            ContentRegistrations.bind(context, tag, member);
        }
    }

    private ShapelessRecipe shapeless2x2(String ingredientPath, String resultPath, int count) {
        return ContentRecipes.shapeless2x2(id(ingredientPath), id(resultPath), count);
    }

    private ShapedRecipe slabRecipe(String ingredientPath, String resultPath) {
        return ContentRecipes.slab(id(ingredientPath), id(resultPath));
    }

    private ShapedRecipe stairsRecipe(String ingredientPath, String resultPath) {
        return ContentRecipes.stairs(id(ingredientPath), id(resultPath));
    }

    private ShapedRecipe wallRecipe(String ingredientPath, String resultPath) {
        return ContentRecipes.wall(id(ingredientPath), id(resultPath));
    }

    private ShapedRecipe vertical2Recipe(String ingredientPath, String resultPath, int count) {
        return ContentRecipes.vertical2(id(ingredientPath), id(resultPath), count);
    }
}
