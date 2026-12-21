package dev.modvoxel.mods.kit;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.CookingMethod;
import dev.modvoxel.api.content.CookingRecipe;
import dev.modvoxel.api.content.ItemIngredient;
import dev.modvoxel.api.content.ShapedRecipe;
import dev.modvoxel.api.content.ShapelessRecipe;
import dev.modvoxel.api.content.StonecuttingRecipe;

import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 由捆绑内容系列共享的可重复使用的配方模板。所有助手都是确定性的和原创的；调用者提供解析的注册表 id，配方 id 由注册商提供。
 */
public final class ContentRecipes {

    private ContentRecipes() {
    }

    public static ShapedRecipe slab(ResourceLocation ingredient, ResourceLocation result) {
        return shaped(List.of("BBB"), 'B', ingredient, result, 6);
    }

    public static ShapedRecipe stairs(ResourceLocation ingredient, ResourceLocation result) {
        return shaped(List.of("B  ", "BB ", "BBB"), 'B', ingredient, result, 4);
    }

    public static ShapedRecipe wall(ResourceLocation ingredient, ResourceLocation result) {
        return shaped(List.of("BBB", "BBB"), 'B', ingredient, result, 6);
    }

    public static ShapedRecipe vertical2(ResourceLocation ingredient, ResourceLocation result, int count) {
        return shaped(List.of("B", "B"), 'B', ingredient, result, count);
    }

    public static ShapedRecipe shaped(
            List<String> pattern,
            char symbol,
            ResourceLocation ingredient,
            ResourceLocation result,
            int count) {
        Objects.requireNonNull(pattern, "pattern");
        Objects.requireNonNull(ingredient, "ingredient");
        Objects.requireNonNull(result, "result");
        return new ShapedRecipe(pattern, Map.of(symbol, ItemIngredient.of(ingredient)), result, count);
    }

    public static ShapelessRecipe shapeless2x2(
            ResourceLocation ingredient, ResourceLocation result, int count) {
        ItemIngredient item = ItemIngredient.of(Objects.requireNonNull(ingredient, "ingredient"));
        return new ShapelessRecipe(
                List.of(item, item, item, item), Objects.requireNonNull(result, "result"), count);
    }

    public static CookingRecipe cooking(
            ResourceLocation ingredient,
            ResourceLocation result,
            int count,
            int cookTicks,
            CookingMethod method) {
        return new CookingRecipe(
                ItemIngredient.of(Objects.requireNonNull(ingredient, "ingredient")),
                Objects.requireNonNull(result, "result"),
                count,
                cookTicks,
                Objects.requireNonNull(method, "method"));
    }

    public static StonecuttingRecipe stonecutting(
            ResourceLocation ingredient, ResourceLocation result, int count) {
        return new StonecuttingRecipe(
                ItemIngredient.of(Objects.requireNonNull(ingredient, "ingredient")),
                Objects.requireNonNull(result, "result"),
                count);
    }
}
