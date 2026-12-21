package dev.modvoxel.client.ui.internal.inventory;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Ingredient;
import dev.modvoxel.api.content.Item;
import dev.modvoxel.api.content.ItemIngredient;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.content.Recipe;
import dev.modvoxel.api.content.ShapedRecipe;
import dev.modvoxel.api.content.ShapelessRecipe;
import dev.modvoxel.api.content.TagIngredient;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.api.registry.RegistryAccess;
import dev.modvoxel.api.registry.RegistryKey;
import dev.modvoxel.client.ui.InventoryScreen;
import dev.modvoxel.client.ui.InventoryScreen.RecipeEntry;
import dev.modvoxel.engine.crafting.CraftingGrid;
import dev.modvoxel.engine.inventory.Inventory;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/** 真实的配方-注册表书籍分辨率和 3x3 网格填充/罐头填充规划。 */
public final class InventoryRecipeCatalog {

    private InventoryRecipeCatalog() {
    }

    public static List<RecipeEntry> recipeBook(RegistryAccess registryAccess, Registry<Item> items) {
        if (registryAccess == null) {
            return List.of();
        }
        List<RecipeEntry> entries = new ArrayList<>();
        Registry<Recipe> recipeRegistry = registryAccess.registry(Registries.RECIPE);
        for (RegistryKey<Recipe> key : recipeRegistry.keys()) {
            Recipe recipe = recipeRegistry.getOrThrow(key);
            if (!(recipe instanceof ShapedRecipe) && !(recipe instanceof ShapelessRecipe)) {
                continue;
            }
            ItemStack result = stackFor(items, recipe.resultItem(), recipe.resultCount());
            if (result.isEmpty()) {
                continue;
            }
            List<ItemStack> pattern = new ArrayList<>();
            if (recipe instanceof ShapedRecipe shaped) {
                for (int row = 0; row < shaped.height(); row++) {
                    for (int column = 0; column < shaped.width(); column++) {
                        Ingredient ingredient = shaped.ingredientAt(row, column).orElse(null);
                        pattern.add(ingredient == null ? ItemStack.EMPTY : representative(registryAccess, items, ingredient));
                    }
                }
            } else if (recipe instanceof ShapelessRecipe shapeless) {
                for (Ingredient ingredient : shapeless.ingredients()) {
                    pattern.add(representative(registryAccess, items, ingredient));
                }
            }
            entries.add(new RecipeEntry(key.location(), result, displayName(items, result.item()),
                    recipe instanceof ShapelessRecipe, pattern));
        }
        entries.sort(Comparator.comparing(RecipeEntry::displayName, String.CASE_INSENSITIVE_ORDER)
                .thenComparing(entry -> entry.id().toString()));
        return List.copyOf(entries);
    }

    public static Optional<Recipe> recipeById(RegistryAccess registryAccess, ResourceLocation id) {
        if (registryAccess == null) {
            return Optional.empty();
        }
        return registryAccess.registry(Registries.RECIPE).get(id);
    }

    public static ItemStack representative(RegistryAccess registryAccess, Registry<Item> items, Ingredient ingredient) {
        if (ingredient instanceof ItemIngredient itemIngredient) {
            for (ResourceLocation itemId : itemIngredient.orderedItems()) {
                Item item = items.get(itemId).orElse(null);
                if (item != null) {
                    return ItemStack.of(item, 1);
                }
            }
            return ItemStack.EMPTY;
        }
        if (ingredient instanceof TagIngredient tagIngredient && registryAccess != null) {
            for (RegistryKey<Item> key : registryAccess.tags().members(tagIngredient.tag())) {
                Item item = items.get(key).orElse(null);
                if (item != null) {
                    return ItemStack.of(item, 1);
                }
            }
        }
        return ItemStack.EMPTY;
    }

    public static ItemStack stackFor(Registry<Item> items, ResourceLocation itemId, int count) {
        return items.get(itemId).map(item -> ItemStack.of(item, count)).orElse(ItemStack.EMPTY);
    }

    private static String displayName(Registry<Item> items, Item item) {
        return dev.modvoxel.client.ui.UiNames.display(
                items.keyOf(item).map(key -> key.location()).orElse(ResourceLocation.of("modvoxel", "unknown")),
                dev.modvoxel.client.ui.UiStrings.ENGLISH);
    }

    public static boolean fillRecipe(Inventory inventory, CraftingGrid craftingGrid, RegistryAccess registryAccess,
            Registry<Item> items, RecipeEntry entry) {
        if (!craftingGrid.isEmpty()) {
            return false;
        }
        Optional<Recipe> found = recipeById(registryAccess, entry.id());
        if (found.isEmpty()) {
            return false;
        }
        Recipe recipe = found.get();
        List<ItemStack> needed = new ArrayList<>();
        List<Integer> cells = new ArrayList<>();
        if (recipe instanceof ShapedRecipe shaped) {
            for (int row = 0; row < shaped.height(); row++) {
                for (int column = 0; column < shaped.width(); column++) {
                    Ingredient ingredient = shaped.ingredientAt(row, column).orElse(null);
                    if (ingredient != null) {
                        cells.add(row * InventoryScreen.CRAFTING_SIZE + column);
                        needed.add(representative(registryAccess, items, ingredient));
                    }
                }
            }
        } else if (recipe instanceof ShapelessRecipe shapeless) {
            int cell = 0;
            for (Ingredient ingredient : shapeless.ingredients()) {
                cells.add(cell++);
                needed.add(representative(registryAccess, items, ingredient));
            }
        } else {
            return false;
        }
        List<Integer> sourceSlots = new ArrayList<>();
        boolean[] used = new boolean[InventoryScreen.INVENTORY_SIZE];
        for (ItemStack want : needed) {
            if (want.isEmpty()) {
                return false;
            }
            int foundSlot = -1;
            for (int slot = 0; slot < InventoryScreen.INVENTORY_SIZE; slot++) {
                if (used[slot]) {
                    continue;
                }
                ItemStack available = inventory.getStack(slot);
                if (!available.isEmpty() && available.item() == want.item()) {
                    foundSlot = slot;
                    break;
                }
            }
            if (foundSlot < 0) {
                return false;
            }
            used[foundSlot] = true;
            sourceSlots.add(foundSlot);
        }
        for (int index = 0; index < cells.size(); index++) {
            int slot = sourceSlots.get(index);
            ItemStack stack = inventory.getStack(slot);
            craftingGrid.set(cells.get(index) / InventoryScreen.CRAFTING_SIZE,
                    cells.get(index) % InventoryScreen.CRAFTING_SIZE, stack.withCount(1));
            inventory.setStack(slot, stack.shrink(1));
        }
        return true;
    }

    public static boolean canFillRecipe(Inventory inventory, CraftingGrid craftingGrid, RegistryAccess registryAccess,
            Registry<Item> items, RecipeEntry entry) {
        if (!craftingGrid.isEmpty()) {
            return false;
        }
        Optional<Recipe> found = recipeById(registryAccess, entry.id());
        if (found.isEmpty()) {
            return false;
        }
        Recipe recipe = found.get();
        List<Ingredient> required = new ArrayList<>();
        if (recipe instanceof ShapedRecipe shaped) {
            for (int row = 0; row < shaped.height(); row++) {
                for (int column = 0; column < shaped.width(); column++) {
                    shaped.ingredientAt(row, column).ifPresent(required::add);
                }
            }
        } else if (recipe instanceof ShapelessRecipe shapeless) {
            required.addAll(shapeless.ingredients());
        } else {
            return false;
        }
        boolean[] used = new boolean[InventoryScreen.INVENTORY_SIZE];
        for (Ingredient ingredient : required) {
            ItemStack want = representative(registryAccess, items, ingredient);
            if (want.isEmpty()) {
                return false;
            }
            int foundSlot = -1;
            for (int slot = 0; slot < InventoryScreen.INVENTORY_SIZE; slot++) {
                if (used[slot]) {
                    continue;
                }
                ItemStack available = inventory.getStack(slot);
                if (!available.isEmpty() && available.item() == want.item()) {
                    foundSlot = slot;
                    break;
                }
            }
            if (foundSlot < 0) {
                return false;
            }
            used[foundSlot] = true;
        }
        return true;
    }
}
