package dev.modvoxel.mods.base;

import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.content.CookingMethod;
import dev.modvoxel.api.content.Item;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.content.LootTable;
import dev.modvoxel.api.content.ToolClass;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.api.registry.TagKey;
import dev.modvoxel.engine.block.ChestBlockEntity;
import dev.modvoxel.engine.block.SignBlockEntity;
import dev.modvoxel.engine.crafting.CraftingGrid;
import dev.modvoxel.engine.crafting.CraftingResult;
import dev.modvoxel.engine.crafting.StonecuttingResult;
import dev.modvoxel.engine.storage.BinaryWorldStorage;
import dev.modvoxel.engine.world.World;
import dev.modvoxel.engine.worldgen.DefaultWorldPipeline;
import dev.modvoxel.mods.kit.ContentIds;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OverworldContentTest {

    @Test
    void overworldContentCoherenceCraftingAndSaveRoundTrip() throws IOException {
        familyCountsShapesTagsAndContentCoherence();
        craftingCookingAndStonecuttingCoverNewFamilies();
        signAndBarrelBlockEntitiesSurviveSaveRoundTrip();
    }

    private void familyCountsShapesTagsAndContentCoherence() {
        BaseTestHarness harness = BaseTestHarness.boot();
        Registry<Block> blocks = harness.registries.registry(Registries.BLOCK);
        Registry<Item> items = harness.registries.registry(Registries.ITEM);

        assertStateCount(harness, "oak_stairs", 40);
        assertStateCount(harness, "oak_slab", 3);
        assertStateCount(harness, "oak_fence", 16);
        assertStateCount(harness, "oak_fence_gate", 16);
        assertStateCount(harness, "oak_door", 64);
        assertStateCount(harness, "oak_trapdoor", 32);
        assertStateCount(harness, "oak_log", 3);
        assertStateCount(harness, "oak_leaves", 14);
        assertStateCount(harness, "oak_sapling", 2);
        assertStateCount(harness, "oak_sign", 32);
        assertStateCount(harness, "oak_wall_sign", 8);
        assertStateCount(harness, "oak_hanging_sign", 64);
        assertStateCount(harness, "oak_wall_hanging_sign", 8);
        assertStateCount(harness, "oak_shelf", 8);
        assertStateCount(harness, "white_candle", 8);
        assertStateCount(harness, "white_bed", 16);
        assertStateCount(harness, "red_banner", 16);
        assertStateCount(harness, "white_stained_glass_pane", 16);
        assertStateCount(harness, "copper_bulb", 4);
        assertStateCount(harness, "exposed_cut_copper_slab", 3);
        assertStateCount(harness, "crimson_stem", 3);
        assertStateCount(harness, "bamboo_mosaic_stairs", 40);
        assertStateCount(harness, "mud_brick_slab", 3);
        assertStateCount(harness, "tuff_wall", 32);
        assertStateCount(harness, "stone_brick_stairs", 40);
        assertStateCount(harness, "pointed_dripstone", 16);

        Block stairs = harness.block("oak_stairs");
        assertEquals("bottom", stairs.defaultState().values().get("half"));
        assertEquals("straight", stairs.defaultState().values().get("shape"));
        assertEquals("Y", harness.block("oak_log").defaultState().values().get("axis").toString());
        assertTrue(harness.block("white_candle").settings().lightEmission() > 0);
        assertEquals(15, harness.block("copper_bulb").settings().lightEmission());
        assertTrue(harness.block("grass_block").settings().requiredTool().isPresent());
        assertTrue(harness.block("grass_block").settings().lootTable().isPresent());
        assertTrue(harness.block("oak_wall_sign").settings().blockEntityType().isPresent());
        assertEquals(ContentIds.base("sign"), harness.block("oak_sign").settings().blockEntityType().orElseThrow());
        assertEquals(ContentIds.base("barrel"), harness.block("barrel").settings().blockEntityType().orElseThrow());
        assertEquals(ContentIds.base("shulker_box"),
                harness.block("white_shulker_box").settings().blockEntityType().orElseThrow());
        assertEquals(ContentIds.base("bed"), harness.block("red_bed").settings().blockEntityType().orElseThrow());
        assertEquals(ContentIds.base("campfire"), harness.block("campfire").settings().blockEntityType().orElseThrow());
        assertEquals(300, harness.item("oak_planks").settings().fuelTicks());
        assertTrue(harness.hasItem("lapis_lazuli"));
        assertTrue(harness.hasItem("emerald"));
        assertEquals(ToolClass.HOE, harness.item("stone_hoe").settings().tool().orElseThrow().toolClass());
        assertEquals(ToolClass.HOE, harness.item("copper_hoe").settings().tool().orElseThrow().toolClass());
        assertTrue(harness.item("diamond_pickaxe").maxDamage() > 1000);
        assertTrue(harness.item("shears").maxDamage() > 0);
        assertTrue(harness.item("shield").maxDamage() > 0);

        // 每个新的方块都有一个可解析的战利品表，每个可放置的物品都以方块为目标。
        Registry<LootTable> loot = harness.registries.registry(Registries.LOOT_TABLE);
        int withLoot = 0;
        for (Block block : blocks.values()) {
            if (block.settings().lootTable().isPresent()) {
                withLoot++;
                assertTrue(loot.contains(block.settings().lootTable().get()),
                        "missing loot table for " + block);
            }
        }
        assertTrue(withLoot >= 940, "expected nearly every block to carry a loot table, got " + withLoot);
        for (Item item : items.values()) {
            if (item.settings().placeableBlock().isPresent()) {
                assertTrue(blocks.contains(item.settings().placeableBlock().get()),
                        "placeable item references missing block " + item);
            }
        }

        // 官方路径标签成员资格。
        assertTagged(harness, "logs", "oak_log");
        assertTagged(harness, "planks", "oak_planks");
        assertTagged(harness, "saplings", "oak_sapling");
        assertTagged(harness, "leaves", "oak_leaves");
        assertTagged(harness, "doors", "oak_door");
        assertTagged(harness, "trapdoors", "oak_trapdoor");
        assertTagged(harness, "fences", "oak_fence");
        assertTagged(harness, "fence_gates", "oak_fence_gate");
        assertTagged(harness, "wool", "white_wool");
        assertTagged(harness, "carpets", "white_carpet");
        assertTagged(harness, "concrete", "red_concrete");
        assertTagged(harness, "terracotta", "black_terracotta");
        assertTagged(harness, "candles", "blue_candle");
        assertTagged(harness, "beds", "yellow_bed");
        assertTagged(harness, "shulker_boxes", "lime_shulker_box");
        assertTagged(harness, "banners", "purple_banner");
        assertTagged(harness, "walls", "tuff_wall");
        assertTagged(harness, "stone_bricks", "mossy_stone_bricks");
        assertTagged(harness, "dirt", "grass_block");
        assertTagged(harness, "sand", "red_sand");
        assertTagged(harness, "copper", "oxidized_copper");
        assertTagged(harness, "copper_ores", "copper_ore");
        assertTagged(harness, "emerald_ores", "deepslate_emerald_ore");
        assertTagged(harness, "flowers", "dandelion");
        assertTagged(harness, "crops", "wheat");
        assertTagged(harness, "crops", "carrots");
        assertTagged(harness, "climbable", "ladder");
        assertTagged(harness, "lanterns", "soul_lantern");
        assertTagged(harness, "campfires", "campfire");
        assertTagged(harness, "anvil", "chipped_anvil");
        assertItemTagged(harness, "planks", "oak_planks");
        assertItemTagged(harness, "logs", "crimson_stem");
        assertItemTagged(harness, "wool", "green_wool");
        assertItemTagged(harness, "dyes", "magenta_dye");
        assertItemTagged(harness, "axes", "netherite_axe");
        assertItemTagged(harness, "hoes", "wooden_hoe");
        assertItemTagged(harness, "head_armor", "diamond_helmet");
        assertItemTagged(harness, "arrows", "arrow");
        assertItemTagged(harness, "seeds", "wheat_seeds");
    }

    private void craftingCookingAndStonecuttingCoverNewFamilies() {
        BaseTestHarness harness = BaseTestHarness.boot();
        CraftingResult planks = craft(harness, Map.of(0, "oak_log"));
        assertEquals(harness.id("oak_planks"), planks.recipeId());
        assertEquals(4, planks.result().count());
        assertEquals(64, planks.result().maxStackSize());

        CraftingGrid stairGrid = new CraftingGrid(3, 3);
        stairGrid.set(0, 0, ItemStack.of(harness.item("oak_planks"), 1));
        stairGrid.set(1, 0, ItemStack.of(harness.item("oak_planks"), 1));
        stairGrid.set(1, 1, ItemStack.of(harness.item("oak_planks"), 1));
        stairGrid.set(2, 0, ItemStack.of(harness.item("oak_planks"), 1));
        stairGrid.set(2, 1, ItemStack.of(harness.item("oak_planks"), 1));
        stairGrid.set(2, 2, ItemStack.of(harness.item("oak_planks"), 1));
        CraftingResult stairs = harness.recipes.find(stairGrid).orElseThrow();
        assertEquals(harness.id("oak_stairs"), stairs.recipeId());
        assertEquals(4, stairs.result().count());

        CraftingGrid woolGrid = new CraftingGrid(2, 2);
        woolGrid.set(0, 0, ItemStack.of(harness.item("string"), 1));
        woolGrid.set(0, 1, ItemStack.of(harness.item("string"), 1));
        woolGrid.set(1, 0, ItemStack.of(harness.item("string"), 1));
        woolGrid.set(1, 1, ItemStack.of(harness.item("string"), 1));
        assertEquals(harness.id("white_wool_from_string"),
                harness.recipes.find(woolGrid).orElseThrow().recipeId());

        CraftingGrid breadGrid = new CraftingGrid(3, 1);
        breadGrid.set(0, 0, ItemStack.of(harness.item("wheat"), 1));
        breadGrid.set(0, 1, ItemStack.of(harness.item("wheat"), 1));
        breadGrid.set(0, 2, ItemStack.of(harness.item("wheat"), 1));
        assertEquals(ContentIds.id(ContentIds.FARMING, "bread"),
                harness.recipes.find(breadGrid).orElseThrow().recipeId());

        var glazed = harness.recipes.findCooking(ItemStack.of(harness.item("white_terracotta"), 1),
                CookingMethod.SMELTING).orElseThrow();
        assertEquals(harness.id("white_glazed_terracotta"), glazed.recipeId());
        assertTrue(glazed.result().item() == harness.item("white_glazed_terracotta"));

        List<StonecuttingResult> cuts = harness.recipes.findStonecutting(
                ItemStack.of(harness.item("stone"), 1));
        assertTrue(cuts.stream().anyMatch(result -> result.recipeId().equals(harness.id("stone_slab_from_stone_stonecutting"))));
        assertTrue(cuts.stream().anyMatch(result -> result.recipeId().equals(harness.id("stone_stairs_from_stone_stonecutting"))));
        assertFalse(harness.recipes.findCooking(ItemStack.of(harness.item("diamond"), 1)).isPresent());
    }

    private void signAndBarrelBlockEntitiesSurviveSaveRoundTrip() throws IOException {
        BaseTestHarness harness = BaseTestHarness.boot();
        World world = harness.newWorld(909L);
        world.getOrCreateChunk(0, 0);
        BlockPos signPos = new BlockPos(8, 100, 8);
        world.setBlockState(signPos, harness.block("oak_sign").defaultState());
        var sign = world.createBlockEntity(ContentIds.base("sign"), signPos);
        assertInstanceOf(SignBlockEntity.class, sign);
        SignBlockEntity signEntity = (SignBlockEntity) sign;
        signEntity.setLines("Top", "Middle", "Bottom", "");
        signEntity.setColor("red");

        BlockPos barrelPos = new BlockPos(9, 100, 8);
        world.setBlockState(barrelPos, harness.block("barrel").defaultState());
        var barrel = world.createBlockEntity(ContentIds.base("barrel"), barrelPos);
        assertInstanceOf(ChestBlockEntity.class, barrel);
        ((ChestBlockEntity) barrel).inventoryOrThrow().setStack(0,
                ItemStack.of(harness.item("oak_planks"), 5));

        Path dir = Files.createDirectories(Path.of(".work", "base-sign-test"));
        Path file = dir.resolve("world.mvxw");
        BinaryWorldStorage storage = new BinaryWorldStorage();
        try {
            storage.save(world, file);
            World loaded = storage.load(file, harness.registries, harness.events,
                    new DefaultWorldPipeline(harness.events));
            var loadedSign = loaded.getBlockEntity(signPos).orElseThrow();
            assertInstanceOf(SignBlockEntity.class, loadedSign);
            SignBlockEntity restored = (SignBlockEntity) loadedSign;
            assertEquals("Top", restored.getLine(0));
            assertEquals("Middle", restored.getLine(1));
            assertEquals("Bottom", restored.getLine(2));
            assertEquals("red", restored.color());
            var loadedBarrel = loaded.getBlockEntity(barrelPos).orElseThrow();
            assertInstanceOf(ChestBlockEntity.class, loadedBarrel);
            assertEquals(5, ((ChestBlockEntity) loadedBarrel).inventoryOrThrow().getStack(0).count());
            assertTrue(loadedBarrel.inventoryOrThrow().getStack(0).item() == harness.item("oak_planks"));
        } finally {
            try (Stream<Path> walk = Files.walk(dir)) {
                walk.sorted(Comparator.reverseOrder()).forEach(path -> {
                    try {
                        Files.deleteIfExists(path);
                    } catch (IOException ignored) {
                        // 尽力清理.work 测试数据。
                    }
                });
            }
        }
    }

    private static CraftingResult craft(BaseTestHarness harness, Map<Integer, String> cells) {
        CraftingGrid grid = new CraftingGrid(3, 3);
        for (Map.Entry<Integer, String> entry : cells.entrySet()) {
            grid.set(entry.getKey() / 3, entry.getKey() % 3, ItemStack.of(harness.item(entry.getValue()), 1));
        }
        return harness.recipes.find(grid).orElseThrow();
    }

    private static void assertStateCount(BaseTestHarness harness, String path, int expected) {
        assertEquals(expected, harness.block(path).states().size(), path + " state count");
    }

    private static void assertTagged(BaseTestHarness harness, String tag, String blockPath) {
        TagKey<Block> key = TagKey.of(Registries.BLOCK, BaseMod.NAMESPACE, tag);
        assertTrue(harness.registries.tags().isTagged(key,
                dev.modvoxel.api.registry.RegistryKey.of(Registries.BLOCK, harness.id(blockPath))),
                blockPath + " should be in block tag " + tag);
    }

    private static void assertItemTagged(BaseTestHarness harness, String tag, String itemPath) {
        TagKey<Item> key = TagKey.of(Registries.ITEM, BaseMod.NAMESPACE, tag);
        assertTrue(harness.registries.tags().isTagged(key,
                dev.modvoxel.api.registry.RegistryKey.of(Registries.ITEM, harness.id(itemPath))),
                itemPath + " should be in item tag " + tag);
    }
}
