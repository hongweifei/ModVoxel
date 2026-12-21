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

class InventoryScreenViewTest {
    @Test
    void renderingIconsHoverCursorAndDragActionsUseScreenModel() {
        screenDrawsIconsCountsHoverTooltipAndCursor();
        pointerDragMovesStacksAndRightDragDistributesOnePerSlot();
    }

    @Test
    void searchSortFilterRecipeBookAndTabsOperateOnRealContent() {
        inventorySearchSortAndFilterOperateOnStorageSlots();
        recipeBookSearchCategoryFilteringAndPagingUseRealRecipes();
        craftingAndEquipmentTabsShowStorageAndHotbarAtStandardSizes();
    }

    @Test
    void recipePagingAndResponsiveLayoutsStayStable() {
        recipePagingKeepsScrollPositionAndBoundaryFocusStable();
        inventoryTabsRenderAtNarrowShortAndPhoneAuditSizes();
    }

    private void screenDrawsIconsCountsHoverTooltipAndCursor() {
        try (BaseFixture fixture = BaseFixture.create()) {
            ProceduralAtlas atlas = ProceduralAtlas.generate(
                    fixture.runtime.registries().registry(Registries.BLOCK),
                    fixture.runtime.registries().registry(Registries.ENTITY_TYPE),
                    fixture.items);
            Inventory inventory = new Inventory(36);
            Item stone = fixture.item("stone");
            Item stick = fixture.item("stick");
            inventory.setStack(0, ItemStack.of(stone, 64));
            inventory.setStack(9, ItemStack.of(stick, 7));
            InventoryScreen screen = fixture.screen(inventory, new FakeEquipment());
            TextRenderer renderer = new TextRenderer(
                    FontCatalog.of(FakeGlyphSource.defaultSource()), new GlyphAtlas(64, 1, 4));

            UiHost host = inventoryHost(screen, atlas, renderer, 1280, 800);
            UiMesh idle = draw(host, renderer, 1280, 800);
            UiIcon stoneIcon = UiItemIcons.icon(ItemStack.of(stone, 1), atlas,
                    ResourceLocation.of(BASE_NAMESPACE, "stone"));
            assertNotNull(stoneIcon);
            assertTrue(stoneIcon.runCount() > 0);
            assertEquals(stoneIcon, UiItemIcons.icon(ItemStack.of(stone, 1), atlas,
                    ResourceLocation.of(BASE_NAMESPACE, "stone")), "icon bitmaps are cached per item");
            MeshData idleSolid = idle.solid();
            assertTrue(idleSolid.vertexCount() > 100);
            assertEquals(0, idleSolid.indexCount() % 3);
            assertEquals(UiCanvas.LAYOUT, idleSolid.layout());

            UiHost.AccessibilityNode slot0 = host.accessibilityTree().stream()
                    .filter(node -> node.id().equals("slot.inventory.0"))
                    .findFirst().orElseThrow();
            float cx = slot0.bounds().centerX();
            float cy = slot0.bounds().centerY();
            host.pointerMove(cx, cy, false, false, false);
            host.update(0.016f);
            assertTrue(host.tooltipVisible(), "hovering an occupied slot shows a tooltip");
            UiMesh hovered = draw(host, renderer, 1280, 800);
            assertTrue(textIndexCount(hovered) > textIndexCount(idle), "tooltip text should add geometry");

            assertTrue(screen.click(SlotTarget.inventory(0), ClickButton.LEFT, false));
            assertEquals(ItemStack.of(stone, 64), screen.cursorStack());
            UiHost cursorHost = inventoryHost(screen, atlas, renderer, 1280, 800);
            UiMesh withCursor = draw(cursorHost, renderer, 1280, 800);
            assertTrue(withCursor.solid().vertexCount() > 0);
            assertFalse(java.util.Arrays.equals(idleSolid.vertexData(), withCursor.solid().vertexData()),
                    "held cursor stack should render at the cursor instead of the slot");
            assertTrue(screen.click(SlotTarget.inventory(0), ClickButton.LEFT, false));
            assertEquals(ItemStack.EMPTY, screen.cursorStack());
            assertEquals(ItemStack.of(stone, 64), inventory.getStack(0));

            UiHost zeroHost = inventoryHost(screen, atlas, renderer, 0, 0);
            assertTrue(draw(zeroHost, renderer, 0, 0).isEmpty());
        }
    }

    private void pointerDragMovesStacksAndRightDragDistributesOnePerSlot() {
        try (BaseFixture fixture = BaseFixture.create()) {
            ProceduralAtlas atlas = ProceduralAtlas.generate(
                    fixture.runtime.registries().registry(Registries.BLOCK),
                    fixture.runtime.registries().registry(Registries.ENTITY_TYPE),
                    fixture.items);
            TextRenderer renderer = new TextRenderer(
                    FontCatalog.of(FakeGlyphSource.defaultSource()), new GlyphAtlas(64, 1, 4));
            Item stone = fixture.item("stone");

            Inventory inventory = new Inventory(36);
            inventory.setStack(0, ItemStack.of(stone, 10));
            inventory.setStack(1, ItemStack.of(stone, 4));
            InventoryScreen screen = fixture.screen(inventory, null);
            UiHost host = inventoryHost(screen, atlas, renderer, 1280, 800);
            draw(host, renderer, 1280, 800);

            UiHost.AccessibilityNode source = host.accessibilityTree().stream()
                    .filter(node -> node.id().equals("slot.inventory.0")).findFirst().orElseThrow();
            UiHost.AccessibilityNode target = host.accessibilityTree().stream()
                    .filter(node -> node.id().equals("slot.inventory.1")).findFirst().orElseThrow();
            host.pointerMove(source.bounds().centerX(), source.bounds().centerY(), false, false, false);
            host.pointerPress(source.bounds().centerX(), source.bounds().centerY(),
                    UiPointerEvent.Button.LEFT, false, false, false);
            host.pointerMove(target.bounds().centerX(), target.bounds().centerY(), false, false, false);
            host.pointerRelease(target.bounds().centerX(), target.bounds().centerY(),
                    UiPointerEvent.Button.LEFT, false, false, false);
            draw(host, renderer, 1280, 800);
            assertEquals(ItemStack.EMPTY, inventory.getStack(0));
            assertEquals(14, inventory.getStack(1).count());

            // 从槽位 9 右键拖动，将一个物品分配到每个新输入的槽位中。
            inventory.setStack(9, ItemStack.of(stone, 10));
            InventoryScreen distributeScreen = fixture.screen(inventory, null);
            UiHost distributeHost = inventoryHost(distributeScreen, atlas, renderer, 1280, 800);
            draw(distributeHost, renderer, 1280, 800);
            UiHost.AccessibilityNode origin = distributeHost.accessibilityTree().stream()
                    .filter(node -> node.id().equals("slot.inventory.9")).findFirst().orElseThrow();
            UiHost.AccessibilityNode first = distributeHost.accessibilityTree().stream()
                    .filter(node -> node.id().equals("slot.inventory.10")).findFirst().orElseThrow();
            UiHost.AccessibilityNode second = distributeHost.accessibilityTree().stream()
                    .filter(node -> node.id().equals("slot.inventory.11")).findFirst().orElseThrow();
            distributeHost.pointerMove(origin.bounds().centerX(), origin.bounds().centerY(), false, false, false);
            distributeHost.pointerPress(origin.bounds().centerX(), origin.bounds().centerY(),
                    UiPointerEvent.Button.RIGHT, false, false, false);
            distributeHost.pointerMove(first.bounds().centerX(), first.bounds().centerY(), false, false, false);
            distributeHost.pointerMove(second.bounds().centerX(), second.bounds().centerY(), false, false, false);
            distributeHost.pointerRelease(second.bounds().centerX(), second.bounds().centerY(),
                    UiPointerEvent.Button.RIGHT, false, false, false);
            draw(distributeHost, renderer, 1280, 800);
            assertEquals(1, inventory.getStack(10).count());
            assertEquals(1, inventory.getStack(11).count());
            assertEquals(8, inventory.getStack(9).count());
            assertEquals(10, inventory.getStack(9).count() + inventory.getStack(10).count()
                    + inventory.getStack(11).count(), "right-drag must not duplicate items");
        }
    }

    private void inventorySearchSortAndFilterOperateOnStorageSlots() {
        try (BaseFixture fixture = BaseFixture.create()) {
            ProceduralAtlas atlas = ProceduralAtlas.generate(
                    fixture.runtime.registries().registry(Registries.BLOCK),
                    fixture.runtime.registries().registry(Registries.ENTITY_TYPE),
                    fixture.items);
            TextRenderer renderer = new TextRenderer(
                    FontCatalog.of(FakeGlyphSource.defaultSource()), new GlyphAtlas(64, 1, 4));
            Item stone = fixture.item("stone");
            Item stick = fixture.item("stick");
            Inventory inventory = new Inventory(36);
            inventory.setStack(9, ItemStack.of(stone, 5));
            inventory.setStack(10, ItemStack.of(stick, 2));
            inventory.setStack(0, ItemStack.of(stone, 1));
            InventoryScreen screen = new InventoryScreen(inventory, fixture.runtime.recipes(), fixture.items,
                    new FakeEquipment(), fixture.runtime.registries());
            UiHost host = inventoryHost(screen, atlas, renderer, 1280, 800);
            InventoryScreenView view = (InventoryScreenView) host.topScreen();
            draw(host, renderer, 1280, 800);

            assertEquals(List.of("slot.inventory.9", "slot.inventory.10"),
                    storageOrder(host).subList(0, 2));

            view.setSearchText("stone");
            draw(host, renderer, 1280, 800);
            assertTrue(storageOrder(host).contains("slot.inventory.9"));
            assertFalse(storageOrder(host).contains("slot.inventory.10"));
            assertTrue(host.accessibilityTree().stream().anyMatch(node -> node.id().equals("slot.inventory.0")),
                    "hotbar stays reachable while storage is filtered");

            view.setSearchText("");
            view.setFilterMode(InventoryScreenView.FilterMode.ITEMS);
            draw(host, renderer, 1280, 800);
            assertEquals(List.of("slot.inventory.10"), storageOrder(host),
                    "item filter hides blocks and empty storage slots");
            view.setFilterMode(InventoryScreenView.FilterMode.BLOCKS);
            draw(host, renderer, 1280, 800);
            assertEquals(List.of("slot.inventory.9"), storageOrder(host),
                    "block filter keeps only placeable blocks");

            view.setFilterMode(InventoryScreenView.FilterMode.ALL);
            view.setSortMode(InventoryScreenView.SortMode.NAME);
            draw(host, renderer, 1280, 800);
            assertEquals("slot.inventory.10", storageOrder(host).get(0), "stick sorts before stone by name");
            view.setSortMode(InventoryScreenView.SortMode.COUNT);
            draw(host, renderer, 1280, 800);
            assertEquals("slot.inventory.9", storageOrder(host).get(0), "five stone sort before two sticks");
            view.setSortMode(InventoryScreenView.SortMode.SLOT);
            draw(host, renderer, 1280, 800);
            assertEquals("slot.inventory.9", storageOrder(host).get(0));
        }
    }

    private void recipeBookSearchCategoryFilteringAndPagingUseRealRecipes() {
        try (BaseFixture fixture = BaseFixture.create()) {
            ProceduralAtlas atlas = ProceduralAtlas.generate(
                    fixture.runtime.registries().registry(Registries.BLOCK),
                    fixture.runtime.registries().registry(Registries.ENTITY_TYPE),
                    fixture.items);
            TextRenderer renderer = new TextRenderer(
                    FontCatalog.of(FakeGlyphSource.defaultSource()), new GlyphAtlas(64, 1, 4));
            Inventory inventory = new Inventory(36);
            Item log = fixture.item("oak_log");
            inventory.setStack(0, ItemStack.of(log, 4));
            InventoryScreen screen = new InventoryScreen(inventory, fixture.runtime.recipes(), fixture.items,
                    new FakeEquipment(), fixture.runtime.registries());
            UiHost host = inventoryHost(screen, atlas, renderer, 1280, 800);
            InventoryScreenView view = (InventoryScreenView) host.topScreen();
            view.selectTab(InventoryScreenView.TAB_CRAFTING);
            draw(host, renderer, 1280, 800);
            assertNotNull(host.accessibilityTree().stream()
                    .filter(node -> node.id().equals("inv.recipe.search")).findFirst().orElse(null));
            assertNotNull(host.accessibilityTree().stream()
                    .filter(node -> node.id().equals("inv.recipe.category")).findFirst().orElse(null));
            assertTrue(screen.recipeBook().size() > InventoryScreenView.RECIPE_PAGE_SIZE,
                    "base recipes populate multiple recipe-book pages");
            assertTrue(node(host, "inv.recipe.next").enabled());
            view.nextRecipePage();
            draw(host, renderer, 1280, 800);
            assertEquals(1, view.recipePage());
            view.previousRecipePage();
            draw(host, renderer, 1280, 800);
            assertEquals(0, view.recipePage());

            view.setRecipeSearchText("zzz-no-such-recipe");
            draw(host, renderer, 1280, 800);
            assertTrue(host.accessibilityTree().stream().anyMatch(node -> node.label()
                    .equals(UiStrings.english().text("inv.recipe.empty_filtered"))));
            view.setRecipeSearchText("oak planks");
            draw(host, renderer, 1280, 800);
            UiHost.AccessibilityNode recipe = host.accessibilityTree().stream()
                    .filter(node -> node.id().startsWith("recipe.")).findFirst().orElseThrow();
            assertFalse(recipe.label().contains(":"));

            view.setRecipeSearchText("");
            view.setRecipeCategory(InventoryScreenView.RecipeCategory.CRAFTABLE);
            draw(host, renderer, 1280, 800);
            assertTrue(host.accessibilityTree().stream().noneMatch(node -> node.label().contains("modvoxel.base:")));
            view.selectTab(InventoryScreenView.TAB_EQUIPMENT);
            draw(host, renderer, 1280, 800);
            assertTrue(host.accessibilityTree().stream().anyMatch(node -> node.id().startsWith("slot.equipment.")));
        }

        GameRegistry registry = new GameRegistry();
        ResourceLocation logId = ResourceLocation.of("test", "log");
        ResourceLocation plankId = ResourceLocation.of("test", "planks");
        Item logItem = new Item(ItemSettings.builder().build());
        Item plankItem = new Item(ItemSettings.builder().build());
        registry.register(Registries.ITEM, logId, logItem);
        registry.register(Registries.ITEM, plankId, plankItem);
        for (int index = 0; index < 8; index++) {
            registry.register(Registries.RECIPE, ResourceLocation.of("test", "recipe_" + index),
                    new ShapelessRecipe(List.of(ItemIngredient.of(logId)), plankId, index + 1));
        }
        registry.freeze();
        Inventory pagedInventory = new Inventory(36);
        pagedInventory.setStack(0, ItemStack.of(logItem, 16));
        InventoryScreen pagedModel = new InventoryScreen(pagedInventory, new RecipeManager(registry),
                registry.registry(Registries.ITEM), null, registry);
        TextRenderer pagedRenderer = new TextRenderer(
                FontCatalog.of(FakeGlyphSource.defaultSource()), new GlyphAtlas(64, 1, 4));
        UiHost pagedHost = inventoryHost(pagedModel, null, pagedRenderer, 1280, 800);
        InventoryScreenView pagedView = (InventoryScreenView) pagedHost.topScreen();
        pagedView.selectTab(InventoryScreenView.TAB_CRAFTING);
        draw(pagedHost, pagedRenderer, 1280, 800);
        UiHost.AccessibilityNode next = pagedHost.accessibilityTree().stream()
                .filter(node -> node.id().equals("inv.recipe.next")).findFirst().orElseThrow();
        assertTrue(next.enabled());
        UiHost.AccessibilityNode firstRecipe = pagedHost.accessibilityTree().stream()
                .filter(node -> node.id().startsWith("recipe.test:recipe_")).findFirst().orElseThrow();
        pagedHost.pointerMove(firstRecipe.bounds().centerX(), firstRecipe.bounds().centerY(),
                false, false, false);
        pagedHost.pointerPress(firstRecipe.bounds().centerX(), firstRecipe.bounds().centerY(),
                UiPointerEvent.Button.LEFT, false, false, false);
        pagedHost.pointerRelease(firstRecipe.bounds().centerX(), firstRecipe.bounds().centerY(),
                UiPointerEvent.Button.LEFT, false, false, false);
        draw(pagedHost, pagedRenderer, 1280, 800);
        assertFalse(pagedModel.craftingGrid().isEmpty(), "clicking a recipe row fills the crafting grid");
        pagedModel.clearCraftingGrid();
        clickAccessibilityNode(pagedHost, "inv.recipe.next");
        draw(pagedHost, pagedRenderer, 1280, 800);
        assertEquals(1, pagedView.recipePage());
        clickAccessibilityNode(pagedHost, "inv.recipe.prev");
        draw(pagedHost, pagedRenderer, 1280, 800);
        assertEquals(0, pagedView.recipePage());
    }

    private void craftingAndEquipmentTabsShowStorageAndHotbarAtStandardSizes() {
        try (BaseFixture fixture = BaseFixture.create()) {
            ProceduralAtlas atlas = ProceduralAtlas.generate(
                    fixture.runtime.registries().registry(Registries.BLOCK),
                    fixture.runtime.registries().registry(Registries.ENTITY_TYPE),
                    fixture.items);
            TextRenderer renderer = new TextRenderer(
                    FontCatalog.of(FakeGlyphSource.defaultSource()), new GlyphAtlas(64, 1, 4));
            Item stone = fixture.item("stone");
            Item stick = fixture.item("stick");
            for (int[] size : new int[][] {{960, 540}, {1280, 720}, {1568, 1056}}) {
                Inventory inventory = new Inventory(36);
                inventory.setStack(0, ItemStack.of(stone, 12));
                inventory.setStack(9, ItemStack.of(stick, 7));
                InventoryScreen screen = new InventoryScreen(inventory, fixture.runtime.recipes(), fixture.items,
                        new FakeEquipment(), fixture.runtime.registries());
                UiHost host = inventoryHost(screen, atlas, renderer, size[0], size[1]);
                InventoryScreenView view = (InventoryScreenView) host.topScreen();
                for (int tab : new int[] {InventoryScreenView.TAB_CRAFTING, InventoryScreenView.TAB_EQUIPMENT}) {
                    view.selectTab(tab);
                    draw(host, renderer, size[0], size[1]);
                    String label = "tab=" + tab + " at " + size[0] + "x" + size[1];
                    assertTrue(view.scrollView().maxScroll() <= 0.01f && !view.scrollView().scrollbar().visible(),
                            label + " should fit without scrolling; maxScroll=" + view.scrollView().maxScroll()
                                    + " scrollbar=" + view.scrollView().scrollbar().visible());
                    for (String slotId : new String[] {"slot.inventory.0", "slot.inventory.9", "slot.inventory.35"}) {
                        UiHost.AccessibilityNode slotNode = host.accessibilityTree().stream()
                                .filter(node -> node.id().equals(slotId)).findFirst().orElseThrow();
                        assertTrue(slotNode.bounds().y() >= 0.0f
                                        && slotNode.bounds().y1() <= view.host().viewport().virtualHeight() + 0.5f,
                                label + " " + slotId + " bounds=" + slotNode.bounds());
                        assertTrue(slotNode.bounds().height() >= 44.0f, label + " touch target " + slotId);
                    }
                    String anchor = tab == InventoryScreenView.TAB_CRAFTING ? "slot.crafting.0" : "slot.equipment.0";
                    assertTrue(host.accessibilityTree().stream().anyMatch(node -> node.id().equals(anchor)),
                            label + " missing " + anchor);
                }
            }

            // 制作和设备选项卡上的存储/热栏槽位保持完全交互。
            Inventory inventory = new Inventory(36);
            inventory.setStack(9, ItemStack.of(stone, 8));
            InventoryScreen screen = new InventoryScreen(inventory, fixture.runtime.recipes(), fixture.items,
                    new FakeEquipment(), fixture.runtime.registries());
            UiHost host = inventoryHost(screen, atlas, renderer, 1280, 720);
            InventoryScreenView view = (InventoryScreenView) host.topScreen();
            view.selectTab(InventoryScreenView.TAB_CRAFTING);
            draw(host, renderer, 1280, 720);
            UiHost.AccessibilityNode source = host.accessibilityTree().stream()
                    .filter(node -> node.id().equals("slot.inventory.9")).findFirst().orElseThrow();
            host.pointerMove(source.bounds().centerX(), source.bounds().centerY(), false, false, false);
            host.update(0.02f);
            assertTrue(host.tooltipVisible(), "storage slot tooltip works on the crafting tab");
            host.pointerPress(source.bounds().centerX(), source.bounds().centerY(),
                    UiPointerEvent.Button.LEFT, false, false, false);
            host.pointerRelease(source.bounds().centerX(), source.bounds().centerY(),
                    UiPointerEvent.Button.LEFT, false, false, false);
            assertEquals(8, screen.cursorStack().count());
            assertTrue(inventory.getStack(9).isEmpty());
            draw(host, renderer, 1280, 720);
            UiHost.AccessibilityNode target = host.accessibilityTree().stream()
                    .filter(node -> node.id().equals("slot.inventory.10")).findFirst().orElseThrow();
            host.pointerMove(target.bounds().centerX(), target.bounds().centerY(), false, false, false);
            host.pointerPress(target.bounds().centerX(), target.bounds().centerY(),
                    UiPointerEvent.Button.LEFT, false, false, false);
            host.pointerRelease(target.bounds().centerX(), target.bounds().centerY(),
                    UiPointerEvent.Button.LEFT, false, false, false);
            assertEquals(8, inventory.getStack(10).count());
            view.selectTab(InventoryScreenView.TAB_EQUIPMENT);
            draw(host, renderer, 1280, 720);
            UiHost.AccessibilityNode equippedStorage = host.accessibilityTree().stream()
                    .filter(node -> node.id().equals("slot.inventory.10")).findFirst().orElseThrow();
            host.pointerMove(equippedStorage.bounds().centerX(), equippedStorage.bounds().centerY(),
                    false, false, false);
            host.pointerPress(equippedStorage.bounds().centerX(), equippedStorage.bounds().centerY(),
                    UiPointerEvent.Button.LEFT, false, false, false);
            host.pointerRelease(equippedStorage.bounds().centerX(), equippedStorage.bounds().centerY(),
                    UiPointerEvent.Button.LEFT, false, false, false);
            assertEquals(8, screen.cursorStack().count());
            UiHost.AccessibilityNode equipmentSlot = host.accessibilityTree().stream()
                    .filter(node -> node.id().equals("slot.equipment.0")).findFirst().orElseThrow();
            host.pointerMove(equipmentSlot.bounds().centerX(), equipmentSlot.bounds().centerY(),
                    false, false, false);
            host.pointerPress(equipmentSlot.bounds().centerX(), equipmentSlot.bounds().centerY(),
                    UiPointerEvent.Button.LEFT, false, false, false);
            host.pointerRelease(equipmentSlot.bounds().centerX(), equipmentSlot.bounds().centerY(),
                    UiPointerEvent.Button.LEFT, false, false, false);
            assertEquals(8, screen.cursorStack().count(), "non-equipment items stay on the cursor");
            screen.returnCursorToInventory();
        }
    }

    private void recipePagingKeepsScrollPositionAndBoundaryFocusStable() {
        try (BaseFixture fixture = BaseFixture.create()) {
            ProceduralAtlas atlas = ProceduralAtlas.generate(
                    fixture.runtime.registries().registry(Registries.BLOCK),
                    fixture.runtime.registries().registry(Registries.ENTITY_TYPE),
                    fixture.items);
            TextRenderer renderer = new TextRenderer(
                    FontCatalog.of(FakeGlyphSource.defaultSource()), new GlyphAtlas(64, 1, 4));
            Inventory inventory = new Inventory(36);
            InventoryScreen screen = new InventoryScreen(inventory, fixture.runtime.recipes(), fixture.items,
                    new FakeEquipment(), fixture.runtime.registries());
            UiHost host = inventoryHost(screen, atlas, renderer, 640, 360);
            InventoryScreenView view = (InventoryScreenView) host.topScreen();
            view.selectTab(InventoryScreenView.TAB_CRAFTING);
            draw(host, renderer, 640, 360);

            int totalPages = Math.max(1, (screen.recipeBook().size() + 3) / 4);
            assertTrue(totalPages > 1, "fixture should span multiple compact recipe pages");
            UiScrollView firstScroll = view.scrollView();
            assertTrue(firstScroll.maxScroll() > 1.0f, "compact crafting page should scroll");
            UiHost.AccessibilityNode nextBefore = node(host, "inv.recipe.next");
            firstScroll.scrollTo(nextBefore.bounds().centerY() - firstScroll.bounds().centerY());
            draw(host, renderer, 640, 360);
            float bottomOffset = firstScroll.scrollOffset();
            assertTrue(bottomOffset > 1.0f);
            assertTrue(node(host, "inv.recipe.next").bounds().y() >= firstScroll.bounds().y());
            assertTrue(node(host, "inv.recipe.next").bounds().y1() <= firstScroll.bounds().y1());
            assertEquals(UiStrings.english().format("inv.recipe.page", 1, totalPages),
                    node(host, "inv.recipe.page").label());
            assertFalse(node(host, "inv.recipe.prev").enabled());
            assertTrue(node(host, "inv.recipe.next").enabled());

            clickAccessibilityNode(host, "inv.recipe.next");
            draw(host, renderer, 640, 360);
            assertEquals(1, view.recipePage());
            assertEquals(UiStrings.english().format("inv.recipe.page", 2, totalPages),
                    node(host, "inv.recipe.page").label());
            UiScrollView secondScroll = view.scrollView();
            assertTrue(secondScroll.scrollOffset() > 1.0f, "paging must keep scroll context");
            assertEquals(Math.min(bottomOffset, secondScroll.maxScroll()), secondScroll.scrollOffset(), 0.5f);
            assertPagerVisible(host, secondScroll);
            assertTrue(node(host, "inv.recipe.prev").enabled());

            while (view.recipePage() < totalPages - 1) {
                clickAccessibilityNode(host, "inv.recipe.next");
                draw(host, renderer, 640, 360);
                assertTrue(view.scrollView().scrollOffset() > 1.0f,
                        "scroll position stays stable on page " + (view.recipePage() + 1));
                assertPagerVisible(host, view.scrollView());
            }
            assertEquals(UiStrings.english().format("inv.recipe.page", totalPages, totalPages),
                    node(host, "inv.recipe.page").label());
            assertFalse(node(host, "inv.recipe.next").enabled());
            assertEquals("inv.recipe.prev", host.focusedNode().id(),
                    "disabled next button hands focus to previous page");

            int lastPage = view.recipePage();
            clickAccessibilityNode(host, "inv.recipe.next");
            draw(host, renderer, 640, 360);
            assertEquals(lastPage, view.recipePage(), "disabled next button must not advance");

            while (view.recipePage() > 0) {
                clickAccessibilityNode(host, "inv.recipe.prev");
                draw(host, renderer, 640, 360);
                assertTrue(view.scrollView().scrollOffset() > 1.0f,
                        "scroll position stays stable while returning to page " + (view.recipePage() + 1));
                assertPagerVisible(host, view.scrollView());
            }
            assertFalse(node(host, "inv.recipe.prev").enabled());
            assertTrue(node(host, "inv.recipe.next").enabled());
            assertEquals("inv.recipe.next", host.focusedNode().id(),
                    "disabled previous button hands focus to next page");
        }
    }

    private static void assertPagerVisible(UiHost host, UiScrollView scroll) {
        UiRect viewport = scroll.bounds();
        UiHost.AccessibilityNode page = node(host, "inv.recipe.page");
        assertTrue(page.bounds().y() >= viewport.y(), "recipe pager stays below the scroll top");
        assertTrue(page.bounds().y1() <= viewport.y1(), "recipe pager stays above the scroll bottom");
    }

    private void inventoryTabsRenderAtNarrowShortAndPhoneAuditSizes() {
        try (BaseFixture fixture = BaseFixture.create()) {
            ProceduralAtlas atlas = ProceduralAtlas.generate(
                    fixture.runtime.registries().registry(Registries.BLOCK),
                    fixture.runtime.registries().registry(Registries.ENTITY_TYPE),
                    fixture.items);
            TextRenderer renderer = new TextRenderer(
                    FontCatalog.of(FakeGlyphSource.defaultSource()), new GlyphAtlas(64, 1, 4));
            Inventory inventory = new Inventory(36);
            inventory.setStack(0, ItemStack.of(fixture.item("stone"), 4));
            InventoryScreen screen = new InventoryScreen(inventory, fixture.runtime.recipes(), fixture.items,
                    new FakeEquipment(), fixture.runtime.registries());
            for (int[] size : new int[][] {{589, 1237}, {640, 360}, {1920, 1080}}) {
                UiHost host = inventoryHost(screen, atlas, renderer, size[0], size[1]);
                InventoryScreenView view = (InventoryScreenView) host.topScreen();
                for (int tab = 0; tab <= 2; tab++) {
                    view.selectTab(tab);
                    UiMesh mesh = draw(host, renderer, size[0], size[1]);
                    assertTrue(mesh.solid().vertexCount() > 100, "inventory tab " + tab + " at " + size[0] + "x" + size[1]);
                }
            }
        }
    }
}
