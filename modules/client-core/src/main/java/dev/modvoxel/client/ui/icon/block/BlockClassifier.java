package dev.modvoxel.client.ui.icon.block;

import java.util.Set;

import static dev.modvoxel.client.ui.icon.IconPixelOps.*;

/** 方块形状分类和路径谓词。 */
public final class BlockClassifier {
    private BlockClassifier() {
    }

    public static BlockShape classifyBlock(String path) {
        Set<String> t = tokens(path);
        if (path.startsWith("potted_")) {
            return BlockShape.POTTED;
        }
        if (path.contains("golem_statue")) {
            return BlockShape.STATUE;
        }
        if (path.contains("coral") && path.contains("fan")) {
            return BlockShape.FAN;
        }
        if (path.contains("coral") && !path.contains("block")) {
            return BlockShape.CORAL;
        }
        if (path.contains("wall_sign") || path.contains("wall_hanging_sign")) {
            return path.contains("hanging") ? BlockShape.HANGING_SIGN : BlockShape.SIGN;
        }
        if (path.contains("hanging_sign")) {
            return BlockShape.HANGING_SIGN;
        }
        if (path.contains("wall_torch")) {
            return BlockShape.TORCH;
        }
        if (path.contains("wall_banner")) {
            return BlockShape.BANNER;
        }
        if (path.contains("lightning_rod") || path.equals("end_rod")) {
            return BlockShape.ROD;
        }
        if (path.contains("chain") && !path.contains("chainmail") && !path.contains("command_block")) {
            return BlockShape.CHAIN;
        }
        if (path.contains("grate")) {
            return BlockShape.GRATE;
        }
        if (path.contains("bulb")) {
            return BlockShape.BULB;
        }
        if (path.contains("amethyst_cluster") || path.contains("amethyst_bud")) {
            return BlockShape.CLUSTER;
        }
        if (path.contains("sculk_vein")) {
            return BlockShape.CARPET;
        }
        if (path.endsWith("_slab") || path.equals("slab")) {
            return BlockShape.SLAB;
        }
        if (path.contains("stairs") || path.endsWith("_stair")) {
            return BlockShape.STAIRS;
        }
        if (path.contains("fence_gate")) {
            return BlockShape.FENCE_GATE;
        }
        if (path.contains("fence") && !path.contains("gate")) {
            return BlockShape.FENCE;
        }
        if ((path.endsWith("_wall") || path.contains("_wall_")) && !path.contains("wall_sign")
                && !path.contains("wall_banner") && !path.contains("wall_torch")) {
            return BlockShape.WALL;
        }
        if (path.contains("trapdoor")) {
            return BlockShape.TRAPDOOR;
        }
        if (path.contains("door")) {
            return BlockShape.DOOR;
        }
        if (path.contains("pressure_plate")) {
            return BlockShape.PRESSURE_PLATE;
        }
        if (path.contains("button")) {
            return BlockShape.BUTTON;
        }
        if (path.contains("lever")) {
            return BlockShape.LEVER;
        }
        if (path.contains("rail")) {
            return BlockShape.RAIL;
        }
        if (path.contains("bars")) {
            return BlockShape.BARS;
        }
        if (path.contains("pane")) {
            return BlockShape.PANE;
        }
        if (path.contains("glass")) {
            return BlockShape.GLASS;
        }
        if (path.contains("torch") && !path.contains("torchflower")) {
            return BlockShape.TORCH;
        }
        if (path.contains("lantern") && !path.equals("sea_lantern") && !path.equals("jack_o_lantern")) {
            return BlockShape.LANTERN;
        }
        if (path.contains("candle_cake") || path.contains("candlecake")) {
            return BlockShape.CAKE;
        }
        if (path.contains("candle")) {
            return BlockShape.CANDLE;
        }
        if (path.contains("sign")) {
            return BlockShape.SIGN;
        }
        if (path.contains("banner")) {
            return BlockShape.BANNER;
        }
        if (path.endsWith("_bed") || path.equals("bed")) {
            return BlockShape.BED;
        }
        if (path.contains("carpet") || path.contains("moss_carpet")) {
            return BlockShape.CARPET;
        }
        if (path.contains("sapling") || path.contains("propagule")) {
            return BlockShape.SAPLING;
        }
        if (isCropPath(path, t)) {
            return BlockShape.CROP;
        }
        if (isFlowerPath(path, t)) {
            return BlockShape.FLOWER;
        }
        if (path.contains("mushroom_block") || path.equals("mushroom_stem")) {
            return BlockShape.CUBE;
        }
        if (path.contains("mushroom") || path.contains("fungus")) {
            return BlockShape.MUSHROOM;
        }
        if (path.contains("cactus")) {
            return BlockShape.CACTUS;
        }
        if (path.equals("bamboo") || path.contains("bamboo_sapling")) {
            return BlockShape.BAMBOO;
        }
        if (path.contains("lily_pad")) {
            return BlockShape.LILY_PAD;
        }
        if (path.contains("seagrass")) {
            return BlockShape.SEAGRASS;
        }
        if (path.contains("kelp") && !path.contains("dried_kelp_block")) {
            return BlockShape.KELP;
        }
        if (path.contains("vine")) {
            return BlockShape.VINE;
        }
        if (path.contains("roots") || path.contains("sprouts")) {
            return BlockShape.ROOTS;
        }
        if (path.contains("grass") && !path.contains("block")
                || path.contains("fern") || path.contains("dead_bush")
                || path.contains("sugar_cane") || path.contains("dripleaf") || path.contains("bush")
                || path.contains("petals") || path.contains("leaf_litter") || path.contains("glow_lichen")) {
            return BlockShape.PLANT;
        }
        if (path.contains("cake")) {
            return BlockShape.CAKE;
        }
        if (path.contains("flower_pot") || path.contains("decorated_pot")) {
            return BlockShape.POT;
        }
        if (path.contains("shulker_box")) {
            return BlockShape.SHULKER;
        }
        if (path.contains("chest") && !path.contains("boat") && !path.contains("minecart")) {
            return BlockShape.CHEST;
        }
        if (path.contains("anvil")) {
            return BlockShape.ANVIL;
        }
        if (path.contains("cauldron")) {
            return BlockShape.CAULDRON;
        }
        if (path.contains("campfire")) {
            return BlockShape.CAMPFIRE;
        }
        if (path.equals("bell") || path.endsWith("_bell")) {
            return BlockShape.BELL;
        }
        if (path.contains("hopper")) {
            return BlockShape.HOPPER;
        }
        if (path.contains("brewing_stand")) {
            return BlockShape.BREWING_STAND;
        }
        if (path.contains("conduit")) {
            return BlockShape.CONDUIT;
        }
        return BlockShape.CUBE;
    }

    public static boolean isFlowerPath(String path, Set<String> t) {
        if (path.contains("flower_pot")) {
            return false;
        }
        return path.contains("flower") && !path.contains("azalea") || path.contains("petals") || path.contains("blossom")
                || path.contains("poppy") || path.contains("dandelion") || path.contains("orchid")
                || path.contains("allium") || path.contains("bluet") || path.contains("daisy")
                || path.contains("cornflower") || path.contains("lily_of_the_valley")
                || path.contains("rose_bush") || path.contains("peony") || path.contains("lilac")
                || path.contains("sunflower") || path.contains("tulip") || path.contains("torchflower")
                || t.contains("rose") && !path.contains("bush");
    }

    public static boolean isCropPath(String path, Set<String> t) {
        return path.equals("wheat") || path.equals("carrots") || path.equals("potatoes")
                || path.equals("beetroots") || path.equals("cocoa") || path.contains("sweet_berry_bush")
                || path.contains("torchflower_crop") || path.contains("pitcher_crop")
                || path.contains("nether_wart") && !path.contains("_block")
                || path.contains("melon_stem") || path.contains("pumpkin_stem")
                || path.contains("crop");
    }

    public static boolean isColorable(String path, Set<String> t) {
        return t.contains("wool") || t.contains("carpet") || t.contains("concrete")
                || t.contains("terracotta") || path.contains("stained_glass") || t.contains("candle")
                || t.contains("banner") || t.contains("bed") || path.contains("shulker_box")
                || path.contains("concrete_powder") || path.contains("wool_slab")
                || path.contains("wool_stairs") || path.contains("concrete_slab")
                || path.contains("concrete_stairs");
    }

}
