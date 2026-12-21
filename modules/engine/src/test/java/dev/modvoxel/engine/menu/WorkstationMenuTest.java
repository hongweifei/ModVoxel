package dev.modvoxel.engine.menu;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Axis;
import dev.modvoxel.api.content.Biome;
import dev.modvoxel.api.content.BiomeSettings;
import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.BlockEntitySettings;
import dev.modvoxel.api.content.BlockEntityType;
import dev.modvoxel.api.content.BlockSettings;
import dev.modvoxel.api.content.CookingMethod;
import dev.modvoxel.api.content.CookingRecipe;
import dev.modvoxel.api.content.DataComponentCodec;
import dev.modvoxel.api.content.DataComponents;
import dev.modvoxel.api.content.Dimension;
import dev.modvoxel.api.content.DimensionSettings;
import dev.modvoxel.api.content.Enchantment;
import dev.modvoxel.api.content.EnchantmentRarity;
import dev.modvoxel.api.content.EnchantmentSettings;
import dev.modvoxel.api.content.EquipmentSlot;
import dev.modvoxel.api.content.Item;
import dev.modvoxel.api.content.ItemIngredient;
import dev.modvoxel.api.content.ItemSettings;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.content.Recipe;
import dev.modvoxel.api.content.ShapedRecipe;
import dev.modvoxel.api.content.StonecuttingRecipe;
import dev.modvoxel.api.content.TagIngredient;
import dev.modvoxel.api.content.ToolClass;
import dev.modvoxel.api.content.ToolSpec;
import dev.modvoxel.api.event.SimpleEventBus;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.api.registry.GameRegistry;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.api.registry.RegistryKey;
import dev.modvoxel.api.registry.TagKey;
import dev.modvoxel.engine.block.BlockEntity;
import dev.modvoxel.engine.block.BlockEntityFactory;
import dev.modvoxel.engine.block.BrewingStandBlockEntity;
import dev.modvoxel.engine.block.ChestBlockEntity;
import dev.modvoxel.engine.block.FurnaceBlockEntity;
import dev.modvoxel.engine.world.World;
import dev.modvoxel.engine.world.WorldSettings;
import dev.modvoxel.engine.worldgen.DefaultWorldPipeline;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WorkstationMenuTest {

    private static final class Fixture implements AutoCloseable {
        final GameRegistry registries = new GameRegistry();
        final SimpleEventBus events = new SimpleEventBus();
        final World world;

        Fixture() {
            ResourceLocation air = id("air");
            ResourceLocation ground = id("ground");
            registerBlock("air", BlockSettings.builder()
                    .solid(false).fullCube(false).opaque(false).replaceable(true).breakable(false).build());
            registerBlock("ground", BlockSettings.builder().hardness(1.0f).build());
            registerBlock("crafting_table", BlockSettings.builder().hardness(2.0f).build());
            registerBlock("stonecutter", BlockSettings.builder().hardness(2.0f).build());
            registerBlock("grindstone", BlockSettings.builder().hardness(2.0f).build());
            registerBlock("anvil", BlockSettings.builder().hardness(2.0f).build());
            registerBlock("smithing_table", BlockSettings.builder().hardness(2.0f).build());
            registerBlock("loom", BlockSettings.builder().hardness(2.0f).build());
            registerBlock("cartography_table", BlockSettings.builder().hardness(2.0f).build());
            registerBlock("fletching_table", BlockSettings.builder().hardness(2.0f).build());
            registerBlock("lectern", BlockSettings.builder().hardness(2.0f).build());
            registerBlock("enchanting_table", BlockSettings.builder().hardness(2.0f).build());
            registerBlock("brewing_stand", BlockSettings.builder().hardness(2.0f)
                    .blockEntityType(id("brewing_stand")).build());
            registerBlock("chest", BlockSettings.builder().hardness(2.0f)
                    .blockEntityType(id("chest")).build());
            registerBlock("furnace", BlockSettings.builder().hardness(2.0f)
                    .blockEntityType(id("furnace")).build());
            registerBlock("blast_furnace", BlockSettings.builder().hardness(2.0f)
                    .blockEntityType(id("blast_furnace")).build());
            registerBlock("smoker", BlockSettings.builder().hardness(2.0f)
                    .blockEntityType(id("smoker")).build());

            registerBlockEntity("chest", 27, (type, position) -> new ChestBlockEntity(type, position));
            registerBlockEntity("furnace", 3, (type, position) -> new FurnaceBlockEntity(type, position));
            registerBlockEntity("blast_furnace", 3, (type, position) -> new FurnaceBlockEntity(type, position));
            registerBlockEntity("smoker", 3, (type, position) -> new FurnaceBlockEntity(type, position));
            registerBlockEntity("brewing_stand", 5, (type, position) -> new BrewingStandBlockEntity(type, position));

            registerItem("planks", ItemSettings.builder().build());
            registerItem("stick", ItemSettings.builder().fuelTicks(50).build());
            registerItem("stone", ItemSettings.builder().build());
            registerItem("polished_stone", ItemSettings.builder().build());
            registerItem("stone_slab", ItemSettings.builder().build());
            registerItem("raw_stone", ItemSettings.builder().build());
            registerItem("raw_iron", ItemSettings.builder().build());
            registerItem("iron_ingot", ItemSettings.builder().build());
            registerItem("raw_food", ItemSettings.builder().build());
            registerItem("cooked_food", ItemSettings.builder().build());
            registerItem("diamond_pickaxe", ItemSettings.builder().maxStackSize(1).maxDamage(100)
                    .tool(new ToolSpec(ToolClass.PICKAXE, 6.0f)).build());
            registerItem("netherite_pickaxe", ItemSettings.builder().maxStackSize(1).maxDamage(200)
                    .tool(new ToolSpec(ToolClass.PICKAXE, 7.0f)).build());
            registerItem("diamond_chestplate", ItemSettings.builder().maxStackSize(1).maxDamage(100)
                    .equipmentSlot(EquipmentSlot.CHEST).armorPoints(8).build());
            registerItem("netherite_upgrade_smithing_template", ItemSettings.builder().build());
            registerItem("armor_trim_smithing_template", ItemSettings.builder().build());
            registerItem("netherite_ingot", ItemSettings.builder().build());
            registerItem("diamond", ItemSettings.builder().build());
            registerItem("lapis_lazuli", ItemSettings.builder().build());
            registerItem("flint", ItemSettings.builder().build());
            registerItem("feather", ItemSettings.builder().build());
            registerItem("arrow", ItemSettings.builder().build());
            registerItem("map", ItemSettings.builder().build());
            registerItem("filled_map", ItemSettings.builder().build());
            registerItem("paper", ItemSettings.builder().build());
            registerItem("glass_pane", ItemSettings.builder().build());
            registerItem("white_banner", ItemSettings.builder().build());
            registerItem("red_dye", ItemSettings.builder().build());
            registerItem("creeper_banner_pattern", ItemSettings.builder().build());
            registerItem("book", ItemSettings.builder().build());
            registerItem("potion", ItemSettings.builder().maxStackSize(1).build());
            registerItem("splash_potion", ItemSettings.builder().maxStackSize(1).build());
            registerItem("lingering_potion", ItemSettings.builder().maxStackSize(1).build());
            registerItem("nether_wart", ItemSettings.builder().build());
            registerItem("blaze_powder", ItemSettings.builder().build());
            registerEnchantment("sharpness", 3);
            registerEnchantment("efficiency", 3);
            registerEnchantment("protection", 3);
            registerEnchantment("unbreaking", 3);
            registerEnchantment("mending", 1);

            registries.tags().bind(TagKey.of(Registries.ITEM, ResourceLocation.of("modvoxel.base", "sticks")),
                    RegistryKey.of(Registries.ITEM, id("stick")));
            registries.tags().bind(TagKey.of(Registries.ITEM, ResourceLocation.of("modvoxel.base", "dyes")),
                    RegistryKey.of(Registries.ITEM, id("red_dye")));

            registerRecipe("stick", new ShapedRecipe(
                    List.of("P", "P"), Map.of('P', new TagIngredient(
                            TagKey.of(Registries.ITEM, id("planks")))),
                    id("stick"), 4));
            registries.tags().bind(TagKey.of(Registries.ITEM, id("planks")),
                    RegistryKey.of(Registries.ITEM, id("planks")));
            registerRecipe("smelt_stone", new CookingRecipe(
                    ItemIngredient.of(id("raw_stone")), id("stone"), 1, 5, CookingMethod.SMELTING));
            registerRecipe("blast_iron", new CookingRecipe(
                    ItemIngredient.of(id("raw_iron")), id("iron_ingot"), 1, 3, CookingMethod.BLASTING));
            registerRecipe("smoke_food", new CookingRecipe(
                    ItemIngredient.of(id("raw_food")), id("cooked_food"), 1, 2, CookingMethod.SMOKING));
            registerRecipe("stone_polished", new StonecuttingRecipe(
                    ItemIngredient.of(id("stone")), id("polished_stone"), 1));
            registerRecipe("stone_slab", new StonecuttingRecipe(
                    ItemIngredient.of(id("stone")), id("stone_slab"), 2));

            registries.register(Registries.BIOME, id("meadow"), new Biome(BiomeSettings.builder()
                    .surfaceBlock(ground).subsurfaceBlock(ground).surfaceDepth(1).build()));
            registries.register(Registries.DIMENSION, id("starter"), new Dimension(DimensionSettings.builder()
                    .emptyBlock(air).baseBlock(ground).defaultBiome(id("meadow"))
                    .minY(-64).height(128).seaLevel(0).build()));
            registries.freeze();
            world = new World(new WorldSettings(id("starter"), 1L), registries, events,
                    new DefaultWorldPipeline(events));
        }

        private static ResourceLocation id(String path) {
            return ResourceLocation.of("test", path);
        }

        private void registerBlock(String path, BlockSettings settings) {
            registries.register(Registries.BLOCK, id(path), new Block(settings));
        }

        private void registerBlockEntity(String path, int slots, BlockEntityFactory factory) {
            BlockEntityType type = new BlockEntityType(new BlockEntitySettings(false, slots));
            ResourceLocation location = id(path);
            registries.register(Registries.BLOCK_ENTITY_TYPE, location, type);
            registries.register(BlockEntityFactory.REGISTRY_TYPE, location, factory);
        }

        private void registerItem(String path, ItemSettings settings) {
            registries.register(Registries.ITEM, id(path), new Item(settings));
        }

        private void registerRecipe(String path, Recipe recipe) {
            registries.register(Registries.RECIPE, id(path), recipe);
        }

        private void registerEnchantment(String path, int maxLevel) {
            registries.register(Registries.ENCHANTMENT, id(path), new Enchantment(
                    new EnchantmentSettings(maxLevel, EnchantmentRarity.UNCOMMON, 1, 30, false)));
        }

        BlockPos place(String blockPath, int x, int y, int z) {
            BlockPos position = new BlockPos(x, y, z);
            world.setBlockState(position, registries.registry(Registries.BLOCK).getOrThrow(id(blockPath)).defaultState());
            ResourceLocation type = registries.registry(Registries.BLOCK).getOrThrow(id(blockPath))
                    .settings().blockEntityType().orElse(null);
            if (type != null) {
                world.createBlockEntity(type, position);
            }
            return position;
        }

        Item item(String path) {
            return registries.registry(Registries.ITEM).getOrThrow(id(path));
        }

        ItemStack stack(String path, int count) {
            return ItemStack.of(item(path), count);
        }

        WorkstationMenu open(String blockPath, int x, int y, int z) {
            BlockPos position = place(blockPath, x, y, z);
            return WorkstationMenu.open(world, position);
        }

        @Override
        public void close() {
        }
    }

    @Test
    void craftingMenuCraftsShiftBatchDragsAndReturnsTransientInputs() {
        try (Fixture fixture = new Fixture()) {
            WorkstationMenu menu = fixture.open("crafting_table", 0, 0, 0);
            assertEquals(WorkstationType.CRAFTING_TABLE, menu.type());
            assertEquals(10, menu.size());
            menu.inventory().setStack(0, fixture.stack("planks", 4));
            menu.inventory().setStack(3, fixture.stack("planks", 4));
            menu.refresh();
            ItemStack result = menu.inventory().getStack(9);
            assertEquals(fixture.item("stick"), result.item());
            assertEquals(4, result.count());

            MenuSession session = new MenuSession(menu, new dev.modvoxel.engine.inventory.Inventory(36));
            MenuSession.Outcome shifted = session.click(9, false, true);
            assertFalse(shifted.rejected(), shifted.rejection());
            assertEquals(16, totalCount(session.playerInventory(), fixture.item("stick")));
            assertTrue(menu.inventory().getStack(0).isEmpty());
            assertTrue(menu.inventory().getStack(3).isEmpty());

            menu.inventory().setStack(0, fixture.stack("planks", 2));
            List<ItemStack> drops = session.closeAndCollectDrops();
            assertTrue(drops.isEmpty());
            assertEquals(2, totalCount(session.playerInventory(), fixture.item("planks")));
        }
    }

    @Test
    void chestSessionSupportsDragDropAndHotbarSwapAndRejectsInvalidRevisionInputs() {
        try (Fixture fixture = new Fixture()) {
            WorkstationMenu menu = fixture.open("chest", 1, 0, 0);
            MenuSession session = new MenuSession(menu, new dev.modvoxel.engine.inventory.Inventory(36));
            session.playerInventory().setStack(0, fixture.stack("stone", 4));
            assertEquals(1, session.click(menu.size() + 0, false, false).changed() ? 1 : 0);
            assertEquals(4, session.cursor().count());
            MenuSession.Outcome drag = session.drag(List.of(0, 1, 2, 3), false);
            assertFalse(drag.rejected(), drag.rejection());
            assertTrue(session.cursor().isEmpty());
            for (int slot = 0; slot < 4; slot++) {
                assertEquals(1, menu.inventory().getStack(slot).count());
            }

            session.playerInventory().setStack(1, fixture.stack("stick", 2));
            MenuSession.Outcome drop = session.drop(menu.size() + 1, false);
            assertFalse(drop.rejected());
            assertEquals(1, drop.drops().size());
            assertEquals(1, session.playerInventory().getStack(1).count());

            MenuSession.Outcome swap = session.swapHotbar(0, 1);
            assertFalse(swap.rejected());
            assertEquals(fixture.item("stick"), menu.inventory().getStack(0).item());
            assertEquals(fixture.item("stone"), session.playerInventory().getStack(1).item());
            assertTrue(session.swapHotbar(0, 99).rejected());

            List<ItemStack> closeDrops = session.closeAndCollectDrops();
            assertTrue(closeDrops.isEmpty());
            assertEquals(fixture.item("stick"), menu.inventory().getStack(0).item());
            assertEquals(1, menu.inventory().getStack(0).count());
        }
    }

    @Test
    void stonecutterSelectsResultAndConsumesInput() {
        try (Fixture fixture = new Fixture()) {
            WorkstationMenu menu = fixture.open("stonecutter", 2, 0, 0);
            menu.inventory().setStack(0, fixture.stack("stone", 2));
            menu.refresh();
            assertEquals(2, menu.stonecuttingOptions().size());
            ResourceLocation second = fixture.registries.registry(Registries.ITEM)
                    .keyOfOrThrow(fixture.item("stone_slab")).location();
            assertTrue(menu.selectStonecuttingResult(second));
            assertEquals(2, menu.inventory().getStack(1).count());
            MenuSession session = new MenuSession(menu, new dev.modvoxel.engine.inventory.Inventory(36));
            MenuSession.Outcome take = session.click(1, false, false);
            assertFalse(take.rejected());
            assertEquals(2, session.cursor().count());
            assertEquals(1, menu.inventory().getStack(0).count());
            assertFalse(menu.selectStonecuttingResult(ResourceLocation.of("test", "missing")));
        }
    }

    @Test
    void grindstoneAnvilSmithingLoomCartographyAndFletchingUseComponents() {
        try (Fixture fixture = new Fixture()) {
            // 砂轮：合并两把损坏工具并移除附魔。
            WorkstationMenu grindstone = fixture.open("grindstone", 3, 0, 0);
            var enchant = Map.of(ResourceLocation.of("test", "sharpness"), 2);
            grindstone.inventory().setStack(0, ItemStack.of(fixture.item("diamond_pickaxe"), 1, 80)
                    .withComponent(DataComponents.ENCHANTMENTS, enchant));
            grindstone.inventory().setStack(1, ItemStack.of(fixture.item("diamond_pickaxe"), 1, 80));
            grindstone.refresh();
            ItemStack repaired = grindstone.inventory().getStack(2);
            assertEquals(fixture.item("diamond_pickaxe"), repaired.item());
            assertTrue(repaired.damage() < 80);
            assertFalse(repaired.hasComponent(DataComponents.ENCHANTMENTS));

            // 铁砧：合并耐久并保留最高附魔等级。
            WorkstationMenu anvil = fixture.open("anvil", 4, 0, 0);
            anvil.inventory().setStack(0, ItemStack.of(fixture.item("diamond_pickaxe"), 1, 90)
                    .withComponent(DataComponents.ENCHANTMENTS, Map.of(ResourceLocation.of("test", "efficiency"), 2)));
            anvil.inventory().setStack(1, ItemStack.of(fixture.item("diamond_pickaxe"), 1, 90)
                    .withComponent(DataComponents.ENCHANTMENTS, Map.of(ResourceLocation.of("test", "efficiency"), 4)));
            anvil.refresh();
            ItemStack merged = anvil.inventory().getStack(2);
            assertEquals(4, merged.getComponent(DataComponents.ENCHANTMENTS).orElseThrow()
                    .get(ResourceLocation.of("test", "efficiency")));

            // 锻造台：下界合金升级保留基础组件；纹饰模板写入 custom_data。
            WorkstationMenu smithing = fixture.open("smithing_table", 5, 0, 0);
            smithing.inventory().setStack(0, fixture.stack("netherite_upgrade_smithing_template", 1));
            smithing.inventory().setStack(1, ItemStack.of(fixture.item("diamond_pickaxe"), 1, 12)
                    .withComponent(DataComponents.CUSTOM_NAME, "Upgraded"));
            smithing.inventory().setStack(2, fixture.stack("netherite_ingot", 1));
            smithing.refresh();
            ItemStack upgraded = smithing.inventory().getStack(3);
            assertEquals(fixture.item("netherite_pickaxe"), upgraded.item());
            assertEquals(12, upgraded.damage());
            assertEquals("Upgraded", upgraded.getComponent(DataComponents.CUSTOM_NAME).orElseThrow());

            smithing.inventory().setStack(0, fixture.stack("armor_trim_smithing_template", 1));
            smithing.inventory().setStack(1, ItemStack.of(fixture.item("diamond_chestplate"), 1));
            smithing.inventory().setStack(2, fixture.stack("diamond", 1));
            smithing.refresh();
            ItemStack trimmed = smithing.inventory().getStack(3);
            assertEquals(fixture.item("diamond_chestplate"), trimmed.item());
            assertEquals("test:armor_trim_smithing_template", trimmed
                    .getComponent(DataComponents.CUSTOM_DATA).orElseThrow()
                    .value().get("trim_pattern") instanceof dev.modvoxel.api.content.DataComponentValue.StringValue string
                    ? string.value() : "");

            // 织布机：追加图案组件。
            WorkstationMenu loom = fixture.open("loom", 6, 0, 0);
            loom.inventory().setStack(0, fixture.stack("white_banner", 1));
            loom.inventory().setStack(1, fixture.stack("red_dye", 1));
            loom.inventory().setStack(2, fixture.stack("creeper_banner_pattern", 1));
            loom.refresh();
            assertFalse(loom.inventory().getStack(3).isEmpty());

            // 制图台：地图锁定的组件变化。
            WorkstationMenu cartography = fixture.open("cartography_table", 7, 0, 0);
            cartography.inventory().setStack(0, fixture.stack("filled_map", 1));
            cartography.inventory().setStack(1, fixture.stack("glass_pane", 1));
            cartography.refresh();
            assertTrue(cartography.inventory().getStack(2)
                    .getComponent(DataComponents.CUSTOM_DATA).orElseThrow().value()
                    .containsKey("locked"));

            // 制箭台：燧石+木棍+羽毛产出 4 支箭。
            WorkstationMenu fletching = fixture.open("fletching_table", 8, 0, 0);
            fletching.inventory().setStack(0, fixture.stack("flint", 1));
            fletching.inventory().setStack(1, fixture.stack("stick", 1));
            fletching.inventory().setStack(2, fixture.stack("feather", 1));
            fletching.refresh();
            ItemStack arrows = fletching.inventory().getStack(3);
            assertEquals(fixture.item("arrow"), arrows.item());
            assertEquals(4, arrows.count());
            String encoded = java.util.HexFormat.of().formatHex(DataComponentCodec.encode(
                    trimmed.components()));
            assertFalse(encoded.isEmpty());
        }
    }

    @Test
    void furnaceFamilyUsesConfiguredCookingMethodAndMenuProgress() {
        try (Fixture fixture = new Fixture()) {
            BlockPos blastPos = fixture.place("blast_furnace", 9, 0, 0);
            WorkstationMenu blast = WorkstationMenu.open(fixture.world, blastPos);
            assertFalse(blast.canPlace(0, fixture.stack("raw_stone", 1)));
            assertTrue(blast.canPlace(0, fixture.stack("raw_iron", 1)));
            assertFalse(blast.canPlace(1, fixture.stack("raw_stone", 1)));
            assertTrue(blast.canPlace(1, fixture.stack("stick", 1)));
            blast.inventory().setStack(0, fixture.stack("raw_iron", 1));
            blast.inventory().setStack(1, fixture.stack("stick", 1));
            FurnaceBlockEntity furnace = (FurnaceBlockEntity) blast.blockEntity();
            assertEquals(3, blast.progress().cookTotal());
            for (int tick = 0; tick < 4; tick++) {
                furnace.tick(fixture.world, tick);
            }
            assertEquals(fixture.item("iron_ingot"), blast.inventory().getStack(2).item());
            assertEquals(CookingMethod.BLASTING, furnace.cookingMethod());

            BlockPos smokerPos = fixture.place("smoker", 10, 0, 0);
            WorkstationMenu smoker = WorkstationMenu.open(fixture.world, smokerPos);
            assertTrue(smoker.canPlace(0, fixture.stack("raw_food", 1)));
            assertTrue(smoker.canPlace(1, fixture.stack("stick", 1)));

            BlockPos furnacePos = fixture.place("furnace", 11, 0, 0);
            WorkstationMenu furnaceMenu = WorkstationMenu.open(fixture.world, furnacePos);
            assertTrue(furnaceMenu.canPlace(0, fixture.stack("raw_stone", 1)));
            assertFalse(furnaceMenu.canPlace(0, fixture.stack("raw_iron", 1)));
        }
    }

    @Test
    void brewingAndEnchantingMenusOperateAndBreakingDropsContainerContents() {
        try (Fixture fixture = new Fixture()) {
            BlockPos brewingPosition = fixture.place("brewing_stand", 13, 0, 0);
            WorkstationMenu brewing = WorkstationMenu.open(fixture.world, brewingPosition);
            assertEquals(WorkstationType.BREWING_STAND, brewing.type());
            assertTrue(brewing.canPlace(0, fixture.stack("nether_wart", 1)));
            assertTrue(brewing.canPlace(1, fixture.stack("potion", 1)));
            assertTrue(brewing.canPlace(4, fixture.stack("blaze_powder", 1)));
            assertFalse(brewing.canPlace(1, fixture.stack("nether_wart", 1)));
            assertFalse(brewing.canPlace(4, fixture.stack("nether_wart", 1)));
            brewing.inventory().setStack(0, fixture.stack("nether_wart", 1));
            brewing.inventory().setStack(1, ItemStack.of(fixture.item("potion"), 1)
                    .withComponent(DataComponents.POTION,
                            ResourceLocation.of("modvoxel.base", "water")));
            brewing.inventory().setStack(4, fixture.stack("blaze_powder", 1));
            BrewingStandBlockEntity stand = (BrewingStandBlockEntity) brewing.blockEntity();
            for (int tick = 0; tick < 400; tick++) {
                stand.tick(fixture.world, tick);
            }
            assertEquals(ResourceLocation.of("modvoxel.base", "awkward"),
                    brewing.inventory().getStack(1).getComponent(DataComponents.POTION).orElseThrow());
            assertTrue(brewing.inventory().getStack(0).isEmpty());
            assertTrue(brewing.inventory().getStack(4).isEmpty());

            BlockPos enchanting = fixture.place("enchanting_table", 12, 0, 0);
            WorkstationMenu enchantingMenu = WorkstationMenu.open(fixture.world, enchanting);
            assertEquals(WorkstationType.ENCHANTING_TABLE, enchantingMenu.type());
            assertEquals(3, enchantingMenu.size());
            enchantingMenu.inventory().setStack(0, ItemStack.of(fixture.item("diamond_pickaxe"), 1));
            enchantingMenu.inventory().setStack(1, fixture.stack("lapis_lazuli", 3));
            final int[] level = {30};
            final int[] spent = {0};
            ExperienceAccount account = new ExperienceAccount() {
                @Override
                public int level() {
                    return level[0];
                }

                @Override
                public boolean spendLevels(int levels) {
                    if (level[0] < levels) {
                        return false;
                    }
                    level[0] -= levels;
                    spent[0] += levels;
                    return true;
                }
            };
            MenuSession session = new MenuSession(enchantingMenu,
                    new dev.modvoxel.engine.inventory.Inventory(36), account);
            assertFalse(enchantingMenu.enchantingOffers().isEmpty());
            assertFalse(session.selectEnchantOffer(0).rejected());
            int cost = enchantingMenu.enchantingCost();
            assertFalse(enchantingMenu.inventory().getStack(2).isEmpty());
            MenuSession.Outcome take = session.click(2, false, false);
            assertFalse(take.rejected(), take.rejection());
            assertEquals(cost, spent[0]);
            assertTrue(session.cursor().hasComponent(DataComponents.ENCHANTMENTS));
            assertEquals(2, enchantingMenu.inventory().getStack(1).count());

            BlockPos chestPos = fixture.place("chest", 14, 0, 0);
            ChestBlockEntity chest = (ChestBlockEntity) fixture.world.getBlockEntity(chestPos).orElseThrow();
            chest.inventoryOrThrow().setStack(0, fixture.stack("diamond", 6));
            var inventory = new dev.modvoxel.engine.inventory.Inventory(36);
            var result = dev.modvoxel.engine.action.BlockActions.breakBlock(
                    fixture.world, fixture.events, inventory, -1, chestPos);
            assertTrue(result.broken());
            assertTrue(result.drops().stream().anyMatch(stack -> stack.item() == fixture.item("diamond")
                    && stack.count() == 6));
            assertTrue(fixture.world.getBlockEntity(chestPos).isEmpty());
        }
    }

    private static int totalCount(dev.modvoxel.engine.inventory.Inventory inventory, Item item) {
        int total = 0;
        for (int slot = 0; slot < inventory.size(); slot++) {
            ItemStack stack = inventory.getStack(slot);
            if (!stack.isEmpty() && stack.item() == item) {
                total += stack.count();
            }
        }
        return total;
    }
}
