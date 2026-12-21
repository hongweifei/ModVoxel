package dev.modvoxel.engine;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Axis;
import dev.modvoxel.api.content.Biome;
import dev.modvoxel.api.content.BiomeSettings;
import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.BlockProperty;
import dev.modvoxel.api.content.BlockSettings;
import dev.modvoxel.api.content.Dimension;
import dev.modvoxel.api.content.DimensionSettings;
import dev.modvoxel.api.content.EntityCategory;
import dev.modvoxel.api.content.EntitySettings;
import dev.modvoxel.api.content.EntityType;
import dev.modvoxel.api.content.Fluid;
import dev.modvoxel.api.content.FluidSettings;
import dev.modvoxel.api.content.Item;
import dev.modvoxel.api.content.ItemIngredient;
import dev.modvoxel.api.content.ItemSettings;
import dev.modvoxel.api.content.LootTable;
import dev.modvoxel.api.content.MobEffect;
import dev.modvoxel.api.content.MobEffectSettings;
import dev.modvoxel.api.content.Recipe;
import dev.modvoxel.api.content.ShapedRecipe;
import dev.modvoxel.api.content.ShapelessRecipe;
import dev.modvoxel.api.content.TagIngredient;
import dev.modvoxel.api.content.ToolClass;
import dev.modvoxel.api.content.ToolSpec;
import dev.modvoxel.api.event.SimpleEventBus;
import dev.modvoxel.api.registry.GameRegistry;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.RegistryKey;
import dev.modvoxel.api.registry.TagKey;
import dev.modvoxel.engine.crafting.RecipeManager;
import dev.modvoxel.engine.world.World;
import dev.modvoxel.engine.world.WorldSettings;
import dev.modvoxel.engine.worldgen.DefaultWorldPipeline;

import java.util.List;
import java.util.Map;

/**
 * 用于引擎测试的最小、完全模组提供的内容集。该维度将其地形置于远低于 Y=0 的位置，因此物理和交互测试可以在露天构建受控结构。
 */
final class TestContent {

    static final String NS = "test";

    final GameRegistry registries;
    final SimpleEventBus events;
    final Block air;
    final Block stone;
    final Block dirt;
    final Block grassBlock;
    final Block water;
    final Block unregisteredLiquid;
    final Block oakLog;
    final Block oakPlanks;
    final Block oakLeaves;
    final Block ore;
    final Item stoneItem;
    final Item dirtItem;
    final Item oakLogItem;
    final Item oakPlanksItem;
    final Item stickItem;
    final Item pickaxeItem;
    final Item oreItem;
    final EntityType walker;
    final MobEffect chill;
    final TagKey<Item> planksTag;
    final TagKey<Item> sticksTag;
    final ResourceLocation dimensionId;
    final ResourceLocation biomeId;

    private TestContent(
            GameRegistry registries,
            SimpleEventBus events,
            Block air,
            Block stone,
            Block dirt,
            Block grassBlock,
            Block water,
            Block unregisteredLiquid,
            Block oakLog,
            Block oakPlanks,
            Block oakLeaves,
            Block ore,
            Item stoneItem,
            Item dirtItem,
            Item oakLogItem,
            Item oakPlanksItem,
            Item stickItem,
            Item pickaxeItem,
            Item oreItem,
            EntityType walker,
            MobEffect chill,
            TagKey<Item> planksTag,
            TagKey<Item> sticksTag) {
        this.registries = registries;
        this.events = events;
        this.air = air;
        this.stone = stone;
        this.dirt = dirt;
        this.grassBlock = grassBlock;
        this.water = water;
        this.unregisteredLiquid = unregisteredLiquid;
        this.oakLog = oakLog;
        this.oakPlanks = oakPlanks;
        this.oakLeaves = oakLeaves;
        this.ore = ore;
        this.stoneItem = stoneItem;
        this.dirtItem = dirtItem;
        this.oakLogItem = oakLogItem;
        this.oakPlanksItem = oakPlanksItem;
        this.stickItem = stickItem;
        this.pickaxeItem = pickaxeItem;
        this.oreItem = oreItem;
        this.walker = walker;
        this.chill = chill;
        this.planksTag = planksTag;
        this.sticksTag = sticksTag;
        this.dimensionId = id("starter");
        this.biomeId = id("meadow");
    }

    static ResourceLocation id(String path) {
        return ResourceLocation.of(NS, path);
    }

    static TestContent create() {
        GameRegistry registries = new GameRegistry();
        SimpleEventBus events = new SimpleEventBus();

        RegistryKey<Block> airKey = registerBlock(registries, "air", BlockSettings.builder()
                .solid(false).fullCube(false).opaque(false).replaceable(true).breakable(false).hardness(0.0f).build());
        RegistryKey<Block> stoneKey = registerBlock(registries, "stone", BlockSettings.builder()
                .hardness(1.5f).lootTable(id("blocks/stone")).build());
        RegistryKey<Block> dirtKey = registerBlock(registries, "dirt", BlockSettings.builder()
                .hardness(0.5f).lootTable(id("blocks/dirt")).build());
        RegistryKey<Block> grassKey = registerBlock(registries, "grass_block", BlockSettings.builder()
                .hardness(0.6f).lootTable(id("blocks/grass_block")).build());
        RegistryKey<Block> waterKey = registerBlock(registries, "water", BlockSettings.builder()
                .solid(false).fullCube(false).opaque(false).liquid(true).breakable(false).hardness(0.0f)
                .property(BlockProperty.of("level", Integer.class, List.of(8, 7, 6, 5, 4, 3, 2, 1), 8))
                .property(BlockProperty.bool("falling", false))
                .build());
        RegistryKey<Block> unregisteredLiquidKey = registerBlock(registries, "unregistered_liquid",
                BlockSettings.builder()
                        .solid(false).fullCube(false).opaque(false).liquid(true).breakable(false)
                        .hardness(0.0f).build());
        registries.register(Registries.FLUID, id("water"), new Fluid(id("water"),
                FluidSettings.builder().swimUpAcceleration(0.045).swimDownAcceleration(0.02).build()));
        RegistryKey<Block> oakLogKey = registerBlock(registries, "oak_log", BlockSettings.builder()
                .hardness(2.0f).lootTable(id("blocks/oak_log"))
                .property(BlockProperty.enumOf("axis", Axis.class, Axis.Y)).build());
        RegistryKey<Block> oakPlanksKey = registerBlock(registries, "oak_planks", BlockSettings.builder()
                .hardness(2.0f).lootTable(id("blocks/oak_planks")).build());
        RegistryKey<Block> oakLeavesKey = registerBlock(registries, "oak_leaves", BlockSettings.builder()
                .opaque(false).hardness(0.2f).lootTable(id("blocks/oak_leaves")).build());
        RegistryKey<Block> oreKey = registerBlock(registries, "ore", BlockSettings.builder()
                .hardness(3.0f).requiredTool(ToolClass.PICKAXE).lootTable(id("blocks/ore")).build());

        RegistryKey<Item> stoneItemKey = registries.register(Registries.ITEM, id("stone"),
                new Item(ItemSettings.builder().placeableBlock(stoneKey.location()).build()));
        RegistryKey<Item> dirtItemKey = registries.register(Registries.ITEM, id("dirt"),
                new Item(ItemSettings.builder().placeableBlock(dirtKey.location()).build()));
        RegistryKey<Item> oakLogItemKey = registries.register(Registries.ITEM, id("oak_log"),
                new Item(ItemSettings.builder().placeableBlock(oakLogKey.location()).build()));
        RegistryKey<Item> oakPlanksItemKey = registries.register(Registries.ITEM, id("oak_planks"),
                new Item(ItemSettings.builder().placeableBlock(oakPlanksKey.location()).build()));
        RegistryKey<Item> stickKey = registries.register(Registries.ITEM, id("stick"),
                new Item(ItemSettings.builder().build()));
        RegistryKey<Item> pickaxeKey = registries.register(Registries.ITEM, id("stone_pickaxe"),
                new Item(ItemSettings.builder().maxStackSize(1).maxDamage(8)
                        .tool(new ToolSpec(ToolClass.PICKAXE, 4.0f)).build()));
        RegistryKey<Item> oreItemKey = registries.register(Registries.ITEM, id("ore"),
                new Item(ItemSettings.builder().build()));

        TagKey<Item> planksTag = TagKey.of(Registries.ITEM, id("planks"));
        TagKey<Item> sticksTag = TagKey.of(Registries.ITEM, id("sticks"));
        registries.tags().bind(planksTag, oakPlanksItemKey);
        registries.tags().bind(sticksTag, stickKey);

        registerLoot(registries, "blocks/stone", "stone");
        registerLoot(registries, "blocks/dirt", "dirt");
        registerLoot(registries, "blocks/grass_block", "dirt");
        registerLoot(registries, "blocks/oak_log", "oak_log");
        registerLoot(registries, "blocks/oak_planks", "oak_planks");
        registerLoot(registries, "blocks/oak_leaves", "oak_leaves");
        registerLoot(registries, "blocks/ore", "ore");

        registerRecipe(registries, "planks_from_log", new ShapelessRecipe(
                List.of(ItemIngredient.of(id("oak_log"))), id("oak_planks"), 4));
        registerRecipe(registries, "sticks", new ShapedRecipe(
                List.of("P", "P"), Map.of('P', new TagIngredient(planksTag)), id("stick"), 4));
        registerRecipe(registries, "pickaxe", new ShapedRecipe(
                List.of("SSS", " T ", " T "),
                Map.of('S', ItemIngredient.of(id("stone")), 'T', new TagIngredient(sticksTag)),
                id("stone_pickaxe"), 1));

        registries.register(Registries.ENTITY_TYPE, id("walker"),
                new EntityType(new EntitySettings(20.0, 0.8, 1.8, 0.1, EntityCategory.MISC)));
        RegistryKey<MobEffect> chillKey = registries.register(Registries.MOB_EFFECT, id("chill"),
                new MobEffect(new MobEffectSettings(0x88CCFF, 2, false)));

        registries.register(Registries.BIOME, id("meadow"), new Biome(BiomeSettings.builder()
                .surfaceBlock(grassKey.location())
                .subsurfaceBlock(dirtKey.location())
                .surfaceDepth(2)
                .trees(oakLogKey.location(), oakLeavesKey.location(), 0.08)
                .build()));
        registries.register(Registries.DIMENSION, id("starter"), new Dimension(DimensionSettings.builder()
                .emptyBlock(airKey.location())
                .baseBlock(stoneKey.location())
                .fluidBlock(waterKey.location())
                .defaultBiome(id("meadow"))
                .minY(-64)
                .height(128)
                .seaLevel(-40)
                .build()));

        registries.freeze();
        return new TestContent(
                registries,
                events,
                registries.registry(Registries.BLOCK).getOrThrow(airKey),
                registries.registry(Registries.BLOCK).getOrThrow(stoneKey),
                registries.registry(Registries.BLOCK).getOrThrow(dirtKey),
                registries.registry(Registries.BLOCK).getOrThrow(grassKey),
                registries.registry(Registries.BLOCK).getOrThrow(waterKey),
                registries.registry(Registries.BLOCK).getOrThrow(unregisteredLiquidKey),
                registries.registry(Registries.BLOCK).getOrThrow(oakLogKey),
                registries.registry(Registries.BLOCK).getOrThrow(oakPlanksKey),
                registries.registry(Registries.BLOCK).getOrThrow(oakLeavesKey),
                registries.registry(Registries.BLOCK).getOrThrow(oreKey),
                registries.registry(Registries.ITEM).getOrThrow(stoneItemKey),
                registries.registry(Registries.ITEM).getOrThrow(dirtItemKey),
                registries.registry(Registries.ITEM).getOrThrow(oakLogItemKey),
                registries.registry(Registries.ITEM).getOrThrow(oakPlanksItemKey),
                registries.registry(Registries.ITEM).getOrThrow(stickKey),
                registries.registry(Registries.ITEM).getOrThrow(pickaxeKey),
                registries.registry(Registries.ITEM).getOrThrow(oreItemKey),
                registries.registry(Registries.ENTITY_TYPE).getOrThrow(id("walker")),
                registries.registry(Registries.MOB_EFFECT).getOrThrow(chillKey),
                planksTag,
                sticksTag);
    }

    DefaultWorldPipeline newPipeline() {
        return new DefaultWorldPipeline(events);
    }

    World newWorld(long seed) {
        return newWorld(seed, newPipeline());
    }

    World newWorld(long seed, DefaultWorldPipeline pipeline) {
        return new World(new WorldSettings(dimensionId, seed), registries, events, pipeline);
    }

    RecipeManager newRecipeManager() {
        return new RecipeManager(registries);
    }

    private static RegistryKey<Block> registerBlock(GameRegistry registries, String path, BlockSettings settings) {
        return registries.register(Registries.BLOCK, id(path), new Block(settings));
    }

    private static void registerLoot(GameRegistry registries, String path, String itemPath) {
        registries.register(Registries.LOOT_TABLE, id(path), LootTable.single(id(itemPath), 1));
    }

    private static void registerRecipe(GameRegistry registries, String path, Recipe recipe) {
        registries.register(Registries.RECIPE, id(path), recipe);
    }
}
