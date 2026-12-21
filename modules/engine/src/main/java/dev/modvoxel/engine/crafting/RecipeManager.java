package dev.modvoxel.engine.crafting;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.CookingMethod;
import dev.modvoxel.api.content.CookingRecipe;
import dev.modvoxel.api.content.Ingredient;
import dev.modvoxel.api.content.Item;
import dev.modvoxel.api.content.ItemIngredient;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.content.Recipe;
import dev.modvoxel.api.content.ShapedRecipe;
import dev.modvoxel.api.content.ShapelessRecipe;
import dev.modvoxel.api.content.StonecuttingRecipe;
import dev.modvoxel.api.content.TagIngredient;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.api.registry.RegistryAccess;
import dev.modvoxel.api.registry.RegistryKey;
import dev.modvoxel.api.registry.TagRegistry;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * 根据冻结的配方、物品和标签注册表构建经过验证的确定性配方索引。
 *
 * <p>构造会预先验证每个配方：结果物品必须存在并适合其最大堆栈大小，内联成分物品必须存在，标签成分必须引用其成员已注册的非空标签。配方按配方 id 升序匹配。</p>
 *
 * <p>形状配方忽略制作网格的空外部行和列；shapeless 配方使用二分匹配，因此成分顺序无关。烹饪配方按 {@link CookingMethod} 进行索引，并按配方 id 顺序进行匹配；Stonecutting 配方被索引为所有与输入堆栈匹配的配方的有序列表。</p>
 */
public final class RecipeManager {

    private record IndexedRecipe(ResourceLocation id, Recipe recipe) {
    }

    private final Registry<Item> items;
    private final TagRegistry tags;
    private final List<IndexedRecipe> recipes;
    private final List<IndexedRecipe> cookingRecipes;
    private final List<IndexedRecipe> stonecuttingRecipes;
    private final RecipeMatcher matcher;
    private final IdentityHashMap<Item, List<IndexedRecipe>> craftingCandidates = new IdentityHashMap<>();
    private final IdentityHashMap<Item, List<IndexedRecipe>> cookingCandidates = new IdentityHashMap<>();
    private final IdentityHashMap<Item, List<IndexedRecipe>> stonecuttingCandidates = new IdentityHashMap<>();

    /**
     * 构建配方索引。
     *
     * @throws IllegalStateException 如果注册表未冻结或配方无效
     */
    public RecipeManager(RegistryAccess registries) {
        Objects.requireNonNull(registries, "registries");
        if (!registries.isFrozen()) {
            throw new IllegalStateException("RecipeManager requires a frozen registry set");
        }
        this.items = registries.registry(Registries.ITEM);
        this.tags = registries.tags();
        this.matcher = new RecipeMatcher(items, tags);

        Registry<Recipe> recipeRegistry = registries.registry(Registries.RECIPE);
        List<IndexedRecipe> all = new ArrayList<>(recipeRegistry.size());
        List<IndexedRecipe> cooking = new ArrayList<>();
        List<IndexedRecipe> stonecutting = new ArrayList<>();
        for (RegistryKey<Recipe> key : recipeRegistry.keys()) {
            Recipe recipe = recipeRegistry.getOrThrow(key);
            matcher.validateRecipe(key.location(), recipe);
            IndexedRecipe indexed = new IndexedRecipe(key.location(), recipe);
            all.add(indexed);
            if (recipe instanceof CookingRecipe) {
                cooking.add(indexed);
            } else if (recipe instanceof StonecuttingRecipe) {
                stonecutting.add(indexed);
            }
        }
        Comparator<IndexedRecipe> byId = Comparator.comparing(IndexedRecipe::id);
        all.sort(byId);
        cooking.sort(byId);
        stonecutting.sort(byId);
        this.recipes = List.copyOf(all);
        this.cookingRecipes = List.copyOf(cooking);
        this.stonecuttingRecipes = List.copyOf(stonecutting);
        for (IndexedRecipe entry : recipes) {
            Recipe recipe = entry.recipe();
            if (recipe instanceof ShapedRecipe shaped) {
                for (Ingredient ingredient : shaped.key().values()) {
                    indexIngredient(craftingCandidates, ingredient, entry);
                }
            } else if (recipe instanceof ShapelessRecipe shapeless) {
                for (Ingredient ingredient : shapeless.ingredients()) {
                    indexIngredient(craftingCandidates, ingredient, entry);
                }
            }
        }
        for (IndexedRecipe entry : cookingRecipes) {
            indexIngredient(cookingCandidates, ((CookingRecipe) entry.recipe()).ingredient(), entry);
        }
        for (IndexedRecipe entry : stonecuttingRecipes) {
            indexIngredient(stonecuttingCandidates, ((StonecuttingRecipe) entry.recipe()).ingredient(), entry);
        }
    }

    private void indexIngredient(
            IdentityHashMap<Item, List<IndexedRecipe>> index, Ingredient ingredient, IndexedRecipe entry) {
        if (ingredient instanceof ItemIngredient itemIngredient) {
            for (ResourceLocation location : itemIngredient.items()) {
                Item item = items.get(location).orElse(null);
                if (item != null) {
                    addCandidate(index, item, entry);
                }
            }
        } else if (ingredient instanceof TagIngredient tagIngredient) {
            for (RegistryKey<Item> key : tags.members(tagIngredient.tag())) {
                Item item = items.get(key).orElse(null);
                if (item != null) {
                    addCandidate(index, item, entry);
                }
            }
        }
    }

    private static void addCandidate(
            IdentityHashMap<Item, List<IndexedRecipe>> index, Item item, IndexedRecipe entry) {
        List<IndexedRecipe> list = index.get(item);
        if (list == null) {
            list = new ArrayList<>(2);
            index.put(item, list);
        }
        if (!list.contains(entry)) {
            list.add(entry);
        }
    }

    /** 所有配方种类中已注册的配方总数。 */
    public int size() {
        return recipes.size();
    }

    /** 按匹配顺序注册了配方 id。 */
    public List<ResourceLocation> recipeIds() {
        return recipes.stream().map(IndexedRecipe::id).toList();
    }

    public int cookingRecipeCount() {
        return cookingRecipes.size();
    }

    public int stonecuttingRecipeCount() {
        return stonecuttingRecipes.size();
    }

    /** 以确定性匹配顺序烹饪配方 id。 */
    public List<ResourceLocation> cookingRecipeIds() {
        return cookingRecipes.stream().map(IndexedRecipe::id).toList();
    }

    /** 以确定性匹配顺序切割配方 id。 */
    public List<ResourceLocation> stonecuttingRecipeIds() {
        return stonecuttingRecipes.stream().map(IndexedRecipe::id).toList();
    }

    /** 在不修改网格的情况下找到第一个匹配的工艺配方。 */
    public Optional<CraftingResult> find(CraftingGrid grid) {
        Objects.requireNonNull(grid, "grid");
        RecipeMatcher.GridSummary summary = matcher.summarize(grid);
        if (summary.nonEmpty() == 0) {
            return Optional.empty();
        }
        List<IndexedRecipe> candidates = null;
        for (int row = 0; row < grid.height(); row++) {
            for (int column = 0; column < grid.width(); column++) {
                ItemStack stack = grid.get(row, column);
                if (stack.isEmpty()) {
                    continue;
                }
                List<IndexedRecipe> list = craftingCandidates.get(stack.item());
                if (list == null) {
                    return Optional.empty();
                }
                if (candidates == null || list.size() < candidates.size()) {
                    candidates = list;
                }
            }
        }
        if (candidates == null) {
            return Optional.empty();
        }
        int size = candidates.size();
        for (int index = 0; index < size; index++) {
            IndexedRecipe entry = candidates.get(index);
            if (matcher.matchesCrafting(entry.recipe(), grid, summary)) {
                return Optional.of(new CraftingResult(entry.id(), matcher.resolveResult(entry.recipe())));
            }
        }
        return Optional.empty();
    }

    /**
     * 找到匹配的工艺配方，从每个非空网格单元中消耗一个物品，并返回结果。如果没有配方匹配，则网格不变。
     */
    public Optional<CraftingResult> craft(CraftingGrid grid) {
        Objects.requireNonNull(grid, "grid");
        Optional<CraftingResult> match = find(grid);
        if (match.isEmpty()) {
            return Optional.empty();
        }
        grid.consumeOneFromEachNonEmptyCell();
        return match;
    }

    /** 查找 {@code input} 的第一个匹配熔炼配方。 */
    public Optional<CookingResult> findCooking(ItemStack input) {
        return findCooking(input, CookingMethod.SMELTING);
    }

    /**
     * 查找 {@code method} 的第一个烹饪配方，其成分与 {@code input} 匹配，按配方 id 顺序。对于空输入或没有配方匹配时返回空。
     */
    public Optional<CookingResult> findCooking(ItemStack input, CookingMethod method) {
        Objects.requireNonNull(input, "input");
        Objects.requireNonNull(method, "method");
        if (input.isEmpty()) {
            return Optional.empty();
        }
        List<IndexedRecipe> candidates = cookingCandidates.get(input.item());
        if (candidates == null) {
            return Optional.empty();
        }
        int size = candidates.size();
        for (int index = 0; index < size; index++) {
            IndexedRecipe entry = candidates.get(index);
            CookingRecipe recipe = (CookingRecipe) entry.recipe();
            if (recipe.method() == method && matcher.matchesIngredient(recipe.ingredient(), input)) {
                return Optional.of(new CookingResult(
                        entry.id(), matcher.resolveResult(recipe), recipe.cookTicks(), recipe.method()));
            }
        }
        return Optional.empty();
    }

    /** 所有烹饪结果在每种方法中都匹配 {@code input}，按配方 id 顺序。 */
    public List<CookingResult> findCookingAll(ItemStack input) {
        Objects.requireNonNull(input, "input");
        if (input.isEmpty()) {
            return List.of();
        }
        List<IndexedRecipe> candidates = cookingCandidates.get(input.item());
        if (candidates == null) {
            return List.of();
        }
        List<CookingResult> results = new ArrayList<>(candidates.size());
        int size = candidates.size();
        for (int index = 0; index < size; index++) {
            IndexedRecipe entry = candidates.get(index);
            CookingRecipe recipe = (CookingRecipe) entry.recipe();
            if (matcher.matchesIngredient(recipe.ingredient(), input)) {
                results.add(new CookingResult(
                        entry.id(), matcher.resolveResult(recipe), recipe.cookTicks(), recipe.method()));
            }
        }
        return List.copyOf(results);
    }

    /** 所有与 {@code input} 匹配的切石结果都按确定的配方 id 顺序匹配。 */
    public List<StonecuttingResult> findStonecutting(ItemStack input) {
        Objects.requireNonNull(input, "input");
        if (input.isEmpty()) {
            return List.of();
        }
        List<IndexedRecipe> candidates = stonecuttingCandidates.get(input.item());
        if (candidates == null) {
            return List.of();
        }
        List<StonecuttingResult> results = new ArrayList<>(candidates.size());
        int size = candidates.size();
        for (int index = 0; index < size; index++) {
            IndexedRecipe entry = candidates.get(index);
            StonecuttingRecipe recipe = (StonecuttingRecipe) entry.recipe();
            if (matcher.matchesIngredient(recipe.ingredient(), input)) {
                results.add(new StonecuttingResult(entry.id(), matcher.resolveResult(recipe)));
            }
        }
        return List.copyOf(results);
    }

    /** 查找第一个与 {@code input} 匹配并产生 {@code resultItem} 的石料切割结果。 */
    public Optional<StonecuttingResult> findStonecutting(ItemStack input, ResourceLocation resultItem) {
        Objects.requireNonNull(input, "input");
        Objects.requireNonNull(resultItem, "resultItem");
        if (input.isEmpty()) {
            return Optional.empty();
        }
        List<IndexedRecipe> candidates = stonecuttingCandidates.get(input.item());
        if (candidates == null) {
            return Optional.empty();
        }
        int size = candidates.size();
        for (int index = 0; index < size; index++) {
            IndexedRecipe entry = candidates.get(index);
            StonecuttingRecipe recipe = (StonecuttingRecipe) entry.recipe();
            if (!matcher.matchesIngredient(recipe.ingredient(), input)) {
                continue;
            }
            ItemStack result = matcher.resolveResult(recipe);
            RegistryKey<Item> key = matcher.itemKey(result.item());
            if (key != null && key.location().equals(resultItem)) {
                return Optional.of(new StonecuttingResult(entry.id(), result));
            }
        }
        return Optional.empty();
    }

}
