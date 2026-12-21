package dev.modvoxel.client.ui;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.EquipmentSlot;
import dev.modvoxel.api.content.Item;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.mod.ModDescriptor;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.app.GameRuntime;
import dev.modvoxel.client.text.FontCatalog;
import dev.modvoxel.client.text.FakeGlyphSource;
import dev.modvoxel.client.text.GlyphAtlas;
import dev.modvoxel.app.RuntimeOptions;
import dev.modvoxel.client.ui.InventoryLayout.Rect;
import dev.modvoxel.client.world.ProceduralAtlas;
import dev.modvoxel.render.mesh.MeshData;
import dev.modvoxel.client.ui.InventoryScreen.ClickButton;
import dev.modvoxel.client.ui.InventoryScreen.SlotTarget;
import dev.modvoxel.api.content.ItemIngredient;
import dev.modvoxel.api.content.ItemSettings;
import dev.modvoxel.api.content.ShapelessRecipe;
import dev.modvoxel.engine.crafting.RecipeManager;
import dev.modvoxel.engine.inventory.Inventory;
import dev.modvoxel.api.registry.GameRegistry;
import dev.modvoxel.engine.world.World;
import dev.modvoxel.loader.ModDescriptorParser;
import dev.modvoxel.loader.ModSource;
import dev.modvoxel.mods.base.BaseMod;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;


import static dev.modvoxel.client.ui.InventoryTestSupport.*;

class InventoryModelTest {
    @Test
    void layoutClicksAndEquipmentPreserveStacksWithoutLoss() {
        layoutPlacesAllSlotsInsidePanelWithoutOverlapAndMapsHits();
        leftAndRightClicksPickPlaceSwapMergeAndSplitWithoutLoss();
        equipmentAndCloseReturnHeldItemsWithoutLoss();
    }

    @Test
    void shiftQuickMoveAndCraftingConsumeStacksWithoutLoss() {
        shiftClickQuickMovesBetweenHotbarStorageAndCrafting();
        craftsPlanksSticksAndPickaxeThroughRealBaseRecipes();
        shiftCraftingConsumesGridAndRejectsInvalidOutputClicksWithoutMutation();
    }

    private void layoutPlacesAllSlotsInsidePanelWithoutOverlapAndMapsHits() {
        for (int[] size : new int[][] {{960, 540}, {640, 360}, {320, 240}}) {
            InventoryLayout layout = InventoryLayout.compute(size[0], size[1]);
            assertEquals(36 + 9 + 1 + 5, layout.targets().size());
            Rect panel = layout.panel();
            assertTrue(panel.x0() >= 0 && panel.y0() >= 0);
            assertTrue(panel.x1() <= size[0] && panel.y1() <= size[1]);
            List<Map.Entry<SlotTarget, Rect>> entries = layout.entries();
            for (int a = 0; a < entries.size(); a++) {
                Rect first = entries.get(a).getValue();
                assertTrue(first.width() > 0 && first.height() > 0);
                assertTrue(first.x0() >= panel.x0() && first.y0() >= panel.y0());
                assertTrue(first.x1() <= panel.x1() && first.y1() <= panel.y1());
                assertTrue(layout.slotAt(first.centerX(), first.centerY()).equals(entries.get(a).getKey()));
                for (int b = a + 1; b < entries.size(); b++) {
                    Rect second = entries.get(b).getValue();
                    boolean overlap = first.x0() < second.x1() && first.x1() > second.x0()
                            && first.y0() < second.y1() && first.y1() > second.y0();
                    assertFalse(overlap, "slot overlap at " + size[0] + "x" + size[1]
                            + ": " + entries.get(a).getKey() + " vs " + entries.get(b).getKey());
                }
            }
            assertNull(layout.slotAt(0, 0));
            assertEquals(SlotTarget.output(), layout.slotAt(
                    layout.slotRect(SlotTarget.output()).centerX(),
                    layout.slotRect(SlotTarget.output()).centerY()));
            assertEquals(9, layout.slotRect(SlotTarget.inventory(35)).width(), layout.slotSize());
            assertEquals(5, InventoryScreen.EQUIPMENT_ORDER.size());
        }
    }

    private void leftAndRightClicksPickPlaceSwapMergeAndSplitWithoutLoss() {
        try (BaseFixture fixture = BaseFixture.create()) {
            Inventory inventory = new Inventory(36);
            Item stone = fixture.item("stone");
            Item stick = fixture.item("stick");
            inventory.setStack(0, ItemStack.of(stone, 10));
            inventory.setStack(1, ItemStack.of(stick, 5));
            InventoryScreen screen = fixture.screen(inventory, null);

            assertTrue(screen.click(SlotTarget.inventory(0), ClickButton.LEFT, false));
            assertEquals(ItemStack.of(stone, 10), screen.cursorStack());
            assertTrue(inventory.getStack(0).isEmpty());

            assertTrue(screen.click(SlotTarget.inventory(2), ClickButton.LEFT, false));
            assertEquals(ItemStack.EMPTY, screen.cursorStack());
            assertEquals(ItemStack.of(stone, 10), inventory.getStack(2));

            assertTrue(screen.click(SlotTarget.inventory(2), ClickButton.RIGHT, false));
            assertEquals(ItemStack.of(stone, 5), screen.cursorStack());
            assertEquals(ItemStack.of(stone, 5), inventory.getStack(2));

            assertTrue(screen.click(SlotTarget.inventory(3), ClickButton.RIGHT, false));
            assertEquals(ItemStack.of(stone, 4), screen.cursorStack());
            assertEquals(ItemStack.of(stone, 1), inventory.getStack(3));
            assertTrue(screen.click(SlotTarget.inventory(3), ClickButton.RIGHT, false));
            assertEquals(ItemStack.of(stone, 3), screen.cursorStack());
            assertEquals(ItemStack.of(stone, 2), inventory.getStack(3));

            assertTrue(screen.click(SlotTarget.inventory(2), ClickButton.LEFT, false));
            assertEquals(ItemStack.EMPTY, screen.cursorStack());
            assertEquals(ItemStack.of(stone, 8), inventory.getStack(2));

            assertTrue(screen.click(SlotTarget.inventory(1), ClickButton.LEFT, false));
            assertEquals(ItemStack.of(stick, 5), screen.cursorStack());
            assertFalse(screen.click(SlotTarget.inventory(2), ClickButton.RIGHT, false),
                    "right click cannot mix different items");
            assertEquals(ItemStack.of(stick, 5), screen.cursorStack());
            assertEquals(ItemStack.of(stone, 8), inventory.getStack(2));

            assertTrue(screen.click(SlotTarget.inventory(2), ClickButton.LEFT, false));
            assertEquals(ItemStack.of(stone, 8), screen.cursorStack());
            assertEquals(ItemStack.of(stick, 5), inventory.getStack(2));
            assertEquals(10 + 5, inventory.getStack(3).count() + screen.cursorStack().count()
                    + inventory.getStack(2).count() + inventory.getStack(1).count()
                    - 0); // 所有物品仍占槽位/光标
        }
    }

    private void shiftClickQuickMovesBetweenHotbarStorageAndCrafting() {
        try (BaseFixture fixture = BaseFixture.create()) {
            Inventory inventory = new Inventory(36);
            Item stone = fixture.item("stone");
            inventory.setStack(0, ItemStack.of(stone, 10));
            InventoryScreen screen = fixture.screen(inventory, null);
            assertTrue(screen.click(SlotTarget.inventory(0), ClickButton.LEFT, true));
            assertTrue(inventory.getStack(0).isEmpty());
            assertEquals(ItemStack.of(stone, 10), inventory.getStack(9));
            assertTrue(screen.click(SlotTarget.inventory(9), ClickButton.LEFT, true));
            assertTrue(inventory.getStack(9).isEmpty());
            assertEquals(ItemStack.of(stone, 10), inventory.getStack(0));

            screen.craftingGrid().set(0, 0, ItemStack.of(stone, 4));
            assertTrue(screen.click(SlotTarget.crafting(0), ClickButton.LEFT, true));
            assertTrue(screen.craftingGrid().get(0, 0).isEmpty());
            assertEquals(ItemStack.of(stone, 14), inventory.getStack(0));

            // 快速移动时，完整的存储+热键栏使制作堆栈保持不变。
            Inventory full = new Inventory(36);
            for (int slot = 0; slot < 36; slot++) {
                full.setStack(slot, ItemStack.of(fixture.item("dirt"), 64));
            }
            InventoryScreen fullScreen = fixture.screen(full, null);
            fullScreen.craftingGrid().set(0, 0, ItemStack.of(stone, 2));
            assertFalse(fullScreen.click(SlotTarget.crafting(0), ClickButton.LEFT, true));
            assertEquals(ItemStack.of(stone, 2), fullScreen.craftingGrid().get(0, 0));
        }
    }

    private void craftsPlanksSticksAndPickaxeThroughRealBaseRecipes() {
        try (BaseFixture fixture = BaseFixture.create()) {
            Inventory inventory = new Inventory(36);
            Item log = fixture.item("oak_log");
            Item planks = fixture.item("oak_planks");
            Item stick = fixture.item("stick");
            Item stone = fixture.item("stone");
            Item pickaxe = fixture.item("stone_pickaxe");
            InventoryScreen screen = fixture.screen(inventory, null);

            screen.craftingGrid().set(0, 0, ItemStack.of(log, 1));
            ItemStack plankPreview = screen.craftingPreview().orElseThrow();
            assertEquals(planks, plankPreview.item());
            assertEquals(4, plankPreview.count());
            assertTrue(screen.click(SlotTarget.output(), ClickButton.LEFT, false));
            assertEquals(ItemStack.of(planks, 4), screen.cursorStack());
            assertTrue(screen.craftingGrid().isEmpty());
            assertEquals(1, screen.craftedCount());
            assertTrue(screen.click(SlotTarget.inventory(0), ClickButton.LEFT, false));

            screen.craftingGrid().set(0, 0, ItemStack.of(planks, 1));
            screen.craftingGrid().set(1, 0, ItemStack.of(planks, 1));
            ItemStack stickPreview = screen.craftingPreview().orElseThrow();
            assertEquals(stick, stickPreview.item());
            assertEquals(4, stickPreview.count());
            assertTrue(screen.click(SlotTarget.output(), ClickButton.LEFT, false));
            assertEquals(ItemStack.of(stick, 4), screen.cursorStack());
            assertEquals(2, screen.craftedCount());
            assertTrue(screen.click(SlotTarget.inventory(1), ClickButton.LEFT, false));

            screen.craftingGrid().set(0, 0, ItemStack.of(stone, 1));
            screen.craftingGrid().set(0, 1, ItemStack.of(stone, 1));
            screen.craftingGrid().set(0, 2, ItemStack.of(stone, 1));
            screen.craftingGrid().set(1, 1, ItemStack.of(stick, 1));
            screen.craftingGrid().set(2, 1, ItemStack.of(stick, 1));
            ItemStack pickPreview = screen.craftingPreview().orElseThrow();
            assertEquals(pickaxe, pickPreview.item());
            assertEquals(1, pickPreview.count());
            assertTrue(screen.click(SlotTarget.output(), ClickButton.LEFT, false));
            assertEquals(pickaxe, screen.cursorStack().item());
            assertTrue(screen.craftingGrid().isEmpty());
            assertEquals(3, screen.craftedCount());
            assertTrue(screen.click(SlotTarget.inventory(2), ClickButton.LEFT, false));
            assertEquals(pickaxe, inventory.getStack(2).item());
            assertEquals(ItemStack.EMPTY, screen.cursorStack());
        }
    }

    private void shiftCraftingConsumesGridAndRejectsInvalidOutputClicksWithoutMutation() {
        try (BaseFixture fixture = BaseFixture.create()) {
            Inventory inventory = new Inventory(36);
            Item log = fixture.item("oak_log");
            Item planks = fixture.item("oak_planks");
            InventoryScreen screen = fixture.screen(inventory, null);

            assertFalse(screen.click(SlotTarget.output(), ClickButton.LEFT, false));
            assertFalse(screen.click(SlotTarget.output(), ClickButton.LEFT, true));
            assertTrue(screen.craftingGrid().isEmpty());
            assertEquals(ItemStack.EMPTY, screen.cursorStack());

            screen.craftingGrid().set(0, 0, ItemStack.of(log, 3));
            assertTrue(screen.click(SlotTarget.output(), ClickButton.LEFT, true));
            assertTrue(screen.craftingGrid().isEmpty());
            assertEquals(3, screen.craftedCount());
            int plankCount = 0;
            for (int slot = 0; slot < inventory.size(); slot++) {
                ItemStack stack = inventory.getStack(slot);
                if (!stack.isEmpty() && stack.item() == planks) {
                    plankCount += stack.count();
                }
            }
            assertEquals(12, plankCount);

            // 不兼容游标方块输出完全消耗。
            Inventory other = new Inventory(36);
            Item stick = fixture.item("stick");
            other.setStack(0, ItemStack.of(stick, 2));
            InventoryScreen second = fixture.screen(other, null);
            assertTrue(second.click(SlotTarget.inventory(0), ClickButton.LEFT, false));
            second.craftingGrid().set(0, 0, ItemStack.of(log, 1));
            assertFalse(second.click(SlotTarget.output(), ClickButton.LEFT, false));
            assertEquals(ItemStack.of(stick, 2), second.cursorStack());
            assertEquals(ItemStack.of(log, 1), second.craftingGrid().get(0, 0));
            assertEquals(0, second.craftedCount());
        }
    }

    private void equipmentAndCloseReturnHeldItemsWithoutLoss() {
        try (BaseFixture fixture = BaseFixture.create()) {
            Inventory inventory = new Inventory(36);
            Item stone = fixture.item("stone");
            Item stick = fixture.item("stick");
            Item helmet = fixture.items.values().stream()
                    .filter(item -> item.settings().equipmentSlot().orElse(null) == EquipmentSlot.HEAD)
                    .findFirst().orElse(null);
            FakeEquipment equipment = new FakeEquipment();
            InventoryScreen screen = fixture.screen(inventory, equipment);

            inventory.setStack(0, ItemStack.of(stick, 5));
            assertTrue(screen.click(SlotTarget.inventory(0), ClickButton.LEFT, false));
            assertEquals(ItemStack.of(stick, 5), screen.cursorStack());
            assertTrue(screen.click(SlotTarget.equipment(4), ClickButton.LEFT, false),
                    "offhand accepts ordinary items");
            assertEquals(ItemStack.of(stick, 5), equipment.get(EquipmentSlot.OFF_HAND));
            assertEquals(ItemStack.EMPTY, screen.cursorStack());
            assertTrue(screen.click(SlotTarget.equipment(4), ClickButton.LEFT, true));
            assertTrue(equipment.get(EquipmentSlot.OFF_HAND).isEmpty());
            assertEquals(ItemStack.of(stick, 5), inventory.getStack(0));

            if (helmet != null) {
                inventory.setStack(1, ItemStack.of(helmet, 1));
                assertTrue(screen.click(SlotTarget.inventory(1), ClickButton.LEFT, false));
                assertTrue(screen.click(SlotTarget.equipment(0), ClickButton.LEFT, false));
                assertEquals(helmet, equipment.get(EquipmentSlot.HEAD).item());
                assertTrue(screen.click(SlotTarget.equipment(0), ClickButton.LEFT, true));
                assertTrue(equipment.get(EquipmentSlot.HEAD).isEmpty());
            }

            // 关闭完整库存会保留保留的剩余部分，而不会删除它。
            Inventory full = new Inventory(36);
            for (int slot = 0; slot < 36; slot++) {
                full.setStack(slot, ItemStack.of(stone, 64));
            }
            InventoryScreen fullScreen = fixture.screen(full, null);
            full.setStack(0, ItemStack.of(stick, 7));
            assertTrue(fullScreen.click(SlotTarget.inventory(0), ClickButton.LEFT, false));
            full.setStack(0, ItemStack.of(stone, 64));
            ItemStack remainder = fullScreen.returnCursorToInventory();
            assertEquals(ItemStack.of(stick, 7), remainder);
            assertEquals(ItemStack.of(stick, 7), fullScreen.cursorStack());
            full.setStack(5, ItemStack.EMPTY);
            assertEquals(ItemStack.EMPTY, fullScreen.returnCursorToInventory());
            assertEquals(ItemStack.of(stick, 7), full.getStack(5));
        }
    }
}
