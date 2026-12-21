package dev.modvoxel.mods.deepfreeze;

import dev.modvoxel.mods.base.BaseTestHarness;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Biome;
import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.BlockEntityType;
import dev.modvoxel.api.content.BlockProperty;
import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.content.Dimension;
import dev.modvoxel.api.content.EntityType;
import dev.modvoxel.api.content.Item;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.content.LootTable;
import dev.modvoxel.api.content.MobEffect;
import dev.modvoxel.api.math.Direction;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.api.registry.RegistryKey;
import dev.modvoxel.engine.crafting.CraftingGrid;
import dev.modvoxel.engine.crafting.CraftingResult;
import dev.modvoxel.engine.loot.LootTableRoller;
import dev.modvoxel.engine.math.DeterministicRandom;
import dev.modvoxel.mods.deepfreeze.DeepFreezeContent;
import dev.modvoxel.mods.deepfreeze.JukeboxSong;
import dev.modvoxel.mods.deepfreeze.SulfurCubeArchetype;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DeepFreezeContentTest {

    private static final List<String> NEW_BLOCKS = List.of(
            "brittle_ice", "ice_crystal", "icicle",
            "packed_ice_bricks", "packed_ice_brick_slab", "packed_ice_brick_stairs",
            "packed_ice_brick_wall", "chiseled_packed_ice",
            "snow_bricks", "snow_brick_slab", "snow_brick_stairs", "snow_brick_wall",
            "calcite_pillar", "calcite_slab", "calcite_stairs", "calcite_wall",
            "polished_calcite", "polished_calcite_slab", "polished_calcite_stairs",
            "polished_calcite_wall", "polished_calcite_bricks", "polished_calcite_brick_slab",
            "polished_calcite_brick_stairs", "polished_calcite_brick_wall", "chiseled_soulshale");

    private static final List<String> NEW_RECIPES = List.of(
            "packed_ice_bricks", "packed_ice_brick_slab", "packed_ice_brick_stairs",
            "packed_ice_brick_wall", "chiseled_packed_ice",
            "snow_bricks", "snow_brick_slab", "snow_brick_stairs", "snow_brick_wall",
            "polished_calcite", "polished_calcite_slab", "polished_calcite_stairs",
            "polished_calcite_wall", "polished_calcite_bricks", "polished_calcite_brick_slab",
            "polished_calcite_brick_stairs", "polished_calcite_brick_wall",
            "calcite_pillar", "calcite_slab", "calcite_stairs", "calcite_wall",
            "chiseled_soulshale", "jukebox", "disc_chest");

    @Test
    void registersDeepFreezeContentFamiliesAndRuntimeData() {
        registersDeepFreezeBlocksItemsLootTagsAndProperties();
        registersEffectsEntitiesArchetypesBiomesAndBlockEntities();
    }

    void telemetryDataEntriesIncludeFreezingParticlePotionsAndProgress() {
        BaseTestHarness harness = BaseTestHarness.boot();
        assertTrue(harness.registries.registry(Registries.PARTICLE)
                .contains(dev.modvoxel.api.ResourceLocation.of("modvoxel.deepfreeze", "freezing")));
        assertTrue(harness.registries.registry(DeepFreezeContent.POTION_ENTRY)
                .contains(dev.modvoxel.api.ResourceLocation.of("modvoxel.deepfreeze", "freezing")));
        assertTrue(harness.registries.registry(DeepFreezeContent.POTION_ENTRY)
                .contains(dev.modvoxel.api.ResourceLocation.of("modvoxel.deepfreeze", "long_freezing")));
        assertTrue(harness.registries.registry(DeepFreezeContent.PROGRESS_ENTRY)
                .contains(dev.modvoxel.api.ResourceLocation.of("modvoxel.deepfreeze", "what_goes_around_comes_around")));
        assertTrue(harness.registries.registry(Registries.ITEM)
                .contains(dev.modvoxel.api.ResourceLocation.of("modvoxel.farming", "rotten_flesh")));
    }

    private void registersDeepFreezeBlocksItemsLootTagsAndProperties() {
        BaseTestHarness harness = BaseTestHarness.boot();
        DeepFreezeContent content = new DeepFreezeContent();
        Registry<Block> blocks = harness.registries.registry(Registries.BLOCK);
        Registry<Item> items = harness.registries.registry(Registries.ITEM);
        Registry<LootTable> lootTables = harness.registries.registry(Registries.LOOT_TABLE);

        for (String path : NEW_BLOCKS) {
            ResourceLocation blockId = harness.id(path);
            assertTrue(blocks.contains(blockId), "missing Deep Freeze block " + blockId);
            Block block = blocks.getOrThrow(blockId);
            assertTrue(items.contains(blockId), "missing block item " + blockId);
            Item item = items.getOrThrow(blockId);
            assertEquals(blockId, item.settings().placeableBlock().orElseThrow());
            ResourceLocation lootId = block.settings().lootTable().orElseThrow();
            assertEquals(harness.id("blocks/" + path), lootId);
            assertTrue(lootTables.contains(lootId), "missing loot table " + lootId);
            if ("brittle_ice".equals(path)) {
                assertTrue(LootTableRoller.roll(
                        lootTables.getOrThrow(lootId), harness.registries, new DeterministicRandom(1L)).isEmpty());
            } else {
                List<ItemStack> rolled = LootTableRoller.roll(
                        lootTables.getOrThrow(lootId), harness.registries, new DeterministicRandom(1L));
                assertEquals(1, rolled.size());
                assertSame(item, rolled.get(0).item());
            }
        }

        Block brittleIce = blocks.getOrThrow(harness.id("brittle_ice"));
        assertEquals(4, brittleIce.states().size());
        assertEquals(2, brittleIce.stateWith(Map.of("crack", 2)).values().get("crack"));

        Block iceCrystal = blocks.getOrThrow(harness.id("ice_crystal"));
        assertEquals(4, iceCrystal.settings().lightEmission());
        assertEquals(6, iceCrystal.states().size());
        BlockState crystalDefault = iceCrystal.defaultState();
        assertEquals(Direction.UP, crystalDefault.values().get("facing"));

        Block icicle = blocks.getOrThrow(harness.id("icicle"));
        assertEquals(18, icicle.states().size());
        assertEquals(DeepFreezeContent.IciclePart.BASE, icicle.defaultState().values().get("part"));
        assertEquals(Direction.DOWN, icicle.defaultState().values().get("facing"));
        assertNotNull(icicle.stateWith(Map.of("part", DeepFreezeContent.IciclePart.MIDDLE,
                "facing", Direction.NORTH)));

        for (String slab : List.of("packed_ice_brick_slab", "snow_brick_slab", "calcite_slab",
                "polished_calcite_slab", "polished_calcite_brick_slab")) {
            assertEquals(3, blocks.getOrThrow(harness.id(slab)).states().size(), slab);
        }
        for (String stairs : List.of("packed_ice_brick_stairs", "snow_brick_stairs", "calcite_stairs",
                "polished_calcite_stairs", "polished_calcite_brick_stairs")) {
            assertEquals(12, blocks.getOrThrow(harness.id(stairs)).states().size(), stairs);
        }
        for (String wall : List.of("packed_ice_brick_wall", "snow_brick_wall", "calcite_wall",
                "polished_calcite_wall", "polished_calcite_brick_wall")) {
            assertEquals(2, blocks.getOrThrow(harness.id(wall)).states().size(), wall);
        }
        assertEquals(3, blocks.getOrThrow(harness.id("calcite_pillar")).states().size());

        // 代表性家庭所需的工具。
        assertEquals(dev.modvoxel.api.content.ToolClass.PICKAXE,
                blocks.getOrThrow(harness.id("packed_ice_bricks")).settings().requiredTool().orElseThrow());
        assertEquals(dev.modvoxel.api.content.ToolClass.SHOVEL,
                blocks.getOrThrow(harness.id("snow_bricks")).settings().requiredTool().orElseThrow());
        assertEquals(dev.modvoxel.api.content.ToolClass.PICKAXE,
                blocks.getOrThrow(harness.id("polished_calcite")).settings().requiredTool().orElseThrow());

        // 特别物品。
        Item iceBall = harness.get(Registries.ITEM, content.iceBall);
        assertEquals(16, iceBall.maxStackSize());
        Item disc = harness.get(Registries.ITEM, content.musicDiscFlurry);
        assertEquals(1, disc.maxStackSize());
        Item spawnEgg = harness.get(Registries.ITEM, content.frostbiteSpawnEgg);
        assertEquals(harness.id("frostbite"), spawnEgg.settings().spawnEntity().orElseThrow());
        assertTrue(items.contains(harness.id("rotten_flesh")));

        // 标签。
        assertTrue(tagContains(harness, DeepFreezeContent.TAG_ICE, "brittle_ice", "packed_ice_bricks"));
        assertTrue(tagContains(harness, DeepFreezeContent.TAG_FACE_OCCLUDING_ICE_BLOCKS, "brittle_ice"));
        assertTrue(tagContains(harness, DeepFreezeContent.TAG_MELTS_ICICLE_ABOVE, "torch"));
        assertTrue(tagContains(harness, DeepFreezeContent.TAG_JUKEBOX_CONTAINERS, "disc_chest"));
        assertTrue(tagContains(harness, DeepFreezeContent.TAG_TRIGGERS_AMBIENT_ICE_CRYSTAL_SOUNDS, "packed_ice"));
        assertTrue(tagContains(harness, DeepFreezeContent.TAG_ICE_CAVE_ORE_REPLACEABLES, "calcite", "stone"));

        RegistryKey<Item> discKey = harness.registries.registry(Registries.ITEM)
                .keyOfOrThrow(harness.get(Registries.ITEM, content.musicDiscFlurry));
        assertTrue(harness.registries.tags().isTagged(DeepFreezeContent.TAG_MUSIC_DISCS, discKey));
        RegistryKey<Item> packedIceItemKey = harness.registries.registry(Registries.ITEM)
                .keyOfOrThrow(harness.item("packed_ice"));
        assertTrue(harness.registries.tags().isTagged(
                DeepFreezeContent.TAG_SULFUR_CUBE_ARCHETYPE_COLD, packedIceItemKey));
    }

    private static boolean tagContains(
            BaseTestHarness harness, dev.modvoxel.api.registry.TagKey<Block> tag, String... blockPaths) {
        Registry<Block> blocks = harness.registries.registry(Registries.BLOCK);
        for (String path : blockPaths) {
            Block block = blocks.getOrThrow(harness.id(path));
            if (!harness.registries.tags().isTagged(tag, blocks.keyOfOrThrow(block))) {
                return false;
            }
        }
        return true;
    }

    private void registersEffectsEntitiesArchetypesBiomesAndBlockEntities() {
        BaseTestHarness harness = BaseTestHarness.boot();
        DeepFreezeContent content = new DeepFreezeContent();

        Registry<dev.modvoxel.api.content.MobEffect> effects = harness.registries.registry(Registries.MOB_EFFECT);
        MobEffect freezing = harness.get(Registries.MOB_EFFECT, content.freezing);
        assertFalse(freezing.settings().beneficial());
        assertEquals(0, freezing.settings().maxAmplifier());
        assertNotEquals(dev.modvoxel.api.gameplay.MobEffectBehavior.NONE, freezing.behavior());
        assertEquals("FreezingBehavior", freezing.behavior().getClass().getSimpleName());
        assertTrue(effects.contains(content.freezing.location()));

        EntityType frostbite = harness.get(Registries.ENTITY_TYPE, content.frostbite);
        assertEquals(24.0, frostbite.settings().maxHealth());
        assertEquals(0.6, frostbite.settings().width());
        assertEquals(1.95, frostbite.settings().height());
        assertEquals(0.21, frostbite.settings().movementSpeed());
        assertEquals(3.0, frostbite.settings().attackDamage());
        assertEquals(2.0, frostbite.settings().rangedDamage());
        assertEquals(30, frostbite.settings().rangedIntervalTicks());
        assertTrue(harness.registries.registry(Registries.ENTITY_TYPE).contains(harness.id("ice_ball")));
        RegistryKey<EntityType> frostbiteKey = harness.registries.registry(Registries.ENTITY_TYPE)
                .keyOfOrThrow(frostbite);
        assertTrue(harness.registries.tags().isTagged(DeepFreezeContent.TAG_FREEZE_IMMUNE, frostbiteKey));
        assertTrue(harness.registries.tags().isTagged(
                DeepFreezeContent.TAG_DOES_NOT_BREAK_BRITTLE_ICE, frostbiteKey));

        Registry<BlockEntityType> blockEntityTypes = harness.registries.registry(Registries.BLOCK_ENTITY_TYPE);
        BlockEntityType jukeboxType = blockEntityTypes.getOrThrow(content.jukeboxBlockEntity.location());
        assertTrue(jukeboxType.settings().ticking());
        assertEquals(1, jukeboxType.settings().inventorySlots());
        BlockEntityType chestType = blockEntityTypes.getOrThrow(content.discChestBlockEntity.location());
        assertFalse(chestType.settings().ticking());
        assertEquals(27, chestType.settings().inventorySlots());
        Block jukebox = harness.get(Registries.BLOCK, content.jukebox);
        Block discChest = harness.get(Registries.BLOCK, content.discChest);
        assertEquals(content.jukeboxBlockEntity.location(), jukebox.settings().blockEntityType().orElseThrow());
        assertEquals(content.discChestBlockEntity.location(), discChest.settings().blockEntityType().orElseThrow());

        Biome coldPeaks = harness.get(Registries.BIOME, content.coldPeaks);
        assertEquals(-0.5, coldPeaks.settings().temperature());
        Biome iceCaves = harness.get(Registries.BIOME, content.iceCaves);
        assertEquals(0.0, iceCaves.settings().temperature());
        assertEquals(0x14559B, iceCaves.settings().fogColor());
        Dimension starter = harness.get(Registries.DIMENSION,
                RegistryKey.of(Registries.DIMENSION, harness.id("starter")));
        assertEquals(harness.id("meadow"), starter.settings().defaultBiome());

        JukeboxSong flurry = harness.registries.registry(DeepFreezeContent.JUKEBOX_SONG)
                .getOrThrow(content.flurrySong.location());
        assertEquals(1200, flurry.lengthTicks());
        assertEquals(7, flurry.comparatorOutput());
        SulfurCubeArchetype cold = harness.registries.registry(DeepFreezeContent.SULFUR_CUBE_ARCHETYPE)
                .getOrThrow(content.coldArchetype.location());
        assertTrue(cold.replacesWaterWithFrostedIce());
        assertEquals(0.6, cold.movementFriction());
        assertEquals(DeepFreezeContent.TAG_SULFUR_CUBE_ARCHETYPE_COLD, cold.absorbableItems());
    }

    @Test
    void recipesCraftAllFamiliesAndContainers() {
        BaseTestHarness harness = BaseTestHarness.boot();
        Registry<dev.modvoxel.api.content.Recipe> recipeRegistry = harness.registries.registry(Registries.RECIPE);
        for (String recipe : NEW_RECIPES) {
            assertTrue(recipeRegistry.contains(harness.id(recipe)), "missing recipe " + recipe);
        }

        // 2x2 包装冰 -> 4 包装冰积木。
        CraftingResult bricks = craft2x2(harness, "packed_ice", "packed_ice", "packed_ice", "packed_ice");
        assertEquals(harness.id("packed_ice_bricks"), bricks.recipeId());
        assertSame(harness.item("packed_ice_bricks"), bricks.result().item());
        assertEquals(4, bricks.result().count());

        // 2x2 雪方块 -> 4 块雪砖。
        CraftingResult snowBricks = craft2x2(harness, "snow_block", "snow_block", "snow_block", "snow_block");
        assertEquals(harness.id("snow_bricks"), snowBricks.recipeId());
        assertEquals(4, snowBricks.result().count());

        // 2x2 方解石 -> 4 块抛光方解石 -> 2x2 -> 4 块抛光方解石砖。
        CraftingResult polished = craft2x2(harness, "calcite", "calcite", "calcite", "calcite");
        assertEquals(harness.id("polished_calcite"), polished.recipeId());
        assertEquals(4, polished.result().count());
        CraftingResult calciteBricks = craft2x2(harness, "polished_calcite", "polished_calcite",
                "polished_calcite", "polished_calcite");
        assertEquals(harness.id("polished_calcite_bricks"), calciteBricks.recipeId());
        assertEquals(4, calciteBricks.result().count());

        CraftingGrid grid = new CraftingGrid(3, 3);
        for (int column = 0; column < 3; column++) {
            grid.set(0, column, ItemStack.of(harness.get(Registries.ITEM,
                    RegistryKey.of(Registries.ITEM, harness.id("packed_ice_bricks"))), 1));
        }
        CraftingResult slab = harness.recipes.craft(grid).orElseThrow();
        assertEquals(harness.id("packed_ice_brick_slab"), slab.recipeId());
        assertEquals(6, slab.result().count());

        grid.set(0, 0, ItemStack.of(harness.get(Registries.ITEM,
                RegistryKey.of(Registries.ITEM, harness.id("packed_ice_brick_slab"))), 1));
        grid.set(1, 0, ItemStack.of(harness.get(Registries.ITEM,
                RegistryKey.of(Registries.ITEM, harness.id("packed_ice_brick_slab"))), 1));
        CraftingResult chiseled = harness.recipes.craft(grid).orElseThrow();
        assertEquals(harness.id("chiseled_packed_ice"), chiseled.recipeId());
        assertEquals(1, chiseled.result().count());

        // 楼梯和墙壁布局为雪砖。
        Item snowBrickItem = harness.get(Registries.ITEM,
                RegistryKey.of(Registries.ITEM, harness.id("snow_bricks")));
        grid.set(0, 0, ItemStack.of(snowBrickItem, 1));
        grid.set(1, 0, ItemStack.of(snowBrickItem, 1));
        grid.set(1, 1, ItemStack.of(snowBrickItem, 1));
        grid.set(2, 0, ItemStack.of(snowBrickItem, 1));
        grid.set(2, 1, ItemStack.of(snowBrickItem, 1));
        grid.set(2, 2, ItemStack.of(snowBrickItem, 1));
        CraftingResult stairs = harness.recipes.craft(grid).orElseThrow();
        assertEquals(harness.id("snow_brick_stairs"), stairs.recipeId());
        assertEquals(4, stairs.result().count());

        for (int row = 0; row < 2; row++) {
            for (int column = 0; column < 3; column++) {
                grid.set(row, column, ItemStack.of(snowBrickItem, 1));
            }
        }
        CraftingResult wall = harness.recipes.craft(grid).orElseThrow();
        assertEquals(harness.id("snow_brick_wall"), wall.recipeId());
        assertEquals(6, wall.result().count());

        // 垂直配方：方解石柱产出两个。
        Item calciteItem = harness.get(Registries.ITEM,
                RegistryKey.of(Registries.ITEM, harness.id("calcite")));
        grid.set(0, 0, ItemStack.of(calciteItem, 1));
        grid.set(1, 0, ItemStack.of(calciteItem, 1));
        CraftingResult pillar = harness.recipes.craft(grid).orElseThrow();
        assertEquals(harness.id("calcite_pillar"), pillar.recipeId());
        assertEquals(2, pillar.result().count());

        // 自动点唱机和光盘柜配方使用木板和棍子。
        Item planks = harness.get(Registries.ITEM,
                RegistryKey.of(Registries.ITEM, harness.id("oak_planks")));
        Item stick = harness.get(Registries.ITEM, RegistryKey.of(Registries.ITEM, harness.id("stick")));
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 3; column++) {
                ItemStack ingredient = row == 1 && column == 1
                        ? ItemStack.of(stick, 1) : ItemStack.of(planks, 1);
                grid.set(row, column, ingredient);
            }
        }
        CraftingResult jukebox = harness.recipes.craft(grid).orElseThrow();
        assertEquals(harness.id("jukebox"), jukebox.recipeId());
        assertEquals(1, jukebox.result().count());

        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 3; column++) {
                if (row == 1 && column == 1) {
                    continue;
                }
                grid.set(row, column, ItemStack.of(planks, 1));
            }
        }
        CraftingResult chest = harness.recipes.craft(grid).orElseThrow();
        assertEquals(harness.id("chest"), chest.recipeId());
        assertEquals(1, chest.result().count());

        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 3; column++) {
                if (row == 1 && column == 1) {
                    continue;
                }
                grid.set(row, column, ItemStack.of(planks, 1));
            }
        }
        grid.set(1, 1, ItemStack.of(harness.item("music_disc_flurry"), 1));
        CraftingResult discChest = harness.recipes.craft(grid).orElseThrow();
        assertEquals(harness.id("disc_chest"), discChest.recipeId());
        assertEquals(1, discChest.result().count());
    }

    private static CraftingResult craft2x2(
            BaseTestHarness harness, String itemA, String itemB, String itemC, String itemD) {
        CraftingGrid grid = new CraftingGrid(2, 2);
        String[] paths = {itemA, itemB, itemC, itemD};
        for (int index = 0; index < 4; index++) {
            Item item = harness.get(Registries.ITEM, RegistryKey.of(Registries.ITEM, harness.id(paths[index])));
            grid.set(index / 2, index % 2, ItemStack.of(item, 1));
        }
        return harness.recipes.craft(grid).orElseThrow();
    }
}
