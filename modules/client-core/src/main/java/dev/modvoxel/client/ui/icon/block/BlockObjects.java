package dev.modvoxel.client.ui.icon.block;

import dev.modvoxel.client.ui.icon.IconPaletteData;

import static dev.modvoxel.client.ui.icon.IconPixelOps.*;
import static dev.modvoxel.client.ui.icon.block.BlockTextures.*;
import static dev.modvoxel.client.ui.icon.block.BlockObjectTextures.*;
import static dev.modvoxel.client.ui.icon.block.BlockAux.*;
import static dev.modvoxel.client.ui.icon.block.BlockShapes.*;

/** 装饰性、实用性和互动性方块物体轮廓。 */
public final class BlockObjects {
    private BlockObjects() {
    }

    public static int[] drawTorch(BlockStyle st) {
        int[] out = new int[SIZE * SIZE];
        boolean soul = st.path.contains("soul");
        boolean redstone = st.path.contains("redstone");
        boolean copper = st.path.contains("copper");
        int wood = copper ? copperColor(st.path) : IconPaletteData.color("shared.darkWood");
        int flame = soul ? IconPaletteData.color("block.BlockObjects.drawTorch.flameSoul") : redstone ? IconPaletteData.color("block.BlockObjects.drawTorch.flameRedstone") : copper ? IconPaletteData.color("shared.drawtorchFlameCopper") : IconPaletteData.color("shared.drawtorchFlameCopper2");
        int flameCore = soul ? IconPaletteData.color("shared.drawtorchFlamecoreSoul") : redstone ? IconPaletteData.color("shared.redstoneCore") : copper ? IconPaletteData.color("shared.drawtorchFlamecoreCopper") : IconPaletteData.color("block.BlockObjects.drawTorch.flamecoreCopper");
        fillRect(out, 7, 7, 9, 15, wood);
        line(out, 7, 7, 7, 14, lighten(wood, 0.28f));
        line(out, 9, 7, 9, 14, darken(wood, 0.32f));
        fillRect(out, 6, 2, 10, 7, flame);
        fillRect(out, 7, 1, 9, 7, flameCore);
        set(out, 8, 0, flame);
        if (redstone) {
            set(out, 6, 4, IconPaletteData.color("shared.drawtorchCopper"));
            set(out, 10, 4, IconPaletteData.color("shared.drawtorchCopper"));
        }
        return out;
    }

    public static int[] drawLantern(BlockStyle st) {
        int[] out = new int[SIZE * SIZE];
        boolean soul = st.path.contains("soul");
        boolean copper = st.path.contains("copper");
        int metal = copper ? copperColor(st.path) : IconPaletteData.color("shared.slateMetal");
        int metalLight = lighten(metal, 0.35f);
        int metalDark = darken(metal, 0.4f);
        int glow = soul ? IconPaletteData.color("block.BlockObjects.drawLantern.glowSoul") : copper ? IconPaletteData.color("shared.drawtorchFlameCopper") : IconPaletteData.color("block.BlockObjects.drawLantern.glowCopper");
        int core = soul ? IconPaletteData.color("block.BlockObjects.drawLantern.coreSoul") : copper ? IconPaletteData.color("shared.drawtorchFlamecoreCopper") : IconPaletteData.color("shared.drawlanternCoreCopper");
        fillRect(out, 7, 0, 9, 3, metalDark);
        fillRect(out, 4, 3, 12, 5, metal);
        fillRect(out, 5, 5, 11, 13, glow);
        fillRect(out, 6, 6, 10, 12, core);
        strokeRect(out, 4, 3, 12, 14, metalDark);
        fillRect(out, 3, 12, 13, 14, metal);
        line(out, 5, 4, 11, 4, metalLight);
        line(out, 5, 5, 5, 13, metalDark);
        line(out, 11, 5, 11, 13, metalDark);
        set(out, 4, 13, metalLight);
        set(out, 12, 13, metalDark);
        return out;
    }

    public static int[] drawCandle(BlockStyle st) {
        int[] out = new int[SIZE * SIZE];
        int wax = st.base;
        int light = lighten(wax, 0.3f);
        int dark = darken(wax, 0.35f);
        fillRect(out, 6, 6, 10, 14, wax);
        fillRect(out, 5, 13, 11, 15, dark);
        line(out, 6, 7, 6, 13, light);
        line(out, 10, 7, 10, 13, dark);
        fillRect(out, 7, 3, 9, 6, IconPaletteData.color("shared.candleGlow"));
        fillRect(out, 8, 2, 9, 6, IconPaletteData.color("shared.candleCore"));
        set(out, 8, 1, IconPaletteData.color("shared.drawtorchFlameCopper2"));
        if (st.path.contains("cake")) {
            fillRect(out, 2, 9, 14, 14, IconPaletteData.color("shared.drawcandleCake"));
            fillRect(out, 2, 8, 14, 10, IconPaletteData.color("shared.white"));
        }
        return out;
    }

    public static int[] drawSign(BlockStyle st, boolean hanging) {
        int[] out = new int[SIZE * SIZE];
        int wood = st.wood >= 0 ? st.wood : IconPaletteData.color("shared.drawsignWood");
        int light = lighten(wood, 0.28f);
        int dark = darken(wood, 0.38f);
        if (hanging) {
            fillRect(out, 2, 1, 14, 3, dark);
            fillRect(out, 4, 3, 5, 6, dark);
            fillRect(out, 11, 3, 12, 6, dark);
            fillRect(out, 2, 5, 14, 13, wood);
            strokeRect(out, 2, 5, 14, 13, dark);
            line(out, 4, 8, 12, 8, darken(wood, 0.5f));
            line(out, 4, 10, 11, 10, darken(wood, 0.5f));
        } else {
            fillRect(out, 2, 3, 14, 10, wood);
            strokeRect(out, 2, 3, 14, 10, dark);
            fillRect(out, 7, 10, 9, 15, wood);
            line(out, 8, 10, 8, 15, dark);
            line(out, 4, 5, 12, 5, darken(wood, 0.5f));
            line(out, 4, 7, 11, 7, darken(wood, 0.5f));
            line(out, 3, 4, 13, 4, light);
        }
        return out;
    }

    public static int[] drawBanner(BlockStyle st) {
        int[] out = new int[SIZE * SIZE];
        int color = st.base;
        int light = lighten(color, 0.28f);
        int dark = darken(color, 0.35f);
        fillRect(out, 1, 1, 15, 3, darken(IconPaletteData.color("shared.barkBrown"), 0.25f));
        fillRect(out, 3, 3, 13, 14, color);
        fillRect(out, 3, 13, 6, 15, color);
        fillRect(out, 10, 13, 13, 15, color);
        line(out, 4, 4, 4, 13, light);
        line(out, 12, 4, 12, 13, dark);
        fillRect(out, 7, 5, 9, 12, darken(color, 0.2f));
        fillRect(out, 5, 7, 11, 9, lighten(color, 0.35f));
        return out;
    }

    public static int[] drawBed(BlockStyle st) {
        int[] out = new int[SIZE * SIZE];
        int blanket = st.base;
        int light = lighten(blanket, 0.25f);
        int dark = darken(blanket, 0.35f);
        fillPoly(out, new int[] {1, 6, 11, 2, 15, 6, 15, 12, 5, 15, 1, 11}, IconPaletteData.color("shared.barkBrown"));
        fillPoly(out, new int[] {2, 6, 11, 3, 14, 6, 14, 10, 5, 13, 2, 10}, blanket);
        fillPoly(out, new int[] {2, 6, 6, 4, 8, 5, 4, 8}, IconPaletteData.color("shared.parchment"));
        fillPoly(out, new int[] {4, 8, 8, 5, 9, 6, 5, 9}, IconPaletteData.color("block.BlockObjects.drawBed.bedPillow"));
        line(out, 2, 6, 11, 3, light);
        line(out, 6, 12, 14, 9, dark);
        fillRect(out, 2, 12, 4, 15, darken(IconPaletteData.color("shared.barkBrown"), 0.3f));
        fillRect(out, 13, 10, 15, 13, darken(IconPaletteData.color("shared.barkBrown"), 0.3f));
        return out;
    }

    public static int[] drawCarpet(BlockStyle st) {
        int[] out = new int[SIZE * SIZE];
        int color = st.base;
        int light = lighten(color, 0.28f);
        int dark = darken(color, 0.38f);
        fillRect(out, 1, 3, 15, 13, color);
        strokeRect(out, 1, 3, 15, 13, dark);
        strokeRect(out, 3, 5, 13, 11, light);
        for (int x = 2; x < 15; x += 2) {
            set(out, x, 14, light);
            set(out, x + 1, 13, dark);
        }
        return out;
    }

    public static int[] drawButton(BlockStyle st) {
        int[] out = new int[SIZE * SIZE];
        int base = st.wood >= 0 ? st.wood : st.base;
        int light = lighten(base, 0.34f);
        int dark = darken(base, 0.42f);
        fillRoundRect(out, 4, 5, 12, 11, base);
        strokeRect(out, 4, 5, 12, 11, dark);
        line(out, 5, 6, 10, 6, light);
        line(out, 5, 6, 5, 10, light);
        line(out, 6, 10, 11, 10, dark);
        return out;
    }

    public static int[] drawPressurePlate(BlockStyle st) {
        int[] out = new int[SIZE * SIZE];
        int base = st.wood >= 0 ? st.wood : st.base;
        int light = lighten(base, 0.3f);
        int dark = darken(base, 0.4f);
        fillPoly(out, new int[] {2, 8, 10, 5, 14, 8, 6, 11}, base);
        fillRect(out, 2, 8, 6, 10, base);
        fillRect(out, 6, 11, 14, 12, base);
        fillPoly(out, new int[] {2, 8, 10, 5, 14, 8, 6, 11}, base);
        line(out, 2, 8, 10, 5, light);
        line(out, 6, 11, 14, 8, dark);
        line(out, 6, 12, 14, 12, dark);
        return out;
    }

    public static int[] drawLever(BlockStyle st) {
        int[] out = new int[SIZE * SIZE];
        int base = IconPaletteData.color("shared.drawleverBase");
        fillPoly(out, new int[] {3, 11, 10, 8, 14, 11, 7, 14}, base);
        line(out, 3, 11, 10, 8, lighten(base, 0.3f));
        line(out, 7, 14, 14, 11, darken(base, 0.35f));
        line(out, 8, 11, 12, 3, IconPaletteData.color("shared.darkWood"));
        line(out, 9, 11, 13, 3, darken(IconPaletteData.color("shared.darkWood"), 0.35f));
        fillRect(out, 11, 2, 14, 5, IconPaletteData.color("shared.drawleverColor1"));
        set(out, 12, 3, IconPaletteData.color("block.BlockObjects.drawLever.leverTip"));
        return out;
    }

    public static int[] drawRail(BlockStyle st) {
        int[] out = new int[SIZE * SIZE];
        int tie = IconPaletteData.color("shared.barrelBrown");
        int metal = IconPaletteData.color("shared.drawrailMetal");
        boolean powered = st.path.contains("powered") || st.path.contains("activator");
        boolean detector = st.path.contains("detector");
        boolean activator = st.path.contains("activator");
        int glow = activator ? IconPaletteData.color("shared.drawrailGlowActivator") : detector ? IconPaletteData.color("shared.detectorGlow") : powered ? IconPaletteData.color("block.BlockObjects.drawRail.glowPowered") : 0;
        for (int i = 0; i < 6; i++) {
            int x = 2 + i * 2;
            int y = 12 - i * 2;
            line(out, x - 1, y + 2, x + 2, y - 1, tie);
            line(out, x - 1, y + 3, x + 3, y - 1, darken(tie, 0.35f));
        }
        line(out, 3, 12, 12, 3, metal);
        line(out, 4, 13, 13, 4, darken(metal, 0.4f));
        line(out, 2, 10, 11, 1, metal);
        line(out, 5, 14, 14, 5, darken(metal, 0.4f));
        if (glow != 0) {
            line(out, 4, 12, 12, 4, glow);
            set(out, 8, 8, lighten(glow, 0.5f));
        }
        if (detector) {
            fillRect(out, 7, 7, 10, 10, IconPaletteData.color("shared.greyStone"));
            set(out, 8, 8, IconPaletteData.color("shared.detectorGlow"));
        }
        return out;
    }


    public static int[] drawCake(BlockStyle st) {
        int[] out = new int[SIZE * SIZE];
        fillRect(out, 2, 7, 14, 15, IconPaletteData.color("shared.drawcandleCake"));
        fillRect(out, 2, 6, 14, 9, IconPaletteData.color("shared.white"));
        fillRect(out, 2, 9, 14, 10, IconPaletteData.color("block.BlockObjects.drawCake.cakeSponge"));
        int ribbon = st.colored ? st.base : IconPaletteData.color("block.BlockObjects.drawCake.ribbonColored");
        for (int x = 3; x < 14; x += 3) {
            fillRect(out, x, 6, x + 1, 10, ribbon);
        }
        if (st.colored) {
            fillRect(out, 3, 12, 13, 13, mix(ribbon, IconPaletteData.color("shared.white"), 0.45f));
        }
        line(out, 3, 11, 13, 11, IconPaletteData.color("shared.cakeCream"));
        if (st.path.contains("candle")) {
            int wax = st.path.contains("candle_cake") && st.colored ? st.base : IconPaletteData.color("shared.white");
            fillRect(out, 7, 2, 9, 6, wax);
            line(out, 7, 3, 7, 5, lighten(wax, 0.3f));
            fillRect(out, 8, 0, 9, 2, IconPaletteData.color("shared.candleGlow"));
            set(out, 8, 0, IconPaletteData.color("shared.candleCore"));
        }
        return out;
    }

    public static int[] drawPot(BlockStyle st) {
        int[] out = new int[SIZE * SIZE];
        int base = st.path.contains("decorated") ? IconPaletteData.color("shared.drawpotBaseDecorated2") : IconPaletteData.color("shared.drawpotBaseDecorated");
        fillPoly(out, new int[] {3, 5, 13, 5, 11, 14, 5, 14}, base);
        fillRect(out, 2, 4, 14, 6, lighten(base, 0.22f));
        fillRect(out, 4, 7, 12, 8, darken(base, 0.25f));
        line(out, 4, 9, 5, 13, lighten(base, 0.25f));
        if (st.path.contains("decorated")) {
            fillRect(out, 6, 9, 7, 10, IconPaletteData.color("shared.warmGold"));
            fillRect(out, 9, 10, 10, 11, IconPaletteData.color("shared.aquaGlow"));
        }
        return out;
    }

    public static int[] drawChest(BlockStyle st) {
        int[] out = new int[SIZE * SIZE];
        boolean ender = st.path.contains("ender");
        boolean trapped = st.path.contains("trapped");
        boolean disc = st.path.contains("disc");
        boolean copper = st.path.contains("copper");
        int wood = copper ? copperColor(st.path) : ender ? IconPaletteData.color("block.BlockObjects.drawChest.woodEnder") : disc ? IconPaletteData.color("block.BlockObjects.drawChest.woodDisc") : IconPaletteData.color("shared.timberBrown");
        int light = lighten(wood, 0.28f);
        int dark = darken(wood, 0.4f);
        int metal = copper ? IconPaletteData.color("shared.gold") : ender ? IconPaletteData.color("shared.prismarineCyan") : disc ? IconPaletteData.color("shared.drawchestMetalDisc") : trapped ? IconPaletteData.color("shared.crimson") : IconPaletteData.color("shared.brass");
        // 等距胸部：盖子顶部、正面、侧面。
        fillPoly(out, new int[] {2, 5, 9, 2, 14, 5, 7, 8}, light);
        fillPoly(out, new int[] {2, 5, 7, 8, 7, 14, 2, 11}, wood);
        fillPoly(out, new int[] {7, 8, 14, 5, 14, 11, 7, 14}, dark);
        fillRect(out, 7, 8, 9, 11, metal);
        line(out, 2, 7, 7, 10, dark);
        line(out, 7, 10, 14, 7, dark);
        line(out, 3, 6, 9, 3, IconPaletteData.color("shared.white"));
        if (trapped) {
            set(out, 5, 9, IconPaletteData.color("shared.drawchestCopper2"));
        }
        if (ender) {
            set(out, 10, 9, IconPaletteData.color("block.BlockObjects.drawChest.copper"));
        }
        if (disc) {
            fillCircle(out, 11, 9, 2, IconPaletteData.color("shared.drawchestCopper"));
            fillCircle(out, 11, 9, 1, IconPaletteData.color("shared.drawchestMetalDisc"));
            set(out, 11, 9, IconPaletteData.color("shared.drawchestCopper"));
            set(out, 4, 8, IconPaletteData.color("block.BlockObjects.drawChest.copper2"));
        }
        return out;
    }

    public static int[] drawShulker(BlockStyle st) {
        int[] out = new int[SIZE * SIZE];
        int color = st.base;
        int top = lighten(color, 0.18f);
        int dark = darken(color, 0.35f);
        fillPoly(out, new int[] {8, 1, 15, 5, 8, 9, 1, 5}, top);
        fillPoly(out, new int[] {1, 5, 8, 9, 8, 15, 1, 11}, color);
        fillPoly(out, new int[] {8, 9, 15, 5, 15, 11, 8, 15}, dark);
        line(out, 1, 5, 8, 9, darken(color, 0.5f));
        line(out, 8, 9, 15, 5, darken(color, 0.5f));
        line(out, 8, 9, 8, 15, darken(color, 0.5f));
        fillRect(out, 7, 8, 10, 11, lighten(color, 0.4f));
        set(out, 8, 9, IconPaletteData.color("shared.softWhite"));
        return out;
    }

    public static int[] drawAnvil(BlockStyle st) {
        int[] out = new int[SIZE * SIZE];
        int metal = IconPaletteData.color("shared.slateMetal");
        int light = lighten(metal, 0.35f);
        int dark = darken(metal, 0.35f);
        fillRect(out, 2, 3, 13, 6, metal);
        fillPoly(out, new int[] {13, 3, 15, 4, 13, 6}, metal);
        fillRect(out, 5, 6, 11, 10, metal);
        fillRect(out, 3, 10, 13, 14, metal);
        line(out, 3, 4, 12, 4, light);
        line(out, 6, 7, 10, 7, light);
        line(out, 4, 11, 12, 11, light);
        line(out, 4, 13, 12, 13, dark);
        line(out, 5, 8, 5, 10, dark);
        if (st.path.contains("chipped")) {
            fillRect(out, 3, 3, 5, 4, 0);
            fillRect(out, 2, 4, 4, 5, 0);
        }
        if (st.path.contains("damaged")) {
            line(out, 6, 4, 9, 5, dark);
            line(out, 8, 11, 11, 12, dark);
        }
        return out;
    }

    public static int[] drawCauldron(BlockStyle st) {
        int[] out = new int[SIZE * SIZE];
        int metal = IconPaletteData.color("shared.slateMetal");
        fillPoly(out, new int[] {2, 5, 14, 5, 13, 14, 3, 14}, metal);
        fillRect(out, 1, 4, 15, 6, lighten(metal, 0.25f));
        fillRect(out, 3, 6, 13, 8, darken(metal, 0.45f));
        int fluid = st.path.contains("lava") ? IconPaletteData.color("shared.lavaOrange")
                : st.path.contains("powder_snow") ? IconPaletteData.color("block.BlockObjects.drawCauldron.powderSnow")
                : st.path.contains("water") ? IconPaletteData.color("block.BlockObjects.drawCauldron.water") : IconPaletteData.color("block.BlockObjects.drawCauldron.water2");
        int shine = st.path.contains("lava") ? IconPaletteData.color("block.BlockObjects.drawCauldron.shineLava")
                : st.path.contains("powder_snow") ? IconPaletteData.color("shared.white")
                : st.path.contains("water") ? IconPaletteData.color("block.BlockObjects.drawCauldron.water3") : IconPaletteData.color("shared.emptyContainer");
        fillRect(out, 4, 8, 12, 13, fluid);
        line(out, 4, 9, 12, 9, shine);
        if (st.path.contains("powder_snow")) {
            fillRect(out, 5, 7, 11, 9, IconPaletteData.color("block.BlockObjects.drawCauldron.powderSnow2"));
            set(out, 8, 7, IconPaletteData.color("shared.white"));
        } else if (st.path.contains("lava")) {
            set(out, 6, 10, IconPaletteData.color("shared.torchGlow"));
            set(out, 10, 11, IconPaletteData.color("shared.torchGlow"));
        }
        fillRect(out, 2, 13, 4, 15, darken(metal, 0.3f));
        fillRect(out, 12, 13, 14, 15, darken(metal, 0.3f));
        return out;
    }

    public static int[] drawCampfire(BlockStyle st) {
        int[] out = new int[SIZE * SIZE];
        boolean soul = st.path.contains("soul");
        int log = IconPaletteData.color("shared.barrelBrown");
        line(out, 2, 12, 13, 9, log);
        line(out, 3, 10, 12, 13, darken(log, 0.25f));
        line(out, 2, 13, 13, 10, darken(log, 0.35f));
        int flame = soul ? IconPaletteData.color("block.BlockObjects.drawCampfire.flameSoul") : IconPaletteData.color("shared.lavaOrange");
        int core = soul ? IconPaletteData.color("block.BlockObjects.drawCampfire.coreSoul") : IconPaletteData.color("shared.torchGlow");
        fillPoly(out, new int[] {5, 10, 7, 4, 8, 7, 10, 2, 11, 7, 12, 10}, flame);
        fillPoly(out, new int[] {7, 10, 8, 5, 9, 8, 10, 5, 11, 10}, core);
        return out;
    }

    public static int[] drawBell(BlockStyle st) {
        int[] out = new int[SIZE * SIZE];
        int gold = IconPaletteData.color("shared.brass");
        fillRect(out, 7, 1, 9, 3, darken(gold, 0.3f));
        fillPoly(out, new int[] {4, 11, 5, 5, 7, 3, 9, 3, 11, 5, 12, 11}, gold);
        fillRect(out, 3, 11, 13, 13, lighten(gold, 0.2f));
        fillRect(out, 7, 13, 9, 15, darken(gold, 0.35f));
        line(out, 6, 5, 5, 10, IconPaletteData.color("shared.drawlanternCoreCopper"));
        line(out, 10, 5, 11, 10, darken(gold, 0.25f));
        return out;
    }

    public static int[] drawHopper(BlockStyle st) {
        int[] out = new int[SIZE * SIZE];
        int metal = IconPaletteData.color("shared.darkMetal");
        fillPoly(out, new int[] {2, 3, 14, 3, 11, 8, 5, 8}, metal);
        fillRect(out, 2, 2, 14, 4, lighten(metal, 0.28f));
        fillRect(out, 5, 8, 11, 12, darken(metal, 0.25f));
        fillRect(out, 6, 12, 10, 15, darken(metal, 0.4f));
        line(out, 3, 4, 13, 4, IconPaletteData.color("shared.silverSteel"));
        line(out, 6, 9, 10, 9, darken(metal, 0.5f));
        return out;
    }

    public static int[] drawBrewingStand(BlockStyle st) {
        int[] out = new int[SIZE * SIZE];
        int metal = IconPaletteData.color("block.BlockObjects.drawBrewingStand.metal");
        fillRect(out, 7, 3, 9, 13, metal);
        fillRect(out, 3, 11, 13, 14, darken(metal, 0.2f));
        fillRect(out, 2, 5, 14, 7, metal);
        fillRect(out, 2, 3, 5, 8, IconPaletteData.color("shared.drawchestCopper2"));
        fillRect(out, 11, 3, 14, 8, IconPaletteData.color("block.BlockObjects.drawBrewingStand.brewingBlue"));
        fillRect(out, 6, 8, 10, 11, IconPaletteData.color("shared.drawbrewingstandColor1"));
        fillRect(out, 7, 9, 9, 11, IconPaletteData.color("block.BlockObjects.drawBrewingStand.brewingTeal"));
        set(out, 8, 1, IconPaletteData.color("shared.candleGlow"));
        return out;
    }

    public static int[] drawConduit(BlockStyle st) {
        int[] out = new int[SIZE * SIZE];
        fillCircle(out, 8, 8, 6, IconPaletteData.color("block.BlockObjects.drawConduit.conduitRim"));
        fillCircle(out, 8, 8, 4, IconPaletteData.color("shared.drawsculkGlow"));
        fillCircle(out, 7, 7, 2, IconPaletteData.color("block.BlockObjects.drawConduit.conduitCore"));
        for (int[] p : new int[][] {{8, 1}, {8, 15}, {1, 8}, {15, 8}}) {
            set(out, p[0], p[1], IconPaletteData.color("shared.drawconduitColor1"));
        }
        strokeCircle(out, 8, 8, 6, IconPaletteData.color("block.BlockObjects.drawConduit.conduitBase"));
        return out;
    }

    public static int[] drawChain(BlockStyle st) {
        int[] out = new int[SIZE * SIZE];
        int base = st.path.contains("copper") ? st.base : IconPaletteData.color("shared.drawchainBaseCopper");
        int light = lighten(base, 0.42f);
        int dark = darken(base, 0.38f);
        for (int link = 0; link < 4; link++) {
            int y = 1 + link * 4;
            boolean vertical = link % 2 == 0;
            if (y + 4 > SIZE) {
                break;
            }
            if (vertical) {
                fillRect(out, 6, y, 10, y + 1, base);
                fillRect(out, 6, y + 1, 7, y + 4, base);
                fillRect(out, 9, y + 1, 10, y + 4, base);
                fillRect(out, 6, y + 3, 10, y + 4, base);
                line(out, 7, y + 1, 7, y + 3, light);
                set(out, 9, y + 3, dark);
            } else {
                fillRect(out, 7, y, 9, y + 1, dark);
                fillRect(out, 7, y + 3, 9, y + 4, dark);
                line(out, 8, y, 8, y + 3, base);
            }
        }
        set(out, 7, 1, IconPaletteData.color("shared.white"));
        return out;
    }

    public static int[] drawGrate(BlockStyle st) {
        int[] out = new int[SIZE * SIZE];
        int base = st.base;
        int light = lighten(base, 0.38f);
        int dark = darken(base, 0.38f);
        fillRect(out, 2, 2, 14, 14, base);
        fillRect(out, 3, 3, 7, 7, 0);
        fillRect(out, 9, 3, 13, 7, 0);
        fillRect(out, 3, 9, 7, 13, 0);
        fillRect(out, 9, 9, 13, 13, 0);
        strokeRect(out, 2, 2, 14, 14, dark);
        line(out, 2, 2, 13, 2, light);
        line(out, 2, 2, 2, 13, light);
        fillRect(out, 7, 2, 9, 15, base);
        fillRect(out, 2, 7, 15, 9, base);
        line(out, 7, 2, 7, 14, light);
        line(out, 3, 7, 13, 7, light);
        set(out, 3, 8, dark);
        set(out, 8, 14, dark);
        set(out, 13, 9, dark);
        return out;
    }

    public static int[] drawBulb(BlockStyle st) {
        int[] out = new int[SIZE * SIZE];
        int base = st.base;
        int glow = lighten(base, 0.55f);
        int dark = darken(base, 0.4f);
        fillCircle(out, 8, 7, 5, base);
        fillCircle(out, 7, 6, 2, glow);
        strokeRect(out, 6, 12, 10, 16, dark);
        fillRect(out, 6, 12, 10, 13, dark);
        fillRect(out, 7, 14, 9, 15, IconPaletteData.color("shared.drawbulbColor1"));
        line(out, 4, 6, 5, 4, lighten(base, 0.28f));
        line(out, 11, 4, 12, 6, dark);
        fillRect(out, 5, 11, 11, 12, base);
        line(out, 5, 11, 10, 11, glow);
        set(out, 6, 5, IconPaletteData.color("shared.white"));
        set(out, 9, 14, IconPaletteData.color("shared.drawbulbColor12"));
        return out;
    }


    public static int[] drawRod(BlockStyle st) {
        int[] out = new int[SIZE * SIZE];
        int base;
        if (st.path.contains("lightning_rod")) {
            if (st.path.contains("oxidized")) {
                base = IconPaletteData.color("block.BlockObjects.drawRod.oxidized");
            } else if (st.path.contains("weathered")) {
                base = IconPaletteData.color("block.BlockObjects.drawRod.weathered");
            } else if (st.path.contains("exposed")) {
                base = IconPaletteData.color("block.BlockObjects.drawRod.exposed");
            } else {
                base = IconPaletteData.color("shared.drawrawblockMetalCopper");
            }
            if (st.path.contains("waxed")) {
                base = lighten(base, 0.14f);
            }
        } else {
            base = IconPaletteData.color("shared.drawchainBaseCopper");
        }
        int light = lighten(base, 0.45f);
        int dark = darken(base, 0.4f);
        fillRect(out, 7, 3, 9, 14, base);
        fillRect(out, 8, 3, 9, 14, light);
        fillRect(out, 6, 13, 10, 15, dark);
        fillRect(out, 6, 12, 10, 13, base);
        fillRect(out, 7, 1, 9, 3, light);
        set(out, 7, 1, IconPaletteData.color("shared.white"));
        set(out, 8, 12, IconPaletteData.color("shared.lanternGold"));
        set(out, 8, 8, IconPaletteData.color("shared.lanternGold"));
        set(out, 8, 5, IconPaletteData.color("shared.lanternGold"));
        return out;
    }

    public static int[] drawCluster(BlockStyle st) {
        int[] out = new int[SIZE * SIZE];
        int base = st.path.contains("amethyst") ? IconPaletteData.color("shared.amethyst") : st.base;
        int light = lighten(base, 0.45f);
        int dark = darken(base, 0.35f);
        int spikes;
        if (st.path.contains("cluster")) {
            spikes = 5;
        } else if (st.path.contains("large")) {
            spikes = 4;
        } else if (st.path.contains("medium")) {
            spikes = 3;
        } else {
            spikes = 2;
        }
        int[][] positions = {
                {8, 13, 8, 2}, {5, 13, 4, 6}, {11, 13, 12, 5},
                {6, 13, 7, 5}, {10, 13, 10, 7}
        };
        for (int index = 0; index < spikes; index++) {
            int[] spike = positions[index];
            int bx = spike[0];
            int by = spike[1];
            int tx = spike[2];
            int ty = spike[3];
            fillPoly(out, new int[] {bx - 1, by, tx - 1, ty + 2, tx, ty, tx + 2, ty + 2, bx + 1, by}, base);
            line(out, tx, ty, bx - 1, by - 1, light);
            line(out, tx + 1, ty + 2, bx, by - 1, dark);
            set(out, tx, ty, IconPaletteData.color("shared.white"));
        }
        fillRect(out, 4, 13, 13, 15, dark);
        line(out, 5, 13, 11, 13, base);
        return out;
    }


    public static int[] drawStatue(BlockStyle st) {
        int[] out = new int[SIZE * SIZE];
        int base = copperColor(st.path);
        int light = lighten(base, 0.35f);
        int dark = darken(base, 0.38f);
        fillRect(out, 5, 2, 11, 6, base);
        fillRect(out, 4, 3, 5, 6, dark);
        fillRect(out, 11, 3, 12, 6, dark);
        fillRect(out, 6, 4, 7, 5, IconPaletteData.color("shared.prismarineCyan"));
        fillRect(out, 9, 4, 10, 5, IconPaletteData.color("shared.prismarineCyan"));
        line(out, 6, 2, 10, 2, light);
        fillRect(out, 4, 6, 12, 10, base);
        line(out, 5, 7, 5, 9, light);
        line(out, 11, 7, 11, 9, dark);
        fillRect(out, 3, 7, 5, 10, base);
        fillRect(out, 11, 7, 13, 10, base);
        fillRect(out, 5, 10, 8, 14, base);
        fillRect(out, 9, 10, 12, 14, base);
        fillRect(out, 3, 14, 8, 16, dark);
        fillRect(out, 9, 14, 14, 16, dark);
        line(out, 6, 11, 6, 13, light);
        line(out, 10, 11, 10, 13, light);
        return out;
    }


}
