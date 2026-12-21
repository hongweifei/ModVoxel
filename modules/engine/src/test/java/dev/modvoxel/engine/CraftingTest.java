package dev.modvoxel.engine;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Ingredient;
import dev.modvoxel.api.content.ItemIngredient;
import dev.modvoxel.api.content.ItemSettings;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.content.ShapedRecipe;
import dev.modvoxel.api.content.ShapelessRecipe;
import dev.modvoxel.api.content.TagIngredient;
import dev.modvoxel.api.registry.GameRegistry;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.TagKey;
import dev.modvoxel.engine.crafting.CraftingGrid;
import dev.modvoxel.engine.crafting.CraftingResult;
import dev.modvoxel.engine.crafting.RecipeManager;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CraftingTest {

    @Test
    void craftingMatchingConsumesAndMasksCorrectGrids() {
        shapelessRecipeMatchesAnywhereAndConsumesOnePerCell();
        shapedRecipeUsesTagsAndIgnoresEmptyOuterRowsAndColumns();
        shapedToolRecipeNeedsExactPatternAndLayout();
        findsMaskedResultWithoutConsumingGrid();
    }

    @Test
    void recipeConstructionAndPatternValidationRejectInvalidDefinitions() {
        constructionValidatesRecipesAgainstRegistries();
        recipePatternsAreValidated();
    }

    void shapelessRecipeMatchesAnywhereAndConsumesOnePerCell() {
        TestContent content = TestContent.create();
        RecipeManager manager = content.newRecipeManager();
        assertEquals(3, manager.size());
        assertEquals(
                List.of(new ResourceLocation("test", "pickaxe"),
                        new ResourceLocation("test", "planks_from_log"),
                        new ResourceLocation("test", "sticks")),
                manager.recipeIds());

        CraftingGrid grid = new CraftingGrid(3, 3);
        grid.set(1, 2, ItemStack.of(content.oakLogItem, 1));

        Optional<CraftingResult> result = manager.craft(grid);

        assertTrue(result.isPresent());
        assertEquals(TestContent.id("planks_from_log"), result.get().recipeId());
        assertSame(content.oakPlanksItem, result.get().result().item());
        assertEquals(4, result.get().result().count());
        assertTrue(grid.isEmpty());

        // 两根原木不满足单一成分配方。
        grid.set(0, 0, ItemStack.of(content.oakLogItem, 1));
        grid.set(2, 2, ItemStack.of(content.oakLogItem, 1));
        Optional<CraftingResult> noMatch = manager.craft(grid);
        assertTrue(noMatch.isEmpty());
        assertEquals(1, grid.get(0, 0).count(), "failed craft must not consume ingredients");
        assertEquals(1, grid.get(2, 2).count());
    }

    void shapedRecipeUsesTagsAndIgnoresEmptyOuterRowsAndColumns() {
        TestContent content = TestContent.create();
        RecipeManager manager = content.newRecipeManager();
        CraftingGrid grid = new CraftingGrid(3, 3);

        grid.set(1, 1, ItemStack.of(content.oakPlanksItem, 2));
        grid.set(2, 1, ItemStack.of(content.oakPlanksItem, 2));

        CraftingResult sticks = manager.craft(grid).orElseThrow();
        assertEquals(TestContent.id("sticks"), sticks.recipeId());
        assertSame(content.stickItem, sticks.result().item());
        assertEquals(4, sticks.result().count());
        assertEquals(1, grid.get(1, 1).count());
        assertEquals(1, grid.get(2, 1).count());

        // 水平方向相同的两块木板与垂直方向的图案不匹配。
        grid.clear();
        grid.set(1, 1, ItemStack.of(content.oakPlanksItem, 1));
        grid.set(1, 2, ItemStack.of(content.oakPlanksItem, 1));
        assertTrue(manager.find(grid).isEmpty());
        assertEquals(2, grid.snapshot().stream().filter(stack -> !stack.isEmpty()).count());
    }

    void shapedToolRecipeNeedsExactPatternAndLayout() {
        TestContent content = TestContent.create();
        RecipeManager manager = content.newRecipeManager();
        CraftingGrid grid = new CraftingGrid(3, 3);

        grid.set(0, 0, ItemStack.of(content.stoneItem, 1));
        grid.set(0, 1, ItemStack.of(content.stoneItem, 1));
        grid.set(0, 2, ItemStack.of(content.stoneItem, 1));
        grid.set(1, 1, ItemStack.of(content.stickItem, 1));
        grid.set(2, 1, ItemStack.of(content.stickItem, 1));

        CraftingResult pickaxe = manager.craft(grid).orElseThrow();
        assertEquals(TestContent.id("pickaxe"), pickaxe.recipeId());
        assertSame(content.pickaxeItem, pickaxe.result().item());
        assertEquals(1, pickaxe.result().count());
        assertTrue(grid.isEmpty());

        // 将一根棍子移出中心柱不得匹配。
        grid.set(0, 0, ItemStack.of(content.stoneItem, 1));
        grid.set(0, 1, ItemStack.of(content.stoneItem, 1));
        grid.set(0, 2, ItemStack.of(content.stoneItem, 1));
        grid.set(1, 0, ItemStack.of(content.stickItem, 1));
        grid.set(2, 1, ItemStack.of(content.stickItem, 1));
        assertTrue(manager.craft(grid).isEmpty());
        assertEquals(3, grid.get(0, 0).count() + grid.get(0, 1).count() + grid.get(0, 2).count());
    }

    void findsMaskedResultWithoutConsumingGrid() {
        TestContent content = TestContent.create();
        RecipeManager manager = content.newRecipeManager();
        CraftingGrid grid = new CraftingGrid(2, 2);
        grid.set(0, 0, ItemStack.of(content.oakLogItem, 3));

        CraftingResult found = manager.find(grid).orElseThrow();

        assertEquals(TestContent.id("planks_from_log"), found.recipeId());
        assertEquals(3, grid.get(0, 0).count());
    }

    void constructionValidatesRecipesAgainstRegistries() {
        assertThrows(IllegalStateException.class, () -> new RecipeManager(new GameRegistry()));

        GameRegistry missingResult = new GameRegistry();
        missingResult.register(Registries.RECIPE, TestContent.id("bad"), new ShapelessRecipe(
                List.of(ItemIngredient.of(TestContent.id("stone"))), TestContent.id("missing"), 1));
        missingResult.freeze();
        IllegalStateException resultFailure = assertThrows(
                IllegalStateException.class, () -> new RecipeManager(missingResult));
        assertTrue(resultFailure.getMessage().contains("unregistered result item 'test:missing'"));

        GameRegistry missingIngredient = new GameRegistry();
        missingIngredient.register(Registries.ITEM, TestContent.id("result"),
                new dev.modvoxel.api.content.Item(ItemSettings.builder().build()));
        missingIngredient.register(Registries.RECIPE, TestContent.id("bad"), new ShapelessRecipe(
                List.of(ItemIngredient.of(TestContent.id("ghost"))), TestContent.id("result"), 1));
        missingIngredient.freeze();
        IllegalStateException ingredientFailure = assertThrows(
                IllegalStateException.class, () -> new RecipeManager(missingIngredient));
        assertTrue(ingredientFailure.getMessage().contains("unregistered ingredient item 'test:ghost'"));

        GameRegistry missingTag = new GameRegistry();
        missingTag.register(Registries.ITEM, TestContent.id("result"),
                new dev.modvoxel.api.content.Item(ItemSettings.builder().build()));
        Ingredient tagIngredient = new TagIngredient(TagKey.of(Registries.ITEM, TestContent.id("absent")));
        missingTag.register(Registries.RECIPE, TestContent.id("bad"), new ShapelessRecipe(
                List.of(tagIngredient), TestContent.id("result"), 1));
        missingTag.freeze();
        IllegalStateException tagFailure = assertThrows(
                IllegalStateException.class, () -> new RecipeManager(missingTag));
        assertTrue(tagFailure.getMessage().contains("undefined or empty item tag"));

        GameRegistry oversizedResult = new GameRegistry();
        oversizedResult.register(Registries.ITEM, TestContent.id("tool"),
                new dev.modvoxel.api.content.Item(ItemSettings.builder().maxStackSize(1).build()));
        oversizedResult.register(Registries.RECIPE, TestContent.id("bad"), new ShapelessRecipe(
                List.of(ItemIngredient.of(TestContent.id("tool"))), TestContent.id("tool"), 4));
        oversizedResult.freeze();
        IllegalStateException countFailure = assertThrows(
                IllegalStateException.class, () -> new RecipeManager(oversizedResult));
        assertTrue(countFailure.getMessage().contains("max stack size is 1"));
    }

    void recipePatternsAreValidated() {
        ResourceLocation result = TestContent.id("result");
        assertThrows(IllegalArgumentException.class, () -> new ShapedRecipe(
                List.of("S", "SS"), Map.of('S', ItemIngredient.of(TestContent.id("stone"))), result, 1));
        assertThrows(IllegalArgumentException.class, () -> new ShapedRecipe(
                List.of(" S"), Map.of('S', ItemIngredient.of(TestContent.id("stone"))), result, 1));
        assertThrows(IllegalArgumentException.class, () -> new ShapedRecipe(
                List.of("X"), Map.of('S', ItemIngredient.of(TestContent.id("stone"))), result, 1));
        assertThrows(IllegalArgumentException.class, () -> new ShapedRecipe(
                List.of("SS"), Map.of('S', ItemIngredient.of(TestContent.id("stone")),
                        'T', ItemIngredient.of(TestContent.id("dirt"))), result, 1));
        assertThrows(IllegalArgumentException.class, () -> new ShapedRecipe(
                List.of("SSSS"), Map.of('S', ItemIngredient.of(TestContent.id("stone"))), result, 1));
        assertThrows(IllegalArgumentException.class, () -> new ShapelessRecipe(
                List.of(), result, 1));
        assertThrows(IllegalArgumentException.class, () -> new ShapelessRecipe(
                List.of(ItemIngredient.of(TestContent.id("stone"))), result, 0));
    }
}
