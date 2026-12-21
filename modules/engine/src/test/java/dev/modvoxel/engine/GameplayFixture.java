package dev.modvoxel.engine;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Biome;
import dev.modvoxel.api.content.BiomeSettings;
import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.BlockEntitySettings;
import dev.modvoxel.api.content.BlockEntityType;
import dev.modvoxel.api.content.BlockSettings;
import dev.modvoxel.api.content.CookingMethod;
import dev.modvoxel.api.content.CookingRecipe;
import dev.modvoxel.api.content.Dimension;
import dev.modvoxel.api.content.DimensionSettings;
import dev.modvoxel.api.content.EntityCategory;
import dev.modvoxel.api.content.EntitySettings;
import dev.modvoxel.api.content.EntityType;
import dev.modvoxel.api.content.EquipmentSlot;
import dev.modvoxel.api.content.Fluid;
import dev.modvoxel.api.content.FluidSettings;
import dev.modvoxel.api.content.Item;
import dev.modvoxel.api.content.ItemIngredient;
import dev.modvoxel.api.content.ItemSettings;
import dev.modvoxel.api.content.LootTable;
import dev.modvoxel.api.content.StonecuttingRecipe;
import dev.modvoxel.api.event.SimpleEventBus;
import dev.modvoxel.api.registry.GameRegistry;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.RegistryKey;
import dev.modvoxel.engine.block.BlockEntityFactory;
import dev.modvoxel.engine.block.ChestBlockEntity;
import dev.modvoxel.engine.block.FurnaceBlockEntity;
import dev.modvoxel.engine.world.World;
import dev.modvoxel.engine.world.WorldSettings;
import dev.modvoxel.engine.worldgen.DefaultWorldPipeline;

/** 共享模组提供的内容固定装置，用于游戏玩法、站点和持久性测试。 */
final class GameplayFixture {

    static final String NS = "game";
    static final ResourceLocation DIMENSION = id("world");
    static final ResourceLocation BIOME_A = id("biome_a");
    static final ResourceLocation BIOME_B = id("biome_b");

    final GameRegistry registries = new GameRegistry();
    final SimpleEventBus events = new SimpleEventBus();
    final Block air;
    final Block stone;
    final Block dirt;
    final Block grassBlock;
    final Block water;
    final Block chest;
    final Block furnace;
    final Item stoneItem;
    final Item dirtItem;
    final Item foodItem;
    final Item fuelItem;
    final Item shortFuelItem;
    final Item rawItem;
    final Item cookedItem;
    final Item helmet;
    final Item chestplate;
    final Item taggedArmor;
    final Item plainItem;
    final Item bigItem;
    final EntityType walker;
    final EntityType itemType;
    final BlockEntityType chestType;
    final BlockEntityType furnaceType;

    GameplayFixture() {
        this(null);
    }

    GameplayFixture(dev.modvoxel.engine.worldgen.BiomeSource registeredBiomeSource) {
        RegistryKey<BlockEntityType> chestTypeKey = registries.register(
                Registries.BLOCK_ENTITY_TYPE, id("chest"),
                new BlockEntityType(new BlockEntitySettings(false, 27)));
        RegistryKey<BlockEntityType> furnaceTypeKey = registries.register(
                Registries.BLOCK_ENTITY_TYPE, id("furnace"),
                new BlockEntityType(new BlockEntitySettings(true, 3)));
        registries.register(BlockEntityFactory.REGISTRY_TYPE, id("chest"),
                (type, position) -> new ChestBlockEntity(type, position));
        registries.register(BlockEntityFactory.REGISTRY_TYPE, id("furnace"),
                (type, position) -> new FurnaceBlockEntity(type, position));

        RegistryKey<Block> airKey = registerBlock("air", BlockSettings.builder()
                .solid(false).fullCube(false).opaque(false).replaceable(true).breakable(false)
                .hardness(0.0f).build());
        RegistryKey<Block> stoneKey = registerBlock("stone", BlockSettings.builder()
                .hardness(1.5f).lootTable(id("blocks/stone")).build());
        RegistryKey<Block> dirtKey = registerBlock("dirt", BlockSettings.builder()
                .hardness(0.5f).lootTable(id("blocks/dirt")).build());
        RegistryKey<Block> grassKey = registerBlock("grass_block", BlockSettings.builder()
                .hardness(0.6f).lootTable(id("blocks/grass_block")).build());
        RegistryKey<Block> waterKey = registerBlock("water", BlockSettings.builder()
                .solid(false).fullCube(false).opaque(false).liquid(true).breakable(false)
                .hardness(0.0f).build());
        registries.register(Registries.FLUID, id("water"),
                new Fluid(id("water"), FluidSettings.builder().drowns(true).build()));
        RegistryKey<Block> chestKey = registerBlock("chest", BlockSettings.builder()
                .hardness(2.0f).blockEntityType(id("chest")).lootTable(id("blocks/chest")).build());
        RegistryKey<Block> furnaceKey = registerBlock("furnace", BlockSettings.builder()
                .hardness(3.0f).blockEntityType(id("furnace")).lootTable(id("blocks/furnace")).build());

        RegistryKey<Item> stoneItemKey = registerItem("stone",
                ItemSettings.builder().placeableBlock(stoneKey.location()).build());
        RegistryKey<Item> dirtItemKey = registerItem("dirt",
                ItemSettings.builder().placeableBlock(dirtKey.location()).build());
        RegistryKey<Item> chestItemKey = registerItem("chest",
                ItemSettings.builder().placeableBlock(chestKey.location()).build());
        RegistryKey<Item> furnaceItemKey = registerItem("furnace",
                ItemSettings.builder().placeableBlock(furnaceKey.location()).build());
        RegistryKey<Item> foodKey = registerItem("food",
                ItemSettings.builder().food(4, 2.4f, 5).build());
        RegistryKey<Item> fuelKey = registerItem("fuel",
                ItemSettings.builder().fuelTicks(100).build());
        RegistryKey<Item> shortFuelKey = registerItem("short_fuel",
                ItemSettings.builder().fuelTicks(2).build());
        RegistryKey<Item> rawKey = registerItem("raw", ItemSettings.builder().build());
        RegistryKey<Item> cookedKey = registerItem("cooked", ItemSettings.builder().build());
        RegistryKey<Item> helmetKey = registerItem("helmet", ItemSettings.builder()
                .maxStackSize(1).maxDamage(5).equipmentSlot(EquipmentSlot.HEAD)
                .armorPoints(2).armorToughness(0.0).build());
        RegistryKey<Item> chestplateKey = registerItem("chestplate", ItemSettings.builder()
                .maxStackSize(1).maxDamage(30).equipmentSlot(EquipmentSlot.CHEST)
                .armorPoints(6).armorToughness(2.0).build());
        RegistryKey<Item> taggedArmorKey = registerItem("tagged_armor",
                ItemSettings.builder().build());
        RegistryKey<Item> plainKey = registerItem("plain", ItemSettings.builder().build());
        RegistryKey<Item> bigKey = registerItem("big", ItemSettings.builder().maxStackSize(99).build());

        registries.tags().bind(EquipmentSlot.HEAD.tag(), taggedArmorKey);
        registries.register(Registries.LOOT_TABLE, id("blocks/stone"), LootTable.single(id("stone"), 1));
        registries.register(Registries.LOOT_TABLE, id("blocks/dirt"), LootTable.single(id("dirt"), 1));
        registries.register(Registries.LOOT_TABLE, id("blocks/grass_block"), LootTable.single(id("dirt"), 1));
        registries.register(Registries.LOOT_TABLE, id("blocks/chest"), LootTable.single(id("chest"), 1));
        registries.register(Registries.LOOT_TABLE, id("blocks/furnace"), LootTable.single(id("furnace"), 1));
        registries.register(Registries.RECIPE, id("smelt_raw"),
                new CookingRecipe(ItemIngredient.of(id("raw")), id("cooked"), 1, 5, CookingMethod.SMELTING));
        registries.register(Registries.RECIPE, id("blast_raw"),
                new CookingRecipe(ItemIngredient.of(id("raw")), id("cooked"), 1, 2, CookingMethod.BLASTING));
        registries.register(Registries.RECIPE, id("smoke_raw"),
                new CookingRecipe(ItemIngredient.of(id("raw")), id("cooked"), 1, 1, CookingMethod.SMOKING));
        registries.register(Registries.RECIPE, id("smelt_fuel"),
                new CookingRecipe(ItemIngredient.of(id("fuel")), id("stone"), 1, 5, CookingMethod.SMELTING));
        registries.register(Registries.RECIPE, id("cut_stone"),
                new StonecuttingRecipe(ItemIngredient.of(id("stone")), id("dirt"), 2));

        registries.register(Registries.ENTITY_TYPE, id("walker"),
                new EntityType(new EntitySettings(20.0, 0.8, 1.8, 0.1, EntityCategory.MISC)));
        registries.register(Registries.ENTITY_TYPE, id("item"),
                new EntityType(new EntitySettings(1.0, 0.25, 0.25, 0.0, EntityCategory.MISC, 0.0, 0.0, 20)));

        registries.register(Registries.BIOME, BIOME_A, new Biome(BiomeSettings.builder()
                .surfaceBlock(dirtKey.location()).subsurfaceBlock(stoneKey.location())
                .surfaceDepth(2).temperature(-0.5).build()));
        registries.register(Registries.BIOME, BIOME_B, new Biome(BiomeSettings.builder()
                .surfaceBlock(grassKey.location()).subsurfaceBlock(dirtKey.location())
                .surfaceDepth(2).temperature(0.8).build()));
        registries.register(Registries.DIMENSION, DIMENSION, new Dimension(DimensionSettings.builder()
                .emptyBlock(airKey.location()).baseBlock(stoneKey.location())
                .fluidBlock(waterKey.location()).defaultBiome(BIOME_A)
                .minY(-64).height(128).seaLevel(-40).build()));
        if (registeredBiomeSource != null) {
            registries.register(dev.modvoxel.engine.worldgen.BiomeSource.REGISTRY_TYPE, DIMENSION,
                    registeredBiomeSource);
        }
        registries.freeze();

        air = block(airKey);
        stone = block(stoneKey);
        dirt = block(dirtKey);
        grassBlock = block(grassKey);
        water = block(waterKey);
        chest = block(chestKey);
        furnace = block(furnaceKey);
        stoneItem = item(stoneItemKey);
        dirtItem = item(dirtItemKey);
        foodItem = item(foodKey);
        fuelItem = item(fuelKey);
        shortFuelItem = item(shortFuelKey);
        rawItem = item(rawKey);
        cookedItem = item(cookedKey);
        helmet = item(helmetKey);
        chestplate = item(chestplateKey);
        taggedArmor = item(taggedArmorKey);
        plainItem = item(plainKey);
        bigItem = item(bigKey);
        walker = registries.registry(Registries.ENTITY_TYPE).getOrThrow(id("walker"));
        itemType = registries.registry(Registries.ENTITY_TYPE).getOrThrow(id("item"));
        chestType = registries.registry(Registries.BLOCK_ENTITY_TYPE).getOrThrow(chestTypeKey);
        furnaceType = registries.registry(Registries.BLOCK_ENTITY_TYPE).getOrThrow(furnaceTypeKey);
    }

    private RegistryKey<Block> registerBlock(String path, BlockSettings settings) {
        return registries.register(Registries.BLOCK, id(path), new Block(settings));
    }

    private RegistryKey<Item> registerItem(String path, ItemSettings settings) {
        return registries.register(Registries.ITEM, id(path), new Item(settings));
    }

    private Block block(RegistryKey<Block> key) {
        return registries.registry(Registries.BLOCK).getOrThrow(key);
    }

    private Item item(RegistryKey<Item> key) {
        return registries.registry(Registries.ITEM).getOrThrow(key);
    }

    static ResourceLocation id(String path) {
        return ResourceLocation.of(NS, path);
    }

    DefaultWorldPipeline newPipeline() {
        return new DefaultWorldPipeline(events);
    }

    World newWorld(long seed) {
        return new World(new WorldSettings(DIMENSION, seed), registries, events, newPipeline());
    }
}
