package dev.modvoxel.mods.base;

import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.BlockEntityType;
import dev.modvoxel.api.content.CookingMethod;
import dev.modvoxel.api.content.CookingRecipe;
import dev.modvoxel.api.content.EquipmentSlot;
import dev.modvoxel.api.content.Item;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.content.LootTable;
import dev.modvoxel.api.content.StonecuttingRecipe;
import dev.modvoxel.api.content.ToolClass;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.api.registry.RegistryKey;
import dev.modvoxel.mods.kit.ContentIds;
import dev.modvoxel.engine.action.BlockActions;
import dev.modvoxel.engine.block.ChestBlockEntity;
import dev.modvoxel.engine.block.FurnaceBlockEntity;
import dev.modvoxel.engine.crafting.CookingResult;
import dev.modvoxel.engine.crafting.CraftingGrid;
import dev.modvoxel.engine.crafting.CraftingResult;
import dev.modvoxel.engine.crafting.StonecuttingResult;
import dev.modvoxel.engine.entity.Entity;
import dev.modvoxel.engine.entity.Equipment;
import dev.modvoxel.engine.inventory.Inventory;
import dev.modvoxel.engine.loot.LootTableRoller;
import dev.modvoxel.engine.math.DeterministicRandom;
import dev.modvoxel.engine.survival.Consumables;
import dev.modvoxel.engine.world.World;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ExpandedContentTest {

    private static final List<String> ORE_NAMES = List.of(
            "coal_ore", "iron_ore", "copper_ore", "gold_ore", "diamond_ore", "redstone_ore", "lapis_ore");

    @Test
    void expandedContentRegistersCraftsAndRunsSurvivalFeatures() {
        registersExpandedContentCountsOresFoodsEquipmentAndTags();
        cookingStonecuttingAndStationRecipesMatch();
        stationsEquipArmorAndFoodsWorkInsideBaseWorld();
    }

    private void registersExpandedContentCountsOresFoodsEquipmentAndTags() {
        BaseTestHarness harness = BaseTestHarness.boot();
        Registry<Block> blocks = harness.registries.registry(Registries.BLOCK);
        Registry<Item> items = harness.registries.registry(Registries.ITEM);
        assertTrue(harness.registries.registry(Registries.ENTITY_TYPE).contains(harness.id("item")));
        assertTrue(blocks.contains(harness.id("cobblestone")));
        assertTrue(blocks.contains(harness.id("deepslate")));
        assertTrue(blocks.contains(harness.id("chest")));
        assertTrue(blocks.contains(harness.id("furnace")));

        List<String> expectedDrops = List.of("coal", "raw_iron", "raw_copper", "raw_gold",
                "diamond", "redstone", "lapis_lazuli");
        for (int index = 0; index < ORE_NAMES.size(); index++) {
            String stoneOre = ORE_NAMES.get(index);
            String deepslateOre = "deepslate_" + stoneOre;
            for (String path : List.of(stoneOre, deepslateOre)) {
                Block block = harness.block(path);
                assertEquals(ToolClass.PICKAXE, block.settings().requiredTool().orElseThrow());
                assertTrue(items.contains(harness.id(path)));
                LootTable table = harness.registries.registry(Registries.LOOT_TABLE)
                        .getOrThrow(block.settings().lootTable().orElseThrow());
                List<ItemStack> rolled = LootTableRoller.roll(table, harness.registries, new DeterministicRandom(3L));
                assertEquals(1, rolled.size());
                assertSame(harness.item(expectedDrops.get(index)), rolled.get(0).item(), path);
            }
        }
        assertEquals(18, harness.registries.tags().members(ContentIds.ORES).size());
        assertEquals(8, harness.registries.tags().members(ContentIds.STONE_ORES).size());
        assertEquals(8, harness.registries.tags().members(ContentIds.DEEPSLATE_ORES).size());
        assertEquals(210, harness.registries.tags().members(ContentIds.FUELS).size());

        assertEquals(1600, harness.item("coal").settings().fuelTicks());
        assertEquals(1600, harness.item("charcoal").settings().fuelTicks());
        assertEquals(300, harness.item("oak_log").settings().fuelTicks());
        assertEquals(300, harness.item("oak_planks").settings().fuelTicks());
        assertEquals(100, harness.item("stick").settings().fuelTicks());

        assertFood(harness.item("apple"), 4, 2.4f, 32);
        assertFood(harness.item("bread"), 5, 6.0f, 32);
        assertFood(harness.item("beef"), 3, 1.8f, 32);
        assertFood(harness.item("cooked_beef"), 8, 12.8f, 32);

        assertArmor(harness, "iron", "helmet", EquipmentSlot.HEAD, 2, 165);
        assertArmor(harness, "iron", "chestplate", EquipmentSlot.CHEST, 6, 240);
        assertArmor(harness, "iron", "leggings", EquipmentSlot.LEGS, 5, 225);
        assertArmor(harness, "iron", "boots", EquipmentSlot.FEET, 2, 195);
        assertArmor(harness, "copper", "helmet", EquipmentSlot.HEAD, 2, 100);
        assertArmor(harness, "copper", "chestplate", EquipmentSlot.CHEST, 5, 140);
        assertArmor(harness, "copper", "leggings", EquipmentSlot.LEGS, 4, 125);
        assertArmor(harness, "copper", "boots", EquipmentSlot.FEET, 1, 90);
        for (String material : List.of("iron", "copper")) {
            assertEquals(ToolClass.PICKAXE,
                    harness.item(material + "_pickaxe").settings().tool().orElseThrow().toolClass());
            assertEquals(ToolClass.SWORD,
                    harness.item(material + "_sword").settings().tool().orElseThrow().toolClass());
            assertEquals(ToolClass.AXE,
                    harness.item(material + "_axe").settings().tool().orElseThrow().toolClass());
            assertEquals(ToolClass.SHOVEL,
                    harness.item(material + "_shovel").settings().tool().orElseThrow().toolClass());
        }
        Item helmet = harness.item("iron_helmet");
        RegistryKey<Item> helmetKey = items.keyOfOrThrow(helmet);
        assertTrue(harness.registries.tags().isTagged(EquipmentSlot.HEAD.tag(), helmetKey));

        BlockEntityType chestType = harness.registries.registry(Registries.BLOCK_ENTITY_TYPE)
                .getOrThrow(ContentIds.base("chest"));
        BlockEntityType furnaceType = harness.registries.registry(Registries.BLOCK_ENTITY_TYPE)
                .getOrThrow(ContentIds.base("furnace"));
        assertEquals(27, chestType.settings().inventorySlots());
        assertFalse(chestType.settings().ticking());
        assertEquals(3, furnaceType.settings().inventorySlots());
        assertTrue(furnaceType.settings().ticking());
    }

    private static void assertFood(Item item, int nutrition, float saturation, int useDuration) {
        assertTrue(item.settings().isConsumable());
        assertEquals(nutrition, item.settings().nutrition());
        assertEquals(saturation, item.settings().saturation());
        assertEquals(useDuration, item.settings().useDurationTicks());
    }

    private static void assertArmor(
            BaseTestHarness harness,
            String material,
            String piece,
            EquipmentSlot slot,
            int points,
            int durability) {
        Item item = harness.item(material + "_" + piece);
        assertEquals(slot, item.settings().equipmentSlot().orElseThrow());
        assertEquals(points, item.settings().armorPoints());
        assertEquals(0.0, item.settings().armorToughness());
        assertEquals(durability, item.maxDamage());
        assertEquals(1, item.maxStackSize());
        RegistryKey<Item> key = harness.registries.registry(Registries.ITEM).keyOfOrThrow(item);
        assertTrue(harness.registries.tags().isTagged(slot.tag(), key));
    }

    private void cookingStonecuttingAndStationRecipesMatch() {
        BaseTestHarness harness = BaseTestHarness.boot();
        assertEquals(57, harness.recipes.cookingRecipeCount());
        assertEquals(109, harness.recipes.stonecuttingRecipeCount());

        CookingResult rawIron = harness.recipes.findCooking(ItemStack.of(harness.item("raw_iron"), 1)).orElseThrow();
        assertEquals(harness.id("smelt_raw_iron"), rawIron.recipeId());
        assertEquals(200, rawIron.cookTicks());
        assertEquals(CookingMethod.SMELTING, rawIron.method());
        assertSame(harness.item("iron_ingot"), rawIron.result().item());

        CookingResult ironOre = harness.recipes.findCooking(
                ItemStack.of(harness.item("iron_ore"), 1), CookingMethod.SMELTING).orElseThrow();
        assertEquals(harness.id("smelt_iron_ore"), ironOre.recipeId());
        CookingResult blast = harness.recipes.findCooking(
                ItemStack.of(harness.item("iron_ore"), 1), CookingMethod.BLASTING).orElseThrow();
        assertEquals(harness.id("blast_iron_ore"), blast.recipeId());
        assertEquals(100, blast.cookTicks());
        assertEquals(harness.id("smoke_beef"), harness.recipes.findCooking(
                ItemStack.of(harness.item("beef"), 1), CookingMethod.SMOKING).orElseThrow().recipeId());
        assertSame(harness.item("cooked_beef"), harness.recipes.findCooking(
                ItemStack.of(harness.item("beef"), 1)).orElseThrow().result().item());
        assertSame(harness.item("glass"), harness.recipes.findCooking(
                ItemStack.of(harness.item("sand"), 1)).orElseThrow().result().item());
        assertSame(harness.item("stone"), harness.recipes.findCooking(
                ItemStack.of(harness.item("cobblestone"), 1)).orElseThrow().result().item());
        assertSame(harness.item("charcoal"), harness.recipes.findCooking(
                ItemStack.of(harness.item("oak_log"), 1)).orElseThrow().result().item());

        List<StonecuttingResult> packedIceCuts = harness.recipes.findStonecutting(
                ItemStack.of(harness.item("packed_ice_bricks"), 1));
        assertEquals(List.of(
                        harness.id("stonecut_packed_ice_bricks_chiseled"),
                        harness.id("stonecut_packed_ice_bricks_slab"),
                        harness.id("stonecut_packed_ice_bricks_stairs"),
                        harness.id("stonecut_packed_ice_bricks_wall")),
                packedIceCuts.stream().map(StonecuttingResult::recipeId).toList());
        assertEquals(1, packedIceCuts.get(0).result().count());
        assertEquals(2, packedIceCuts.get(1).result().count());
        assertSame(harness.item("packed_ice_brick_slab"), packedIceCuts.get(1).result().item());
        assertEquals(12, harness.recipes.findStonecutting(ItemStack.of(harness.item("calcite"), 1)).size());
        assertEquals(4, harness.recipes.findStonecutting(
                ItemStack.of(harness.item("polished_calcite"), 1)).size());
        assertEquals(3, harness.recipes.findStonecutting(
                ItemStack.of(harness.item("polished_calcite_bricks"), 1)).size());
        assertTrue(harness.recipes.findStonecutting(
                ItemStack.of(harness.item("stone"), 1)).stream()
                .anyMatch(cut -> cut.recipeId().equals(harness.id("stone_slab_from_stone_stonecutting"))));

        CraftingGrid grid = new CraftingGrid(3, 3);
        Item planks = harness.item("oak_planks");
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 3; column++) {
                if (row == 1 && column == 1) {
                    continue;
                }
                grid.set(row, column, ItemStack.of(planks, 1));
            }
        }
        CraftingResult chest = harness.recipes.craft(grid).orElseThrow();
        assertEquals(ContentIds.id(ContentIds.WORKSTATIONS, "chest"), chest.recipeId());
        assertSame(harness.item("chest"), chest.result().item());

        Item cobblestone = harness.item("cobblestone");
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 3; column++) {
                if (row == 1 && column == 1) {
                    continue;
                }
                grid.set(row, column, ItemStack.of(cobblestone, 1));
            }
        }
        CraftingResult furnace = harness.recipes.craft(grid).orElseThrow();
        assertEquals(ContentIds.id(ContentIds.WORKSTATIONS, "furnace"), furnace.recipeId());
        assertSame(harness.item("furnace"), furnace.result().item());

        Item ironIngot = harness.item("iron_ingot");
        Item stick = harness.item("stick");
        grid.set(0, 0, ItemStack.of(ironIngot, 1));
        grid.set(1, 0, ItemStack.of(ironIngot, 1));
        grid.set(2, 0, ItemStack.of(stick, 1));
        CraftingResult sword = harness.recipes.craft(grid).orElseThrow();
        assertEquals(harness.id("iron_sword"), sword.recipeId());
        assertSame(harness.item("iron_sword"), sword.result().item());

        Item copperIngot = harness.item("copper_ingot");
        grid.set(0, 0, ItemStack.of(copperIngot, 1));
        grid.set(0, 1, ItemStack.of(copperIngot, 1));
        grid.set(0, 2, ItemStack.of(copperIngot, 1));
        grid.set(1, 0, ItemStack.of(copperIngot, 1));
        grid.set(1, 2, ItemStack.of(copperIngot, 1));
        CraftingResult helmet = harness.recipes.craft(grid).orElseThrow();
        assertEquals(harness.id("copper_helmet"), helmet.recipeId());
        assertSame(harness.item("copper_helmet"), helmet.result().item());
    }

    private void stationsEquipArmorAndFoodsWorkInsideBaseWorld() {
        BaseTestHarness harness = BaseTestHarness.boot();
        World world = harness.newWorld(99L);
        BlockPos furnacePos = new BlockPos(2, 100, 2);
        BlockPos chestPos = new BlockPos(4, 100, 4);
        Inventory placer = new Inventory(2);
        placer.setStack(0, ItemStack.of(harness.item("furnace"), 1));
        placer.setStack(1, ItemStack.of(harness.item("chest"), 1));
        assertTrue(BlockActions.tryPlace(world, harness.events, placer, 0, furnacePos));
        assertTrue(BlockActions.tryPlace(world, harness.events, placer, 1, chestPos));
        FurnaceBlockEntity furnace = assertInstanceOf(
                FurnaceBlockEntity.class, world.getBlockEntity(furnacePos).orElseThrow());
        assertInstanceOf(ChestBlockEntity.class, world.getBlockEntity(chestPos).orElseThrow());
        furnace.inventoryOrThrow().setStack(FurnaceBlockEntity.SLOT_INPUT,
                ItemStack.of(harness.item("raw_iron"), 1));
        furnace.inventoryOrThrow().setStack(FurnaceBlockEntity.SLOT_FUEL,
                ItemStack.of(harness.item("coal"), 1));
        BaseTestHarness.tick(world, 200);
        assertEquals(1, furnace.inventoryOrThrow().getStack(FurnaceBlockEntity.SLOT_OUTPUT).count());
        assertSame(harness.item("iron_ingot"),
                furnace.inventoryOrThrow().getStack(FurnaceBlockEntity.SLOT_OUTPUT).item());
        assertEquals(1400, furnace.burnTimeRemaining());

        Entity entity = new Entity(world.allocateEntityId(), harness.registries.registry(Registries.ENTITY_TYPE)
                .getOrThrow(harness.id("drift_cube")), new Vec3(0.0, 110.0, 0.0));
        world.addEntity(entity);
        assertTrue(Equipment.equip(world, entity, EquipmentSlot.CHEST,
                ItemStack.of(harness.item("iron_chestplate"), 1)));
        assertTrue(Equipment.equip(world, entity, EquipmentSlot.HEAD,
                ItemStack.of(harness.item("iron_helmet"), 1)));
        assertTrue(Equipment.equip(world, entity, EquipmentSlot.FEET,
                ItemStack.of(harness.item("copper_boots"), 1)));
        assertFalse(Equipment.equip(world, entity, EquipmentSlot.HEAD,
                ItemStack.of(harness.item("iron_boots"), 1)));

        entity.setFoodLevel(10);
        entity.setSaturation(0.0f);
        Inventory player = new Inventory(1);
        player.setStack(0, ItemStack.of(harness.item("cooked_beef"), 2));
        Consumables.ConsumableUse use = Consumables.begin(world, entity, player.getStack(0));
        for (int tick = 0; tick < 31; tick++) {
            assertEquals(Consumables.ConsumeStatus.IN_PROGRESS, use.tick(player, 0));
        }
        assertEquals(Consumables.ConsumeStatus.CONSUMED, use.tick(player, 0));
        assertEquals(18, entity.foodLevel());
        assertEquals(12.8f, entity.saturation(), 1.0e-6f);
        assertEquals(1, player.getStack(0).count());
    }
}
