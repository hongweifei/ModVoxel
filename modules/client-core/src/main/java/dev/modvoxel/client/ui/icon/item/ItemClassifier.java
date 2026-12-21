package dev.modvoxel.client.ui.icon.item;

import java.util.Set;

import static dev.modvoxel.client.ui.icon.IconPixelOps.*;

/** 确定性物品-从物品路径进行族分类。 */
public final class ItemClassifier {
    private ItemClassifier() {
    }

    public static ItemKind classifyItem(String path) {
        Set<String> t = tokens(path);
        if (path.contains("pottery_sherd")) {
            return ItemKind.SHERD;
        }
        if (path.equals("cushion") || path.endsWith("_cushion")) {
            return ItemKind.CUSHION;
        }
        if (path.equals("harness") || path.endsWith("_harness")) {
            return ItemKind.HARNESS;
        }
        if (path.equals("bundle") || path.endsWith("_bundle")) {
            return ItemKind.BUNDLE;
        }
        if (path.contains("goat_horn")) {
            return ItemKind.GOAT_HORN;
        }
        if (path.equals("armor_stand")) {
            return ItemKind.ARMOR_STAND;
        }
        if (path.contains("disc_fragment")) {
            return ItemKind.DISC_FRAGMENT;
        }
        if (path.contains("rabbit_foot")) {
            return ItemKind.RABBIT_FOOT;
        }
        if (path.contains("firework_rocket")) {
            return ItemKind.FIREWORK;
        }
        if (path.contains("firework_star")) {
            return ItemKind.FIREWORK_STAR;
        }
        if (path.contains("totem")) {
            return ItemKind.TOTEM;
        }
        if (path.contains("elytra")) {
            return ItemKind.ELYTRA;
        }
        if (path.endsWith("_key")) {
            return ItemKind.KEY;
        }
        if (path.contains("spawn_egg") || path.equals("egg") || path.endsWith("_egg")) {
            return ItemKind.EGG;
        }
        if (path.contains("music_disc") || t.contains("disc") && !path.contains("fragment")) {
            return ItemKind.DISC;
        }
        if (path.contains("pickaxe") || path.contains("axe") || path.contains("shovel") || path.contains("hoe")
                || path.contains("sword") || path.contains("mattock") || path.contains("mace")
                || path.contains("hammer") || path.contains("wrench") || path.contains("trident")
                || path.contains("scythe") || path.contains("dagger") || path.contains("spear")) {
            return ItemKind.TOOL;
        }
        if (path.contains("shears")) {
            return ItemKind.SHEARS;
        }
        if (path.contains("helmet") || path.contains("chestplate") || path.contains("leggings")
                || path.contains("boots") || path.contains("horse_armor")
                || path.contains("nautilus_armor") || path.contains("wolf_armor")) {
            return ItemKind.ARMOR;
        }
        if (path.contains("bucket")) {
            return ItemKind.BUCKET;
        }
        if (path.contains("potion") || path.contains("bottle") || path.contains("dragon_breath")) {
            return ItemKind.BOTTLE;
        }
        if (path.contains("seeds") || path.contains("seed") || path.contains("pitcher_pod")
                || path.contains("cocoa_beans")) {
            return ItemKind.SEEDS;
        }
        if (path.contains("dye")) {
            return ItemKind.DYE;
        }
        if (path.contains("ice_ball") || path.contains("snowball")) {
            return ItemKind.SNOWBALL;
        }
        if (path.equals("wheat") || path.equals("wheat_bundle")) {
            return ItemKind.STICK;
        }
        if (path.contains("on_a_stick") || path.equals("debug_stick")) {
            return ItemKind.STICK;
        }
        if (path.contains("fishing_rod")) {
            return ItemKind.FISHING_ROD;
        }
        if (path.contains("flint_and_steel")) {
            return ItemKind.FLINT_STEEL;
        }
        if (path.contains("raw_iron") || path.contains("raw_copper") || path.contains("raw_gold")
                || path.contains("raw_ore") || path.contains("raw_metal")) {
            return ItemKind.RAW_ORE;
        }
        if (path.contains("ingot") || path.contains("brick") || path.contains("clay_ball")) {
            return ItemKind.INGOT;
        }
        if (path.contains("nugget")) {
            return ItemKind.NUGGET;
        }
        if (path.contains("diamond") || path.contains("emerald") || path.contains("lapis_")
                || path.contains("amethyst") || path.contains("prismarine") || path.contains("quartz")
                || path.contains("coal") || path.contains("charcoal") || path.contains("flint")
                || path.contains("ice_crystal") || path.contains("crystal") || path.contains("shard")
                || path.contains("pearl") || path.contains("heart_of_the_sea") || path.contains("nether_star")
                || path.contains("echo_shard") || path.contains("ender_eye")
                || path.contains("ghast_tear")) {
            if (path.contains("gunpowder") || path.contains("sugar") || path.contains("dust")
                    || path.contains("powder") || path.contains("redstone")) {
                return ItemKind.DUST;
            }
            return ItemKind.GEM;
        }
        if (path.contains("dust") || path.contains("powder") || path.contains("redstone")
                || path.contains("gunpowder") || path.contains("sugar") || path.contains("bone_meal")
                || path.contains("ink_sac") || path.contains("blaze_powder") || path.contains("magma_cream")) {
            return ItemKind.DUST;
        }
        if (path.contains("apple") || path.contains("bread") || path.contains("beef")
                || path.contains("porkchop") || path.contains("chicken") || path.contains("mutton")
                || path.contains("rabbit") && !path.contains("hide") || path.contains("cod")
                || path.contains("salmon") || path.contains("fish") || path.contains("carrot")
                || path.contains("potato") || path.contains("beetroot") || path.contains("berries")
                || path.contains("melon_slice") || path.contains("pie") || path.contains("cookie")
                || path.contains("stew") || path.contains("soup") || path.contains("flesh")
                || path.contains("dried_kelp") || path.contains("honey_bottle") || path.contains("chorus_fruit")
                || path.contains("meat") || path.contains("food") || path.contains("cooked")
                || path.contains("spider_eye")) {
            if (path.contains("soup") || path.contains("stew")) {
                return ItemKind.BOWL;
            }
            return ItemKind.FOOD;
        }
        if (path.contains("bowl")) {
            return ItemKind.BOWL;
        }
        if (path.contains("bow") && !path.contains("elbow")) {
            return ItemKind.BOW;
        }
        if (path.contains("arrow")) {
            return ItemKind.BOW;
        }
        if (path.contains("shield")) {
            return ItemKind.SHIELD;
        }
        if (path.contains("boat") || path.contains("raft")) {
            return ItemKind.BOAT;
        }
        if (path.contains("minecart") || path.contains("trolley")) {
            return ItemKind.MINECART;
        }
        if (path.contains("banner_pattern")) {
            return ItemKind.BANNER_PATTERN;
        }
        if (path.contains("smithing_template") || path.contains("template")) {
            return ItemKind.TEMPLATE;
        }
        if (path.contains("name_tag")) {
            return ItemKind.TAG;
        }
        if (path.contains("lead")) {
            return ItemKind.LEAD;
        }
        if (path.contains("saddle")) {
            return ItemKind.SADDLE;
        }
        if (path.contains("spyglass") || path.contains("telescope")) {
            return ItemKind.SPYGLASS;
        }
        if (path.contains("paper") || path.contains("book") || path.contains("map")
                || path.contains("knowledge")) {
            return ItemKind.PAPER;
        }
        if (path.contains("compass") || path.contains("clock") || path.contains("recovery")) {
            return ItemKind.COMPASS;
        }
        if (path.contains("leather") || path.contains("hide") || path.contains("membrane")) {
            return ItemKind.LEATHER;
        }
        if (path.contains("feather")) {
            return ItemKind.FEATHER;
        }
        if (path.contains("string") || path.contains("fiber") || path.contains("rope")) {
            return ItemKind.STRING;
        }
        if (path.contains("shell") || path.contains("scute")) {
            return ItemKind.SHELL;
        }
        if (path.contains("honeycomb")) {
            return ItemKind.HONEYCOMB;
        }
        if (path.contains("stick") || path.contains("rod") || path.contains("bone")) {
            return ItemKind.STICK;
        }
        return ItemKind.FALLBACK;
    }

}
