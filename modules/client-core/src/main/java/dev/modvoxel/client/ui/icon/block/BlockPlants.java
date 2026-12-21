package dev.modvoxel.client.ui.icon.block;

import dev.modvoxel.client.ui.icon.IconPaletteData;

import static dev.modvoxel.client.ui.icon.IconPixelOps.*;
import static dev.modvoxel.client.ui.icon.block.BlockTextures.*;
import static dev.modvoxel.client.ui.icon.block.BlockAux.*;
import static dev.modvoxel.client.ui.icon.block.BlockPalette.*;

/** 植物、农作物、蘑菇、珊瑚和盆栽植物的轮廓。 */
public final class BlockPlants {
    private BlockPlants() {
    }

    public static int[] drawSapling(BlockStyle st) {
        int[] out = new int[SIZE * SIZE];
        int wood = st.wood >= 0 ? st.wood : IconPaletteData.color("shared.barkBrown");
        int[] leaves = st.leaves;
        fillRect(out, 7, 9, 9, 15, wood);
        line(out, 7, 9, 7, 14, lighten(wood, 0.25f));
        drawLeafCluster(out, 3, 2, 12, 10, leaves, st.seed);
        line(out, 6, 10, 8, 7, wood);
        return out;
    }

    public static int[] drawFlower(BlockStyle st) {
        int[] out = new int[SIZE * SIZE];
        String p = st.path;
        if (p.contains("chorus_flower")) {
            int purple = IconPaletteData.color("shared.drawflowerPurpleChorusFlower");
            fillRect(out, 3, 5, 13, 13, purple);
            fillRect(out, 5, 3, 11, 15, purple);
            line(out, 4, 6, 4, 12, lighten(purple, 0.35f));
            line(out, 12, 6, 12, 12, darken(purple, 0.3f));
            fillCircle(out, 8, 9, 3, darken(purple, 0.25f));
            set(out, 8, 9, IconPaletteData.color("shared.paleLavender"));
            set(out, 6, 5, IconPaletteData.color("shared.white"));
            return out;
        }
        if (p.contains("cactus_flower")) {
            fillRect(out, 6, 8, 10, 14, IconPaletteData.color("shared.forestGreen"));
            fillCircle(out, 8, 6, 4, IconPaletteData.color("shared.blossomPink"));
            fillCircle(out, 5, 7, 2, lighten(IconPaletteData.color("shared.blossomPink"), 0.25f));
            fillCircle(out, 11, 7, 2, darken(IconPaletteData.color("shared.blossomPink"), 0.15f));
            fillCircle(out, 8, 6, 2, IconPaletteData.color("shared.torchGlow"));
            set(out, 7, 5, IconPaletteData.color("shared.white"));
            return out;
        }
        if (p.contains("eyeblossom")) {
            boolean open = p.contains("open");
            int pale = open ? IconPaletteData.color("shared.drawflowerPaleOpen2") : IconPaletteData.color("shared.drawflowerPaleOpen");
            line(out, 8, 8, 8, 15, IconPaletteData.color("shared.drawflowerOpen"));
            line(out, 8, 11, 5, 13, IconPaletteData.color("shared.drawflowerOpen"));
            if (open) {
                fillPoly(out, new int[] {8, 3, 12, 7, 8, 10, 4, 7}, pale);
                fillCircle(out, 8, 7, 2, IconPaletteData.color("plant.BlockPlants.drawFlower.open"));
                fillPoly(out, new int[] {5, 7, 11, 7, 8, 12}, pale);
                set(out, 8, 6, IconPaletteData.color("shared.white"));
            } else {
                fillPoly(out, new int[] {6, 4, 10, 4, 11, 9, 8, 12, 5, 9}, pale);
                line(out, 8, 5, 8, 11, darken(pale, 0.3f));
                set(out, 7, 5, IconPaletteData.color("shared.white"));
            }
            return out;
        }
        if (p.contains("wildflower")) {
            line(out, 8, 15, 8, 8, IconPaletteData.color("shared.stemGreen"));
            line(out, 6, 15, 5, 10, IconPaletteData.color("shared.stemGreen"));
            line(out, 11, 15, 12, 9, IconPaletteData.color("shared.stemGreen"));
            fillCircle(out, 8, 5, 3, IconPaletteData.color("shared.petalPink"));
            fillCircle(out, 4, 8, 2, IconPaletteData.color("shared.dandelionYellow"));
            fillCircle(out, 12, 7, 2, IconPaletteData.color("shared.amethyst"));
            set(out, 8, 5, IconPaletteData.color("shared.paleGlow"));
            set(out, 4, 8, IconPaletteData.color("shared.white"));
            set(out, 12, 7, IconPaletteData.color("shared.white"));
            return out;
        }
        if (p.contains("wither_rose")) {
            int dark = IconPaletteData.color("shared.drawflowerDarkWitherRose");
            line(out, 8, 8, 8, 15, IconPaletteData.color("plant.BlockPlants.drawFlower.witherRose"));
            fillPoly(out, new int[] {8, 2, 11, 5, 14, 5, 11, 8, 13, 12, 8, 10, 3, 12, 5, 8, 2, 5, 5, 5}, dark);
            set(out, 8, 6, IconPaletteData.color("plant.BlockPlants.drawFlower.witherRose2"));
            set(out, 5, 6, IconPaletteData.color("plant.BlockPlants.drawFlower.witherRose3"));
            return out;
        }
        if (p.contains("golden_dandelion")) {
            line(out, 8, 8, 8, 15, IconPaletteData.color("shared.drawflowerGoldenDandelion"));
            line(out, 7, 11, 5, 13, IconPaletteData.color("shared.drawflowerGoldenDandelion"));
            fillCircle(out, 8, 5, 4, IconPaletteData.color("shared.drawflowerGoldenDandelion2"));
            fillCircle(out, 5, 6, 2, IconPaletteData.color("shared.paleGlow"));
            fillCircle(out, 11, 6, 2, IconPaletteData.color("shared.detectorGlow"));
            fillCircle(out, 8, 5, 2, IconPaletteData.color("shared.honeyDark"));
            set(out, 6, 3, IconPaletteData.color("shared.white"));
            set(out, 11, 4, IconPaletteData.color("shared.white"));
            return out;
        }
        if (p.contains("torchflower")) {
            line(out, 8, 8, 8, 15, IconPaletteData.color("shared.stemGreen"));
            line(out, 7, 11, 5, 13, IconPaletteData.color("shared.stemGreen"));
            fillPoly(out, new int[] {6, 8, 5, 3, 8, 5, 11, 3, 10, 8, 8, 6}, IconPaletteData.color("shared.drawflowerTorchflower"));
            fillPoly(out, new int[] {7, 7, 7, 4, 8, 6, 9, 4, 9, 7}, IconPaletteData.color("shared.torchGlow"));
            set(out, 8, 3, IconPaletteData.color("shared.candleCore"));
            return out;
        }
        int stem = IconPaletteData.color("shared.stemGreen");
        int petal = flowerColor(st.path);
        int center = petal == IconPaletteData.color("shared.dandelionYellow") ? IconPaletteData.color("shared.drawflowerCenterTorchflower") : IconPaletteData.color("shared.dandelionYellow");
        boolean tall = st.path.contains("sunflower") || st.path.contains("rose_bush")
                || st.path.contains("peony") || st.path.contains("lilac");
        line(out, 8, 7, 8, 15, stem);
        line(out, 7, 10, 5, 12, stem);
        line(out, 9, 11, 11, 13, stem);
        if (tall) {
            line(out, 7, 9, 7, 14, darken(stem, 0.25f));
            fillCircle(out, 8, 5, 4, petal);
            fillCircle(out, 5, 8, 3, petal);
            fillCircle(out, 11, 8, 3, petal);
        } else {
            fillCircle(out, 8, 5, 3, petal);
            fillCircle(out, 5, 6, 2, lighten(petal, 0.16f));
            fillCircle(out, 11, 6, 2, darken(petal, 0.12f));
        }
        fillRect(out, 7, 4, 10, 7, center);
        set(out, 8, 5, lighten(center, 0.4f));
        if (st.path.contains("tulip")) {
            fillRect(out, 6, 2, 8, 6, petal);
            fillRect(out, 8, 1, 10, 6, petal);
            fillRect(out, 10, 2, 12, 6, darken(petal, 0.12f));
        } else if (st.path.contains("sunflower")) {
            fillCircle(out, 8, 4, 5, petal);
            fillCircle(out, 8, 4, 2, IconPaletteData.color("plant.BlockPlants.drawFlower.sunflower"));
        }
        return out;
    }

    public static int[] drawPlant(BlockStyle st) {
        int[] out = new int[SIZE * SIZE];
        String p = st.path;
        if (p.contains("sugar_cane")) {
            int cane = IconPaletteData.color("plant.BlockPlants.drawPlant.caneSugarCane");
            for (int x : new int[] {4, 7, 10, 12}) {
                fillRect(out, x, 2 + (x % 3), x + 2, 15, cane);
                line(out, x, 3, x, 14, lighten(cane, 0.28f));
                for (int y = 4; y < 15; y += 4) {
                    line(out, x, y, x + 1, y, darken(cane, 0.3f));
                }
            }
            return out;
        }
        if (p.contains("glow_lichen")) {
            int lichen = IconPaletteData.color("plant.BlockPlants.drawPlant.lichenGlowLichen");
            for (int[] patch : new int[][] {{3, 4, 4}, {9, 6, 4}, {5, 10, 3}, {11, 11, 3}, {7, 2, 2}}) {
                fillCircle(out, patch[0], patch[1], patch[2], lichen);
                set(out, patch[0] - 1, patch[1] - 1, IconPaletteData.color("plant.BlockPlants.drawPlant.glowLichen"));
            }
            line(out, 2, 8, 13, 8, darken(lichen, 0.25f));
            return out;
        }
        if (p.contains("leaf_litter")) {
            int[] colors = {IconPaletteData.color("shared.jukeboxWood"), IconPaletteData.color("plant.BlockPlants.drawPlant.leafLitter"), IconPaletteData.color("shared.pumpkinStem"), IconPaletteData.color("plant.BlockPlants.drawPlant.leafLitter2")};
            for (int i = 0; i < 12; i++) {
                int x = 2 + (i * 5) % 12;
                int y = 4 + (i * 7) % 10;
                fillPoly(out, new int[] {x, y, x + 3, y + 1, x + 1, y + 3}, colors[i % colors.length]);
            }
            return out;
        }
        if (p.contains("firefly_bush")) {
            int green = IconPaletteData.color("shared.leafGreen");
            fillCircle(out, 8, 9, 5, green);
            fillCircle(out, 5, 10, 3, lighten(green, 0.25f));
            fillCircle(out, 11, 10, 3, darken(green, 0.2f));
            for (int[] glow : new int[][] {{4, 5}, {8, 4}, {12, 6}, {7, 8}, {10, 11}}) {
                fillCircle(out, glow[0], glow[1], 1, IconPaletteData.color("shared.torchGlow"));
                set(out, glow[0], glow[1], IconPaletteData.color("shared.white"));
            }
            return out;
        }
        if (p.contains("bush") && !p.contains("dead")) {
            int green = IconPaletteData.color("shared.leafGreen");
            fillCircle(out, 8, 9, 5, green);
            fillCircle(out, 5, 10, 3, lighten(green, 0.25f));
            fillCircle(out, 11, 10, 3, darken(green, 0.2f));
            line(out, 8, 14, 8, 6, darken(green, 0.35f));
            return out;
        }
        if (p.contains("dripleaf")) {
            if (p.contains("stem")) {
                fillRect(out, 7, 1, 9, 15, IconPaletteData.color("shared.leafGreen"));
                for (int y = 3; y < 14; y += 4) {
                    line(out, 7, y, 5, y + 1, IconPaletteData.color("shared.sproutGreen"));
                    line(out, 9, y + 2, 11, y + 3, IconPaletteData.color("shared.sproutGreen"));
                }
                return out;
            }
            boolean small = p.contains("small");
            int green = small ? IconPaletteData.color("plant.BlockPlants.drawPlant.greenSmall") : IconPaletteData.color("plant.BlockPlants.drawPlant.greenSmall2");
            int size = small ? 4 : 6;
            fillPoly(out, new int[] {8 - size, 8, 8, 4, 8 + size, 8, 8 + size - 2, 12, 8, 14, 8 - size + 2, 12}, green);
            line(out, 8, 5, 8, 13, lighten(green, 0.35f));
            line(out, 3, 8, 13, 8, darken(green, 0.25f));
            fillRect(out, 7, 12, 9, 16, darken(green, 0.3f));
            set(out, 8, 7, IconPaletteData.color("shared.drawplantSmall"));
            return out;
        }
        if (p.contains("dead_bush")) {
            int twig = IconPaletteData.color("shared.drawplantTwigDeadBush");
            line(out, 8, 14, 8, 5, twig);
            line(out, 8, 10, 4, 6, twig);
            line(out, 8, 9, 12, 5, twig);
            line(out, 8, 7, 6, 3, twig);
            line(out, 8, 8, 10, 3, twig);
            line(out, 4, 6, 2, 5, twig);
            line(out, 12, 5, 14, 4, twig);
            return out;
        }
        boolean dry = p.contains("dry_grass");
        int green = dry ? IconPaletteData.color("shared.drawplantGreenDry") : p.contains("fern") ? IconPaletteData.color("shared.forestGreen") : IconPaletteData.color("shared.drawplantGreenDry2");
        int light = lighten(green, 0.28f);
        int dark = darken(green, 0.3f);
        boolean tall = p.contains("tall") || p.contains("large_");
        int top = tall ? 1 : 5;
        for (int x = 2; x <= 13; x += 2) {
            int height = 4 + ((x * 5 + 3) % 5) + (tall ? 3 : 0);
            line(out, 8, 15, x, Math.max(top, 15 - height), (x % 4 == 0) ? light : green);
            if (x % 4 == 2) {
                line(out, 8, 15, x, Math.max(top, 15 - height + 1), dark);
            }
        }
        if (p.contains("petals")) {
            int petal = p.contains("pink") ? IconPaletteData.color("shared.petalPink") : p.contains("torch") ? IconPaletteData.color("plant.BlockPlants.drawPlant.petalTorch") : IconPaletteData.color("shared.drawbrewingstandColor1");
            fillRect(out, 3, 12, 5, 14, petal);
            fillRect(out, 7, 11, 9, 13, petal);
            fillRect(out, 11, 12, 13, 14, petal);
        }
        return out;
    }

    public static int[] drawCropBlock(BlockStyle st) {
        int[] out = new int[SIZE * SIZE];
        String p = st.path;
        if (p.contains("wheat")) {
            int gold = IconPaletteData.color("shared.drawcropblockGoldWheat");
            int light = IconPaletteData.color("shared.warmGold");
            for (int x : new int[] {3, 6, 9, 12}) {
                line(out, x, 15, x, 3 + (x % 3), IconPaletteData.color("plant.BlockPlants.drawCropBlock.wheat"));
                for (int y = 3 + (x % 3); y < 10; y += 2) {
                    set(out, x - 1, y, gold);
                    set(out, x + 1, y, light);
                }
            }
            return out;
        }
        if (p.contains("carrots")) {
            for (int x : new int[] {4, 8, 12}) {
                line(out, x, 15, x, 5, IconPaletteData.color("shared.foliageGreen"));
                line(out, x - 1, 10, x - 2, 8, IconPaletteData.color("shared.sproutGreen"));
                line(out, x + 1, 10, x + 2, 8, IconPaletteData.color("shared.sproutGreen"));
                fillPoly(out, new int[] {x - 1, 12, x + 1, 12, x, 15}, IconPaletteData.color("shared.pumpkinOrange"));
            }
            return out;
        }
        if (p.contains("potatoes")) {
            for (int x : new int[] {4, 8, 12}) {
                line(out, x, 14, x, 6, IconPaletteData.color("shared.foliageGreen"));
                fillCircle(out, x, 13, 2, IconPaletteData.color("plant.BlockPlants.drawCropBlock.potatoes"));
                set(out, x - 1, 12, IconPaletteData.color("plant.BlockPlants.drawCropBlock.potatoes2"));
            }
            return out;
        }
        if (p.contains("beetroots")) {
            for (int x : new int[] {4, 8, 12}) {
                line(out, x, 12, x, 5, IconPaletteData.color("shared.foliageGreen"));
                fillCircle(out, x, 13, 2, IconPaletteData.color("shared.drawcropblockBeetroots"));
                set(out, x, 14, IconPaletteData.color("plant.BlockPlants.drawCropBlock.beetroots"));
            }
            return out;
        }
        if (p.contains("cocoa")) {
            fillEllipse(out, 8, 8, 4, 6, IconPaletteData.color("plant.BlockPlants.drawCropBlock.cocoa"));
            line(out, 8, 3, 8, 13, IconPaletteData.color("plant.BlockPlants.drawCropBlock.cocoa2"));
            set(out, 6, 6, IconPaletteData.color("plant.BlockPlants.drawCropBlock.cocoa3"));
            return out;
        }
        if (p.contains("nether_wart")) {
            for (int x : new int[] {4, 8, 12}) {
                line(out, x, 15, x, 6, IconPaletteData.color("plant.BlockPlants.drawCropBlock.netherWart"));
                fillCircle(out, x, 8, 2, IconPaletteData.color("plant.BlockPlants.drawCropBlock.netherWart2"));
                fillCircle(out, x, 12, 2, IconPaletteData.color("shared.crimson"));
                set(out, x - 1, 7, IconPaletteData.color("shared.berryHighlight"));
                set(out, x - 1, 11, IconPaletteData.color("plant.BlockPlants.drawCropBlock.netherWart3"));
            }
            return out;
        }
        if (p.contains("pitcher_crop")) {
            line(out, 8, 15, 8, 5, IconPaletteData.color("shared.leafGreen"));
            fillPoly(out, new int[] {8, 7, 12, 5, 13, 9, 10, 12, 8, 11}, IconPaletteData.color("plant.BlockPlants.drawCropBlock.pitcherCrop"));
            fillPoly(out, new int[] {8, 7, 4, 5, 3, 9, 6, 12, 8, 11}, IconPaletteData.color("shared.drawcropblockPitcherCrop"));
            fillCircle(out, 8, 4, 2, IconPaletteData.color("plant.BlockPlants.drawCropBlock.pitcherCrop2"));
            set(out, 8, 4, IconPaletteData.color("shared.warmGold"));
            set(out, 10, 8, IconPaletteData.color("plant.BlockPlants.drawCropBlock.pitcherCrop3"));
            return out;
        }
        if (p.contains("torchflower_crop")) {
            for (int x : new int[] {4, 8, 12}) {
                line(out, x, 15, x, 8 + (x % 3), IconPaletteData.color("shared.forestGreen"));
                line(out, x, 11, x - 2, 9, IconPaletteData.color("shared.vineLight"));
                line(out, x, 12, x + 2, 10, IconPaletteData.color("shared.vineLight"));
                fillCircle(out, x, 7 + (x % 3), 2, IconPaletteData.color("shared.drawflowerTorchflower"));
                set(out, x, 6 + (x % 3), IconPaletteData.color("shared.torchGlow"));
            }
            return out;
        }
        if (p.contains("melon_stem") || p.contains("pumpkin_stem")) {
            boolean pumpkin = p.contains("pumpkin");
            boolean attached = p.contains("attached");
            if (attached) {
                fillCircle(out, 8, 10, 5, pumpkin ? IconPaletteData.color("shared.pumpkinOrange") : IconPaletteData.color("plant.BlockPlants.drawCropBlock.pumpkin"));
                line(out, 8, 15, 8, 10, IconPaletteData.color("shared.forestGreen"));
                line(out, 6, 8, 8, 10, IconPaletteData.color("shared.leafGreen"));
                set(out, 6, 8, IconPaletteData.color("shared.torchGlow"));
                set(out, 10, 11, IconPaletteData.color("plant.BlockPlants.drawCropBlock.attached"));
                return out;
            }
            line(out, 8, 15, 8, 5, IconPaletteData.color("shared.leafGreen"));
            line(out, 8, 8, 4, 6, IconPaletteData.color("shared.vineLight"));
            line(out, 8, 9, 12, 7, IconPaletteData.color("shared.vineLight"));
            fillCircle(out, 8, 5, 2, IconPaletteData.color("plant.BlockPlants.drawCropBlock.attached2"));
            fillCircle(out, 11, 12, 2, pumpkin ? IconPaletteData.color("shared.pumpkinOrange") : IconPaletteData.color("shared.drawcropblockPumpkin"));
            set(out, 10, 11, IconPaletteData.color("shared.torchGlow"));
            return out;
        }
        if (p.contains("sweet_berry_bush")) {
            fillCircle(out, 8, 9, 5, IconPaletteData.color("shared.forestGreen"));
            fillCircle(out, 5, 11, 3, IconPaletteData.color("shared.leafGreen"));
            fillCircle(out, 11, 11, 3, IconPaletteData.color("plant.BlockPlants.drawCropBlock.sweetBerryBush"));
            for (int[] dot : new int[][] {{5, 8}, {9, 7}, {11, 10}, {7, 12}}) {
                fillCircle(out, dot[0], dot[1], 1, IconPaletteData.color("shared.crimson"));
                set(out, dot[0], dot[1] - 1, IconPaletteData.color("shared.berryPink"));
            }
            return out;
        }
        // 通用农作物芽。
        for (int x : new int[] {4, 8, 12}) {
            line(out, x, 15, x, 7 + (x % 3), IconPaletteData.color("shared.leafGreen"));
            line(out, x, 10, x - 2, 8, IconPaletteData.color("shared.sproutGreen"));
            line(out, x, 11, x + 2, 9, IconPaletteData.color("shared.sproutGreen"));
        }
        return out;
    }

    public static int[] drawMushroom(BlockStyle st) {
        int[] out = new int[SIZE * SIZE];
        String p = st.path;
        if (p.contains("shelf")) {
            int cap = IconPaletteData.color("plant.BlockPlants.drawMushroom.capShelf");
            int light = lighten(cap, 0.3f);
            int dark = darken(cap, 0.35f);
            fillRect(out, 7, 4, 9, 15, IconPaletteData.color("shared.drawmushroomShelf"));
            fillPoly(out, new int[] {2, 8, 8, 5, 14, 8, 14, 10, 8, 9, 2, 11}, cap);
            fillPoly(out, new int[] {3, 11, 8, 9, 13, 11, 13, 13, 8, 12, 3, 14}, dark);
            line(out, 3, 8, 8, 6, light);
            line(out, 3, 11, 8, 9, lighten(dark, 0.3f));
            set(out, 6, 7, IconPaletteData.color("shared.mushroomStemLight"));
            return out;
        }
        int cap = p.contains("crimson") ? IconPaletteData.color("shared.drawmushroomCapCrimson") : p.contains("warped") ? IconPaletteData.color("shared.warpedTeal")
                : p.contains("brown") ? IconPaletteData.color("shared.drawmushroomBrown") : IconPaletteData.color("shared.drawmushroomBrown2");
        int stem = IconPaletteData.color("shared.mushroomStemLight");
        fillRect(out, 6, 8, 10, 15, stem);
        line(out, 6, 9, 6, 14, IconPaletteData.color("shared.white"));
        line(out, 10, 9, 10, 14, IconPaletteData.color("plant.BlockPlants.drawMushroom.brown"));
        fillEllipse(out, 8, 6, 7, 4, cap);
        fillRect(out, 3, 5, 13, 8, cap);
        if (p.contains("warped")) {
            fillRect(out, 3, 5, 13, 6, IconPaletteData.color("shared.aquaGlow"));
            fillRect(out, 5, 8, 6, 10, IconPaletteData.color("shared.aquaGlow"));
            fillRect(out, 10, 8, 11, 10, IconPaletteData.color("shared.aquaGlow"));
        } else if (!p.contains("brown") && !p.contains("crimson")) {
            for (int[] dot : new int[][] {{5, 4}, {9, 3}, {11, 6}, {6, 7}}) {
                fillCircle(out, dot[0], dot[1], 1, IconPaletteData.color("shared.parchment"));
            }
        } else if (p.contains("crimson")) {
            fillRect(out, 5, 4, 7, 5, IconPaletteData.color("shared.drawmushroomCrimson"));
            fillRect(out, 10, 5, 12, 6, IconPaletteData.color("shared.drawmushroomCrimson"));
        }
        return out;
    }

    public static int[] drawCactus(BlockStyle st) {
        int[] out = new int[SIZE * SIZE];
        int green = st.base;
        int light = lighten(green, 0.25f);
        int dark = darken(green, 0.35f);
        fillRect(out, 4, 2, 12, 15, green);
        fillRect(out, 2, 6, 5, 11, green);
        fillRect(out, 11, 4, 14, 10, green);
        line(out, 4, 2, 4, 14, light);
        line(out, 12, 2, 12, 14, dark);
        for (int y = 3; y < 15; y += 3) {
            set(out, 5, y, IconPaletteData.color("shared.cactusSpine"));
            set(out, 11, y + 1, IconPaletteData.color("shared.cactusSpine"));
            set(out, 2, y + 4, IconPaletteData.color("shared.cactusSpine"));
            set(out, 13, y + 2, IconPaletteData.color("shared.cactusSpine"));
        }
        fillCircle(out, 8, 2, 2, IconPaletteData.color("shared.blossomPink"));
        set(out, 8, 2, IconPaletteData.color("shared.torchGlow"));
        return out;
    }

    public static int[] drawBamboo(BlockStyle st) {
        int[] out = new int[SIZE * SIZE];
        int green = st.base;
        int light = lighten(green, 0.28f);
        int dark = darken(green, 0.35f);
        for (int x : new int[] {4, 7, 10, 12}) {
            fillRect(out, x, 2 + (x % 3), x + 2, 15, green);
            line(out, x, 3, x, 14, light);
            line(out, x + 1, 3, x + 1, 14, dark);
            for (int y = 4; y < 15; y += 4) {
                line(out, x, y, x + 1, y, darken(green, 0.5f));
            }
        }
        line(out, 8, 10, 4, 7, green);
        line(out, 11, 8, 14, 6, green);
        return out;
    }

    public static int[] drawVine(BlockStyle st) {
        int[] out = new int[SIZE * SIZE];
        String p = st.path;
        boolean cave = p.contains("cave");
        boolean twisting = p.contains("twisting");
        boolean weeping = p.contains("weeping");
        boolean plant = p.contains("_plant");
        int green = cave ? IconPaletteData.color("plant.BlockPlants.drawVine.greenCave") : twisting ? IconPaletteData.color("plant.BlockPlants.drawVine.greenTwisting") : weeping ? IconPaletteData.color("shared.bannerCrimson") : IconPaletteData.color("shared.forestGreen");
        int light = lighten(green, 0.32f);
        int dark = darken(green, 0.32f);
        int top = plant ? 1 : 3;
        for (int x : new int[] {2, 5, 8, 11, 14}) {
            for (int y = top; y < 15; y++) {
                if ((x + y) % 4 != 0) {
                    set(out, x, y, (y % 3 == 0) ? light : green);
                }
            }
            for (int y = top + 2 + x % 2; y < 14; y += 5) {
                int side = y % 2 == 0 ? 1 : -1;
                fillPoly(out, new int[] {x, y - 2, x + side * 3, y, x, y + 2}, (x % 2 == 0) ? green : dark);
                set(out, x, y, light);
            }
        }
        if (cave && !plant) {
            for (int[] berry : new int[][] {{4, 6}, {10, 9}, {13, 4}, {6, 12}}) {
                fillCircle(out, berry[0], berry[1], 2, IconPaletteData.color("plant.BlockPlants.drawVine.plant"));
                set(out, berry[0] - 1, berry[1] - 1, IconPaletteData.color("shared.drawvinePlant"));
            }
        }
        if (!plant) {
            fillRect(out, 7, 12, 9, 15, dark);
            set(out, 8, 14, light);
        }
        return out;
    }

    public static int[] drawLilyPad(BlockStyle st) {
        int[] out = new int[SIZE * SIZE];
        int green = IconPaletteData.color("shared.leafGreen");
        fillEllipse(out, 8, 9, 6, 5, green);
        fillPoly(out, new int[] {8, 9, 14, 7, 15, 10}, 0);
        fillRect(out, 7, 8, 10, 10, green);
        line(out, 3, 8, 12, 5, lighten(green, 0.3f));
        line(out, 4, 12, 12, 12, darken(green, 0.3f));
        fillCircle(out, 9, 6, 2, IconPaletteData.color("plant.BlockPlants.drawLilyPad.lilyPadFlower"));
        set(out, 9, 6, IconPaletteData.color("shared.torchGlow"));
        return out;
    }

    public static int[] drawSeagrass(BlockStyle st) {
        int[] out = new int[SIZE * SIZE];
        boolean tall = st.path.contains("tall");
        int green = tall ? IconPaletteData.color("plant.BlockPlants.drawSeagrass.greenTall") : IconPaletteData.color("shared.seaGreen");
        for (int x : new int[] {2, 5, 8, 11, 14}) {
            int top = tall ? 1 + (x % 2) : 4 + (x % 3);
            line(out, x, 15, x + (x % 3 - 1), top, (x % 2 == 0) ? green : lighten(green, 0.25f));
            if (tall) {
                line(out, x + 1, 14, x + 1, top + 2, darken(green, 0.25f));
            }
        }
        if (tall) {
            set(out, 8, 2, IconPaletteData.color("plant.BlockPlants.drawSeagrass.tall"));
            set(out, 7, 3, IconPaletteData.color("plant.BlockPlants.drawSeagrass.tall2"));
        }
        return out;
    }

    public static int[] drawKelp(BlockStyle st) {
        int[] out = new int[SIZE * SIZE];
        boolean plant = st.path.contains("plant");
        int green = plant ? IconPaletteData.color("plant.BlockPlants.drawKelp.greenPlant") : IconPaletteData.color("plant.BlockPlants.drawKelp.greenPlant2");
        int top = plant ? 1 : 4;
        for (int y = top; y < 15; y++) {
            int x = 7 + (int) Math.round(Math.sin(y * (plant ? 0.7 : 0.9)) * 2.0);
            fillRect(out, x, y, x + 2, y + 2, (y % 3 == 0) ? lighten(green, 0.25f) : green);
            if (y % 4 == 0) {
                line(out, x, y, x - 2, y - 2, green);
                line(out, x + 2, y, x + 4, y - 2, green);
            }
        }
        if (plant) {
            fillRect(out, 6, 1, 9, 3, lighten(green, 0.3f));
            set(out, 7, 2, IconPaletteData.color("shared.seedLight"));
        } else {
            fillRect(out, 6, 13, 10, 15, darken(green, 0.3f));
        }
        return out;
    }


    public static int[] drawRoots(BlockStyle st) {
        int[] out = new int[SIZE * SIZE];
        boolean nether = st.path.contains("nether_sprouts");
        boolean hanging = st.path.contains("hanging");
        boolean muddy = st.path.contains("muddy");
        int root = st.path.contains("crimson") || nether ? IconPaletteData.color("shared.crimsonRoot")
                : st.path.contains("warped") ? IconPaletteData.color("shared.seaGreen")
                : hanging ? IconPaletteData.color("plant.BlockPlants.drawRoots.hanging") : muddy ? IconPaletteData.color("shared.drawjukeboxColor1") : IconPaletteData.color("shared.drawrootsMuddy");
        int light = lighten(root, 0.25f);
        for (int x : new int[] {3, 6, 9, 12}) {
            line(out, x, 1, x + (x % 3 - 1), 15, (x % 2 == 0) ? root : light);
            line(out, x + 1, 2, x + (x % 3), 13, darken(root, 0.3f));
        }
        if (st.path.contains("crimson") || nether) {
            set(out, 8, 4, IconPaletteData.color("shared.berryHighlight"));
            set(out, 7, 9, IconPaletteData.color("shared.berryHighlight"));
            if (nether) {
                fillCircle(out, 5, 3, 2, IconPaletteData.color("plant.BlockPlants.drawRoots.crimson"));
                fillCircle(out, 11, 5, 2, IconPaletteData.color("shared.berryHighlight"));
            }
        } else if (st.path.contains("warped")) {
            set(out, 8, 3, IconPaletteData.color("shared.mintGlow"));
            set(out, 10, 8, IconPaletteData.color("shared.mintGlow"));
        } else if (muddy) {
            fillRect(out, 2, 1, 14, 4, IconPaletteData.color("plant.BlockPlants.drawRoots.warped"));
            set(out, 5, 2, IconPaletteData.color("plant.BlockPlants.drawRoots.warped2"));
            set(out, 10, 2, IconPaletteData.color("plant.BlockPlants.drawRoots.warped3"));
        } else if (hanging) {
            set(out, 4, 14, IconPaletteData.color("shared.cakeCream"));
            set(out, 11, 14, IconPaletteData.color("shared.cakeCream"));
            line(out, 8, 11, 8, 15, lighten(root, 0.35f));
        }
        return out;
    }


    public static int[] drawPotted(BlockStyle st) {
        int[] out = new int[SIZE * SIZE];
        String plant = st.path.startsWith("potted_") ? st.path.substring(7) : st.path;
        int pot = IconPaletteData.color("shared.drawpotBaseDecorated");
        fillPoly(out, new int[] {4, 10, 12, 10, 10, 15, 6, 15}, pot);
        fillRect(out, 3, 9, 13, 11, lighten(pot, 0.25f));
        line(out, 5, 11, 6, 14, lighten(pot, 0.35f));
        int leaf = IconPaletteData.color("shared.foliageGreen");
        if (plant.contains("dead")) {
            int twig = IconPaletteData.color("shared.drawpottedTwigDead");
            line(out, 8, 10, 8, 4, twig);
            line(out, 8, 7, 5, 4, twig);
            line(out, 8, 6, 11, 3, twig);
            return out;
        }
        if (plant.contains("cactus")) {
            int green = IconPaletteData.color("shared.foliageGreen");
            fillRect(out, 6, 4, 10, 10, green);
            line(out, 6, 5, 6, 9, lighten(green, 0.3f));
            set(out, 8, 3, IconPaletteData.color("shared.blossomPink"));
            return out;
        }
        if (plant.contains("bamboo")) {
            for (int x : new int[] {5, 8, 11}) {
                fillRect(out, x, 2 + (x % 3), x + 2, 10, IconPaletteData.color("plant.BlockPlants.drawPotted.bamboo"));
                line(out, x, 4, x + 1, 4, IconPaletteData.color("plant.BlockPlants.drawPotted.bamboo2"));
            }
            return out;
        }
        if (plant.contains("mushroom") || plant.contains("fungus")) {
            int cap = plant.contains("crimson") ? IconPaletteData.color("shared.drawmushroomCapCrimson") : plant.contains("warped") ? IconPaletteData.color("shared.warpedTeal")
                    : plant.contains("brown") ? IconPaletteData.color("shared.drawmushroomBrown") : IconPaletteData.color("shared.drawmushroomBrown2");
            fillRect(out, 7, 7, 9, 10, IconPaletteData.color("shared.mushroomStemLight"));
            fillEllipse(out, 8, 6, 5, 3, cap);
            fillRect(out, 4, 4, 12, 7, cap);
            if (plant.contains("warped")) {
                fillRect(out, 4, 5, 12, 6, IconPaletteData.color("shared.aquaGlow"));
            } else if (plant.contains("red")) {
                set(out, 6, 5, IconPaletteData.color("shared.parchment"));
                set(out, 10, 4, IconPaletteData.color("shared.parchment"));
            }
            return out;
        }
        if (plant.contains("roots") || plant.contains("sprouts")) {
            int root = plant.contains("crimson") ? IconPaletteData.color("shared.crimsonRoot") : plant.contains("warped") ? IconPaletteData.color("shared.seaGreen") : IconPaletteData.color("plant.BlockPlants.drawPotted.rootWarped");
            for (int x : new int[] {5, 7, 9, 11}) {
                line(out, x, 9, x + (x % 3 - 1), 3, root);
            }
            return out;
        }
        if (plant.contains("cactus_flower")) {
            leaf = IconPaletteData.color("shared.foliageGreen");
            fillRect(out, 7, 5, 9, 10, leaf);
            fillCircle(out, 8, 4, 3, IconPaletteData.color("shared.blossomPink"));
            set(out, 8, 4, IconPaletteData.color("shared.torchGlow"));
            return out;
        }
        if (plant.contains("flowering") && plant.contains("azalea")) {
            fillCircle(out, 8, 6, 4, IconPaletteData.color("shared.leafGreen"));
            fillCircle(out, 5, 8, 2, IconPaletteData.color("shared.sproutGreen"));
            fillCircle(out, 11, 8, 2, IconPaletteData.color("plant.BlockPlants.drawPotted.azalea"));
            fillCircle(out, 5, 4, 1, IconPaletteData.color("shared.petalPink"));
            fillCircle(out, 9, 3, 1, IconPaletteData.color("shared.petalPink"));
            fillCircle(out, 11, 6, 1, IconPaletteData.color("shared.petalPink"));
            return out;
        }
        if (plant.contains("tulip")) {
            int petal = flowerColor(plant);
            line(out, 8, 10, 8, 5, leaf);
            fillPoly(out, new int[] {5, 5, 6, 2, 8, 4, 10, 2, 11, 5, 10, 8, 6, 8}, petal);
            line(out, 8, 4, 8, 7, darken(petal, 0.25f));
            return out;
        }
        if (plant.contains("lily_of_the_valley")) {
            line(out, 8, 10, 8, 3, leaf);
            line(out, 8, 7, 5, 5, leaf);
            line(out, 8, 6, 11, 4, leaf);
            fillCircle(out, 5, 5, 2, IconPaletteData.color("shared.parchment"));
            fillCircle(out, 11, 4, 2, IconPaletteData.color("shared.parchment"));
            fillCircle(out, 8, 3, 2, IconPaletteData.color("shared.parchment"));
            set(out, 8, 3, IconPaletteData.color("plant.BlockPlants.drawPotted.lilyOfTheValley"));
            return out;
        }
        if (plant.contains("poppy")) {
            int petal = flowerColor(plant);
            line(out, 8, 10, 8, 5, leaf);
            fillCircle(out, 8, 4, 3, petal);
            fillCircle(out, 5, 6, 2, lighten(petal, 0.2f));
            fillCircle(out, 11, 6, 2, darken(petal, 0.2f));
            set(out, 8, 4, IconPaletteData.color("shared.drawbeehiveColor1"));
            return out;
        }
        if (plant.contains("sapling")) {
            int trunk = woodColorFor(plant);
            if (trunk < 0) trunk = IconPaletteData.color("shared.barkBrown");
            int[] leaves = leafPalette(plant);
            fillRect(out, 7, 8, 9, 12, trunk);
            fillCircle(out, 8, 5, 4, leaves[0]);
            fillCircle(out, 5, 7, 2, leaves[2]);
            fillCircle(out, 11, 7, 2, leaves[1]);
            set(out, 6, 4, lighten(leaves[2], 0.3f));
            return out;
        }
        if (plant.contains("fern")) {
            for (int i = 0; i < 5; i++) {
                int tx = 3 + i * 3;
                line(out, 8, 10, tx, 3 + (i % 2), i % 2 == 0 ? leaf : lighten(leaf, 0.25f));
            }
            return out;
        }
        if (plant.contains("azalea")) {
            fillCircle(out, 8, 6, 4, leaf);
            fillCircle(out, 5, 8, 2, lighten(leaf, 0.25f));
            fillCircle(out, 11, 8, 2, darken(leaf, 0.2f));
            return out;
        }
        if (plant.contains("flower") || plant.contains("dandelion") || plant.contains("poppy")
                || plant.contains("tulip") || plant.contains("orchid") || plant.contains("bluet")
                || plant.contains("daisy") || plant.contains("cornflower") || plant.contains("rose")
                || plant.contains("allium") || plant.contains("lily") || plant.contains("eyeblossom")
                || plant.contains("wildflower") || plant.contains("torchflower")) {
            int petal = plant.contains("wither") ? IconPaletteData.color("shared.drawflowerDarkWitherRose") : flowerColor(plant);
            line(out, 8, 10, 8, 5, leaf);
            line(out, 8, 8, 6, 6, leaf);
            line(out, 8, 8, 10, 6, leaf);
            fillCircle(out, 8, 4, 3, petal);
            set(out, 8, 4, petal == IconPaletteData.color("shared.dandelionYellow") ? IconPaletteData.color("shared.drawflowerCenterTorchflower") : IconPaletteData.color("shared.dandelionYellow"));
            return out;
        }
        if (plant.contains("fern") || plant.contains("bush") || plant.contains("sapling")
                || plant.contains("azalea")) {
            fillCircle(out, 8, 6, 4, leaf);
            fillCircle(out, 5, 8, 2, lighten(leaf, 0.25f));
            fillCircle(out, 11, 8, 2, darken(leaf, 0.2f));
            set(out, 6, 4, lighten(leaf, 0.4f));
            return out;
        }
        fillRect(out, 7, 5, 9, 10, IconPaletteData.color("shared.drawpottedAzalea"));
        fillCircle(out, 8, 4, 4, leaf);
        fillCircle(out, 6, 3, 2, lighten(leaf, 0.25f));
        return out;
    }


    public static int[] drawCoral(BlockStyle st) {
        int[] out = new int[SIZE * SIZE];
        int color = coralColor(st.path);
        int dark = darken(color, 0.32f);
        int light = lighten(color, 0.3f);
        fillRect(out, 7, 10, 10, 15, dark);
        line(out, 8, 10, 5, 5, color);
        line(out, 9, 10, 11, 4, color);
        line(out, 8, 9, 8, 3, color);
        line(out, 5, 5, 3, 3, light);
        line(out, 5, 5, 6, 2, light);
        line(out, 11, 4, 13, 2, light);
        line(out, 11, 4, 10, 2, light);
        fillCircle(out, 8, 3, 2, light);
        fillCircle(out, 3, 3, 1, color);
        fillCircle(out, 13, 2, 1, color);
        set(out, 8, 3, IconPaletteData.color("shared.white"));
        return out;
    }

    public static int[] drawFan(BlockStyle st) {
        int[] out = new int[SIZE * SIZE];
        int color = coralColor(st.path);
        int dark = darken(color, 0.35f);
        for (int rib = 0; rib < 5; rib++) {
            int angle = 35 + rib * 27;
            double radians = Math.toRadians(angle);
            int tx = 8 + (int) Math.round(Math.cos(radians) * 8);
            int ty = 14 - (int) Math.round(Math.sin(radians) * 11);
            line(out, 8, 14, tx, ty, (rib % 2 == 0) ? color : lighten(color, 0.2f));
            line(out, 8, 13, tx, ty + 1, dark);
        }
        fillCircle(out, 8, 13, 2, dark);
        set(out, 8, 5, IconPaletteData.color("shared.white"));
        return out;
    }


}
