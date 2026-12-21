package dev.modvoxel.mods.base;

import dev.modvoxel.api.ResourceLocation;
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
import dev.modvoxel.api.content.MobEffect;
import dev.modvoxel.api.content.MobEffectSettings;
import dev.modvoxel.api.content.ShapedRecipe;
import dev.modvoxel.api.content.ShapelessRecipe;
import dev.modvoxel.api.content.SoundEvent;
import dev.modvoxel.api.content.TagIngredient;
import dev.modvoxel.api.content.ToolClass;
import dev.modvoxel.api.mod.ModContext;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.RegistryAccess;
import dev.modvoxel.api.registry.RegistryKey;
import dev.modvoxel.mods.kit.BaseBlockShapes;
import dev.modvoxel.mods.kit.ContentRegistrations;
import dev.modvoxel.mods.kit.Shapes;

import java.util.List;
import java.util.Map;

/** 入门方块、物品、工具、标签、配方、核心实体/效果/录音和草地生物群系。 */
final class BaseStarterContent {

    private static final String NS = BaseMod.NAMESPACE;

    private BaseStarterContent() {
    }

    static void register(ModContext context) {
        RegistryAccess registries = context.registries();

        RegistryKey<Block> air = ContentRegistrations.block(context, NS, "air", BlockSettings.builder()
                .solid(false).fullCube(false).opaque(false).replaceable(true).breakable(false).hardness(0.0f).build());
        RegistryKey<Block> stone = ContentRegistrations.block(context, NS, "stone", BlockSettings.builder()
                .hardness(1.5f).lootTable(id("blocks/stone")).build());
        RegistryKey<Block> dirt = ContentRegistrations.block(context, NS, "dirt", BlockSettings.builder()
                .hardness(0.5f).lootTable(id("blocks/dirt")).build());
        RegistryKey<Block> grassBlock = ContentRegistrations.block(context, NS, "grass_block",
                Shapes.full(0.6f, ToolClass.SHOVEL).property(Shapes.SNOWY)
                        .lootTable(id("blocks/grass_block")).build());
        RegistryKey<Block> oakLog = ContentRegistrations.block(context, NS, "oak_log",
                Shapes.log(2.0f, ToolClass.AXE).lootTable(id("blocks/oak_log")).build());
        RegistryKey<Block> oakPlanks = ContentRegistrations.block(context, NS, "oak_planks",
                Shapes.full(2.0f, ToolClass.AXE).lootTable(id("blocks/oak_planks")).build());
        RegistryKey<Block> oakLeaves = ContentRegistrations.block(context, NS, "oak_leaves",
                Shapes.leaves(0.2f).lootTable(id("blocks/oak_leaves")).build());
        RegistryKey<Block> sand = ContentRegistrations.block(context, NS, "sand", BlockSettings.builder()
                .hardness(0.5f).lootTable(id("blocks/sand")).build());
        RegistryKey<Block> water = ContentRegistrations.block(context, NS, "water", BlockSettings.builder()
                .solid(false).fullCube(false).opaque(false).liquid(true).breakable(false).hardness(0.0f)
                .property(BaseMod.WATER_LEVEL).property(BaseMod.WATER_FALLING).build());
        RegistryKey<Block> lava = ContentRegistrations.block(context, NS, "lava", BlockSettings.builder()
                .solid(false).fullCube(false).opaque(false).liquid(true).breakable(false).hardness(0.0f)
                .lightEmission(15)
                .property(BaseMod.WATER_LEVEL).property(BaseMod.WATER_FALLING).build());
        RegistryKey<Block> glass = ContentRegistrations.block(context, NS, "glass", BlockSettings.builder()
                .opaque(false).hardness(0.3f).lootTable(id("blocks/glass")).build());
        RegistryKey<Block> obsidian = ContentRegistrations.block(context, NS, "obsidian", BlockSettings.builder()
                .hardness(50.0f).requiredTool(ToolClass.PICKAXE)
                .lootTable(id("blocks/obsidian")).build());
        RegistryKey<Block> torch = ContentRegistrations.block(context, NS, "torch", BlockSettings.builder()
                .solid(false).fullCube(false).opaque(false).hardness(0.0f).lightEmission(14)
                .property(BlockProperty.bool("lit", true)).lootTable(id("blocks/torch"))
                .outlineShape(BaseBlockShapes::torchOutline).build());

        ContentRegistrations.blockItem(context, NS, "stone", stone);
        ContentRegistrations.blockItem(context, NS, "dirt", dirt);
        ContentRegistrations.blockItem(context, NS, "grass_block", grassBlock);
        ContentRegistrations.item(context, NS, "oak_log",
                ItemSettings.builder().placeableBlock(oakLog.location()).fuelTicks(300).build());
        RegistryKey<Item> oakPlanksItem = ContentRegistrations.item(context, NS, "oak_planks",
                ItemSettings.builder().placeableBlock(oakPlanks.location()).fuelTicks(300).build());
        ContentRegistrations.item(context, NS, "oak_leaves",
                ItemSettings.builder().placeableBlock(oakLeaves.location()).fuelTicks(100).build());
        ContentRegistrations.blockItem(context, NS, "sand", sand);
        ContentRegistrations.blockItem(context, NS, "glass", glass);
        ContentRegistrations.blockItem(context, NS, "torch", torch);
        ContentRegistrations.blockItem(context, NS, "lava", lava);
        ContentRegistrations.blockItem(context, NS, "obsidian", obsidian);

        RegistryKey<Item> stick = ContentRegistrations.item(context, NS, "stick",
                ItemSettings.builder().fuelTicks(100).build());
        ContentRegistrations.tool(context, NS, "stone_pickaxe", 128, ToolClass.PICKAXE, 4.0f);
        ContentRegistrations.tool(context, NS, "stone_axe", 128, ToolClass.AXE, 3.0f);
        ContentRegistrations.tool(context, NS, "stone_shovel", 128, ToolClass.SHOVEL, 2.5f);

        registries.tags().bind(BaseMod.PLANKS, oakPlanksItem);
        registries.tags().bind(BaseMod.STICKS, stick);

        ContentRegistrations.loot(context, NS, "blocks/stone", "stone", 1);
        ContentRegistrations.loot(context, NS, "blocks/dirt", "dirt", 1);
        ContentRegistrations.loot(context, NS, "blocks/grass_block", "dirt", 1);
        ContentRegistrations.loot(context, NS, "blocks/oak_log", "oak_log", 1);
        ContentRegistrations.loot(context, NS, "blocks/oak_planks", "oak_planks", 1);
        ContentRegistrations.loot(context, NS, "blocks/oak_leaves", "oak_leaves", 1);
        ContentRegistrations.loot(context, NS, "blocks/sand", "sand", 1);
        ContentRegistrations.loot(context, NS, "blocks/glass", "glass", 1);
        ContentRegistrations.loot(context, NS, "blocks/torch", "torch", 1);
        ContentRegistrations.loot(context, NS, "blocks/lava", "lava", 1);
        ContentRegistrations.loot(context, NS, "blocks/obsidian", "obsidian", 1);

        ContentRegistrations.recipe(context, NS, "oak_planks", new ShapelessRecipe(
                List.of(ItemIngredient.of(id("oak_log"))), id("oak_planks"), 4));
        ContentRegistrations.recipe(context, NS, "stick_from_planks", new ShapedRecipe(
                List.of("P", "P"),
                Map.of('P', new TagIngredient(BaseMod.PLANKS)),
                id("stick"), 4));
        ContentRegistrations.recipe(context, NS, "torch_from_stick_and_planks", new ShapelessRecipe(
                List.of(ItemIngredient.of(id("stick")), new TagIngredient(BaseMod.PLANKS)), id("torch"), 2));
        ContentRegistrations.recipe(context, NS, "stone_pickaxe", new ShapedRecipe(
                List.of("SSS", " T ", " T "),
                Map.of('S', ItemIngredient.of(id("stone")), 'T', new TagIngredient(BaseMod.STICKS)),
                id("stone_pickaxe"), 1));
        ContentRegistrations.recipe(context, NS, "stone_axe", new ShapedRecipe(
                List.of("SS", "ST", " T"),
                Map.of('S', ItemIngredient.of(id("stone")), 'T', new TagIngredient(BaseMod.STICKS)),
                id("stone_axe"), 1));
        ContentRegistrations.recipe(context, NS, "stone_shovel", new ShapedRecipe(
                List.of("S", "T", "T"),
                Map.of('S', ItemIngredient.of(id("stone")), 'T', new TagIngredient(BaseMod.STICKS)),
                id("stone_shovel"), 1));

        registries.register(Registries.ENTITY_TYPE, id("drift_cube"),
                new EntityType(new EntitySettings(20.0, 0.8, 0.8, 0.15, EntityCategory.PASSIVE)));
        registries.register(Registries.MOB_EFFECT, id("steady_step"),
                new MobEffect(new MobEffectSettings(0x66CCAA, 2, true)));
        registries.register(Registries.SOUND_EVENT, id("block_break"), new SoundEvent(id("block.break"), 16.0f));
        registries.register(Registries.SOUND_EVENT, id("block_place"), new SoundEvent(id("block.place"), 16.0f));
        registries.register(Registries.BLOCK_ENTITY_TYPE, id("cache"),
                new BlockEntityType(new BlockEntitySettings(false, 27)));

        registries.register(Registries.BIOME, id("meadow"), new Biome(BiomeSettings.builder()
                .surfaceBlock(grassBlock.location())
                .subsurfaceBlock(dirt.location())
                .surfaceDepth(3)
                .temperature(0.7)
                .humidity(0.45)
                .grassColor(0x7FB85A)
                .fogColor(0xC6D9F0)
                .trees(oakLog.location(), oakLeaves.location(), 0.02)
                .build()));
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.of(NS, path);
    }
}
