package dev.modvoxel.mods.tools;

import dev.modvoxel.api.content.CookingMethod;
import dev.modvoxel.api.content.CookingRecipe;
import dev.modvoxel.api.content.EquipmentSlot;
import dev.modvoxel.api.content.Ingredient;
import dev.modvoxel.api.content.ItemIngredient;
import dev.modvoxel.api.content.ShapedRecipe;
import dev.modvoxel.api.content.ShapelessRecipe;
import dev.modvoxel.api.content.TagIngredient;
import dev.modvoxel.api.content.ToolClass;
import dev.modvoxel.api.content.ToolSpec;
import dev.modvoxel.mods.kit.BaseBlockShapes;
import dev.modvoxel.mods.kit.ContentCatalog;
import dev.modvoxel.mods.kit.ContentIds;
import dev.modvoxel.mods.kit.Shapes;

import java.util.ArrayList;
import java.util.List;

/** 协调工具模组的食品、工厂、站点和设备注册。 */
final class ToolsContent {

    private ToolsContent() {
    }

    static void register(ContentCatalog catalog) {
        ToolsTables tables = ToolsTables.load(catalog.context().resources());
        ToolsTags.reset();
        ToolsFoodContent.registerFoodItems(catalog, tables);
        ToolsPlantContent.registerCrops(catalog);
        ToolsPlantContent.registerPlants(catalog, tables);
        ToolsStationContent.registerStations(catalog);
        ToolsEquipmentContent.registerToolsAndArmor(catalog, tables);
        ToolsTags.bindTags(catalog);
    }
}
