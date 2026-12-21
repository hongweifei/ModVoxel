package dev.modvoxel.client.ui;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.EquipmentSlot;
import dev.modvoxel.api.content.Item;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.app.GameRuntime;
import dev.modvoxel.client.BundledModsFixture;
import dev.modvoxel.client.text.FontCatalog;
import dev.modvoxel.client.text.FakeGlyphSource;
import dev.modvoxel.client.text.GlyphAtlas;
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
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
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

final class InventoryTestSupport {
    static final class BundledFixture implements AutoCloseable {
        final GameRuntime runtime;
        final Registry<Item> items;
        private final BundledModsFixture bundled;

        private BundledFixture(BundledModsFixture bundled) {
            this.bundled = bundled;
            this.runtime = bundled.runtime();
            this.items = runtime.registries().registry(Registries.ITEM);
        }

        static BundledFixture create() {
            return new BundledFixture(BundledModsFixture.open("inventory-", 0L));
        }

        ResourceLocation itemId(String path) {
            return BundledModsFixture.ownedId("item", path);
        }

        Item item(String path) {
            return items.getOrThrow(itemId(path));
        }

        InventoryScreen screen(Inventory inventory, EquipmentHolder equipment) {
            return new InventoryScreen(inventory, runtime.recipes(), items, equipment);
        }

        @Override
        public void close() {
            bundled.close();
        }
    }

    static final class FakeEquipment implements EquipmentHolder {
        final Map<EquipmentSlot, ItemStack> slots = new EnumMap<>(EquipmentSlot.class);

        @Override
        public ItemStack get(EquipmentSlot slot) {
            return slots.getOrDefault(slot, ItemStack.EMPTY);
        }

        @Override
        public boolean set(EquipmentSlot slot, ItemStack stack) {
            if (!stack.isEmpty()) {
                if (stack.count() > slot.slotLimit()) {
                    return false;
                }
                var declared = stack.item().settings().equipmentSlot();
                if (declared.isPresent() && declared.get() != slot) {
                    return false;
                }
            }
            if (stack.isEmpty()) {
                slots.remove(slot);
            } else {
                slots.put(slot, stack);
            }
            return true;
        }
    }
    static UiHost inventoryHost(InventoryScreen screen, ProceduralAtlas atlas, TextRenderer renderer,
            int width, int height) {
        UiHost host = new UiHost(UiTheme.DARK, UiViewport.of(width, height, 1.0f), UiStrings.english());
        host.setReducedMotion(true);
        host.setTextRenderer(renderer);
        host.pushImmediate(new InventoryScreenView(screen, atlas, null));
        return host;
    }

    static UiMesh draw(UiHost host, TextRenderer renderer, int width, int height) {
        UiCanvas canvas = new UiCanvas(width, height);
        host.draw(canvas, renderer);
        return UiMesh.of(canvas);
    }

    static int textIndexCount(UiMesh mesh) {
        int count = mesh.textPages().stream().mapToInt(page -> page.mesh().indexCount()).sum();
        return count;
    }

    static List<String> storageOrder(UiHost host) {
        List<String> ids = new ArrayList<>();
        for (UiHost.AccessibilityNode node : host.accessibilityTree()) {
            String id = node.id();
            if (!id.startsWith("slot.inventory.")) {
                continue;
            }
            int index = Integer.parseInt(id.substring("slot.inventory.".length()));
            if (index >= InventoryScreen.HOTBAR_SLOTS) {
                ids.add(id);
            }
        }
        return ids;
    }

    static UiHost.AccessibilityNode node(UiHost host, String id) {
        return host.accessibilityTree().stream().filter(node -> node.id().equals(id)).findFirst().orElseThrow();
    }

    static void clickAccessibilityNode(UiHost host, String id) {
        UiHost.AccessibilityNode target = node(host, id);
        host.pointerMove(target.bounds().centerX(), target.bounds().centerY(), false, false, false);
        host.pointerPress(target.bounds().centerX(), target.bounds().centerY(),
                UiPointerEvent.Button.LEFT, false, false, false);
        host.pointerRelease(target.bounds().centerX(), target.bounds().centerY(),
                UiPointerEvent.Button.LEFT, false, false, false);
    }

}
