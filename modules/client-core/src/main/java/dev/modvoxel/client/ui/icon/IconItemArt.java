package dev.modvoxel.client.ui.icon;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Item;
import dev.modvoxel.client.ui.icon.item.ItemClassifier;
import dev.modvoxel.client.ui.icon.item.ItemFood;
import dev.modvoxel.client.ui.icon.item.ItemKind;
import dev.modvoxel.client.ui.icon.item.ItemMaterials;
import dev.modvoxel.client.ui.icon.item.ItemObjects;
import dev.modvoxel.client.ui.icon.item.ItemTools;
import dev.modvoxel.client.ui.icon.item.ItemTreasures;
import dev.modvoxel.client.world.ProceduralAtlas;

import java.util.Locale;

import static dev.modvoxel.client.ui.icon.IconPixelOps.tile;
import static dev.modvoxel.client.ui.icon.IconPixelOps.outline;

/**
 * 用于确定性 16x16 物品图标生成的薄立面。分类和每户画家居住在 {@code ui.icon.item}；该类仅解析图集图块，按系列调度并应用共享大纲通道。
 */
final class IconItemArt {

    private IconItemArt() {
    }

    static int[] item(ResourceLocation itemId, ProceduralAtlas atlas, Item item) {
        String path = itemId.path().toLowerCase(Locale.ROOT);
        int[] raw = atlas == null ? null : tile(atlas, ProceduralAtlas.itemSpriteId(itemId));
        ItemKind kind = ItemClassifier.classifyItem(path);
        int[] out = switch (kind) {
            case TOOL -> ItemTools.drawToolItem(path, raw);
            case ARMOR -> ItemTools.drawArmorItem(path, raw);
            case BOW -> ItemTools.drawBowItem(path, raw);
            case SHIELD -> ItemTools.drawShieldItem(path, raw);
            case FLINT_STEEL -> ItemTools.drawFlintSteelItem(path, raw);
            case SHEARS -> ItemTools.drawShearsItem(path, raw);
            case FISHING_ROD -> ItemTools.drawFishingRodItem(path, raw);
            case SPYGLASS -> ItemTools.drawSpyglassItem(path, raw);
            case STICK -> ItemTools.drawStickItem(path, raw);
            case INGOT -> ItemMaterials.drawIngotItem(path, raw);
            case NUGGET -> ItemMaterials.drawNuggetItem(path, raw);
            case RAW_ORE -> ItemMaterials.drawRawOreItem(path, raw);
            case GEM -> ItemMaterials.drawGemItem(path, raw);
            case DUST -> ItemMaterials.drawDustItem(path, raw);
            case DYE -> ItemMaterials.drawDyeItem(path, raw);
            case FOOD -> ItemFood.drawFoodItem(path, raw);
            case BOWL -> ItemFood.drawBowlItem(path, raw);
            case SEEDS -> ItemFood.drawSeedsItem(path, raw);
            case BUCKET -> ItemFood.drawBucketItem(path, raw);
            case BOTTLE -> ItemFood.drawBottleItem(path, raw);
            case HONEYCOMB -> ItemFood.drawHoneycombItem(path, raw);
            case DISC -> ItemObjects.drawDiscItem(path, raw);
            case EGG -> ItemObjects.drawEggItem(path, raw);
            case PAPER -> ItemObjects.drawPaperItem(path, raw);
            case COMPASS -> ItemObjects.drawCompassItem(path, raw);
            case BOAT -> ItemObjects.drawBoatItem(path, raw);
            case MINECART -> ItemObjects.drawMinecartItem(path, raw);
            case LEATHER -> ItemObjects.drawLeatherItem(path, raw);
            case FEATHER -> ItemObjects.drawFeatherItem(path, raw);
            case STRING -> ItemObjects.drawStringItem(path, raw);
            case SHELL -> ItemObjects.drawShellItem(path, raw);
            case BANNER_PATTERN -> ItemObjects.drawBannerPatternItem(path, raw);
            case TEMPLATE -> ItemObjects.drawTemplateItem(path, raw);
            case TAG -> ItemObjects.drawTagItem(path, raw);
            case LEAD -> ItemObjects.drawLeadItem(path, raw);
            case SADDLE -> ItemObjects.drawSaddleItem(path, raw);
            case CUSHION -> ItemObjects.drawCushionItem(path);
            case HARNESS -> ItemObjects.drawHarnessItem(path);
            case BUNDLE -> ItemObjects.drawBundleItem(path);
            case SHERD -> ItemObjects.drawSherdItem(path);
            case GOAT_HORN -> ItemObjects.drawGoatHornItem(path);
            case ARMOR_STAND -> ItemObjects.drawArmorStandItem(path);
            case KEY -> ItemObjects.drawKeyItem(path);
            case FALLBACK -> ItemObjects.drawFallbackItem(path, raw);
            case SNOWBALL -> ItemTreasures.drawSnowballItem(path);
            case DISC_FRAGMENT -> ItemTreasures.drawDiscFragmentItem(path, raw);
            case RABBIT_FOOT -> ItemTreasures.drawRabbitFootItem(path);
            case FIREWORK -> ItemTreasures.drawFireworkItem(path, false);
            case FIREWORK_STAR -> ItemTreasures.drawFireworkItem(path, true);
            case TOTEM -> ItemTreasures.drawTotemItem(path);
            case ELYTRA -> ItemTreasures.drawElytraItem(path);
        };
        outline(out, 0.46f);
        return out;
    }
}
