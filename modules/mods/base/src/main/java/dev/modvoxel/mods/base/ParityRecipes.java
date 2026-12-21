package dev.modvoxel.mods.base;

import static dev.modvoxel.mods.base.ParityContent.*;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Biome;
import dev.modvoxel.api.content.BiomeSettings;
import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.BlockEntitySettings;
import dev.modvoxel.api.content.BlockEntityType;
import dev.modvoxel.api.content.BlockSettings;
import dev.modvoxel.api.content.CookingMethod;
import dev.modvoxel.api.content.CookingRecipe;
import dev.modvoxel.api.content.Enchantment;
import dev.modvoxel.api.content.EnchantmentRarity;
import dev.modvoxel.api.content.EnchantmentSettings;
import dev.modvoxel.api.content.EntityCategory;
import dev.modvoxel.api.content.EntitySettings;
import dev.modvoxel.api.content.EntityType;
import dev.modvoxel.api.content.Item;
import dev.modvoxel.api.content.ItemIngredient;
import dev.modvoxel.api.content.ItemSettings;
import dev.modvoxel.api.content.LootTable;
import dev.modvoxel.api.content.Menu;
import dev.modvoxel.api.content.MenuSettings;
import dev.modvoxel.api.content.MobEffect;
import dev.modvoxel.api.content.MobEffectSettings;
import dev.modvoxel.api.content.Particle;
import dev.modvoxel.api.content.ParticleSettings;
import dev.modvoxel.api.content.Recipe;
import dev.modvoxel.api.content.ShapedRecipe;
import dev.modvoxel.api.content.SoundEvent;
import dev.modvoxel.api.content.ToolClass;
import dev.modvoxel.api.mod.ModContext;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.api.registry.RegistryKey;
import dev.modvoxel.engine.block.BlockEntityFactory;
import dev.modvoxel.engine.block.ChestBlockEntity;
import dev.modvoxel.engine.block.FurnaceBlockEntity;
import dev.modvoxel.engine.block.SignBlockEntity;

import java.util.List;
import java.util.Map;

/** 家庭板/楼梯/墙壁和下层烹饪配方平价方块。 */
final class ParityRecipes {

    private ParityRecipes() {
    }

    static void registerRecipes(ModContext context) {
        Registry<Item> items = context.registries().registry(Registries.ITEM);
        Registry<Recipe> recipes = context.registries().registry(Registries.RECIPE);
        for (String path : BLOCKS) {
            String base = null;
            int count = 1;
            if (path.endsWith("_slab")) {
                base = path.substring(0, path.length() - 5);
                count = 6;
            } else if (path.endsWith("_stairs")) {
                base = path.substring(0, path.length() - 7);
                count = 4;
            } else if (path.endsWith("_wall")) {
                base = path.substring(0, path.length() - 5);
                count = 6;
            }
            if (base == null) {
                continue;
            }
            ResourceLocation result = id(path);
            ResourceLocation input = id(base);
            if (!items.contains(result) || !items.contains(input) || recipes.contains(result)) {
                continue;
            }
            List<String> pattern = switch (count) {
                case 6 -> path.endsWith("_wall") ? List.of("BBB", "BBB") : List.of("BBB");
                default -> List.of("B  ", "BB ", "BBB");
            };
            context.registries().register(Registries.RECIPE, result, new ShapedRecipe(
                    pattern, Map.of('B', ItemIngredient.of(input)), result, count));
        }
        addCooking(context, "ancient_debris_smelting", "ancient_debris", "netherite_scrap", 200, CookingMethod.SMELTING);
        addCooking(context, "ancient_debris_blasting", "ancient_debris", "netherite_scrap", 100, CookingMethod.BLASTING);
        addCooking(context, "nether_gold_ore_smelting", "nether_gold_ore", "gold_ingot", 200, CookingMethod.SMELTING);
        addCooking(context, "nether_gold_ore_blasting", "nether_gold_ore", "gold_ingot", 100, CookingMethod.BLASTING);
        addCooking(context, "nether_quartz_ore_smelting", "nether_quartz_ore", "quartz", 200, CookingMethod.SMELTING);
        addCooking(context, "nether_quartz_ore_blasting", "nether_quartz_ore", "quartz", 100, CookingMethod.BLASTING);
    }

    private static void addCooking(
            ModContext context,
            String recipePath,
            String ingredientPath,
            String resultPath,
            int ticks,
            CookingMethod method) {
        Registry<Item> items = context.registries().registry(Registries.ITEM);
        Registry<Recipe> recipes = context.registries().registry(Registries.RECIPE);
        ResourceLocation ingredient = id(ingredientPath);
        ResourceLocation result = id(resultPath);
        ResourceLocation recipeId = id(recipePath);
        if (recipes.contains(recipeId) || !items.contains(ingredient) || !items.contains(result)) {
            return;
        }
        context.registries().register(Registries.RECIPE, recipeId, new CookingRecipe(
                ItemIngredient.of(ingredient), result, 1, ticks, method));
    }
}
