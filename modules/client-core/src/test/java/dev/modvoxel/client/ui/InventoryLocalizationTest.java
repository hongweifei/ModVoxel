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

class InventoryLocalizationTest {
    @Test
    void baseContentNamesAndItemIdsResolveThroughRegistryAndLocale() {
        allBaseContentNamesAreLocalizedWithoutRawIdsOrEnglishLeftovers();
        itemIdsAndNamesComeFromTheRegistry();
    }

    private void allBaseContentNamesAreLocalizedWithoutRawIdsOrEnglishLeftovers() {
        try (BaseFixture fixture = BaseFixture.create()) {
            List<String> zhLeftovers = new ArrayList<>();
            List<String> rawEnglish = new ArrayList<>();
            for (Item item : fixture.items.values()) {
                ResourceLocation id = fixture.items.keyOf(item).map(key -> key.location())
                        .orElse(ResourceLocation.of("modvoxel.base", "unknown"));
                String zh = UiNames.display(id, UiStrings.SIMPLIFIED_CHINESE);
                String en = UiNames.display(id, UiStrings.ENGLISH);
                if (zh.contains(":") || zh.matches(".*[A-Za-z].*")) {
                    zhLeftovers.add(id + " -> " + zh);
                }
                if (en.contains(":") || en.contains("_")) {
                    rawEnglish.add(id + " -> " + en);
                }
            }
            for (Block block : fixture.runtime.registries().registry(Registries.BLOCK).values()) {
                ResourceLocation id = fixture.runtime.registries().registry(Registries.BLOCK).keyOf(block)
                        .map(key -> key.location()).orElse(ResourceLocation.of("modvoxel.base", "unknown"));
                String zh = UiNames.display(id, UiStrings.SIMPLIFIED_CHINESE);
                String en = UiNames.display(id, UiStrings.ENGLISH);
                if (zh.contains(":") || zh.matches(".*[A-Za-z].*")) {
                    zhLeftovers.add(id + " -> " + zh);
                }
                if (en.contains(":") || en.contains("_")) {
                    rawEnglish.add(id + " -> " + en);
                }
            }
            assertTrue(zhLeftovers.isEmpty(), "untranslated zh names (" + zhLeftovers.size() + "): "
                    + zhLeftovers.subList(0, Math.min(40, zhLeftovers.size())));
            assertTrue(rawEnglish.isEmpty(), "raw English names (" + rawEnglish.size() + "): "
                    + rawEnglish.subList(0, Math.min(40, rawEnglish.size())));
            for (String key : List.of("overworld", "nether", "the_end", "cold_peaks", "snowy_plains",
                    "plains", "desert", "forest", "taiga", "swamp", "ocean", "river", "beach",
                    "mountains", "hills", "savanna", "jungle", "badlands")) {
                String zh = UiNames.display("modvoxel.base:" + key, UiStrings.SIMPLIFIED_CHINESE);
                assertFalse(zh.contains(":") || zh.matches(".*[A-Za-z].*"), key + " -> " + zh);
            }
        }
    }

    private void itemIdsAndNamesComeFromTheRegistry() {
        try (BaseFixture fixture = BaseFixture.create()) {
            InventoryScreen screen = fixture.screen(new Inventory(36), null);
            Item stone = fixture.item("stone");
            assertEquals(ResourceLocation.of(BASE_NAMESPACE, "stone"), screen.itemId(stone));
            assertEquals("Stone", screen.displayName(stone));
            assertThrows(IllegalArgumentException.class,
                    () -> new InventoryScreen(new Inventory(9), fixture.runtime.recipes(), fixture.items, null));
            assertThrows(IndexOutOfBoundsException.class, () -> SlotTarget.inventory(36));
            assertThrows(IndexOutOfBoundsException.class, () -> SlotTarget.crafting(9));
            assertThrows(IndexOutOfBoundsException.class, () -> SlotTarget.equipment(5));
        }
    }
}
