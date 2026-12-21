package dev.modvoxel.client.ui.icon.block;

import dev.modvoxel.client.ui.icon.IconPaletteData;

import static dev.modvoxel.client.ui.icon.IconPixelOps.*;
import static dev.modvoxel.client.ui.icon.block.BlockTextures.*;

/** 方块特定的面部图案（熔炉、工作台、信标、浮雕……）。 */
public final class BlockObjectTextures {
    private BlockObjectTextures() {
    }

    public static void drawPumpkin(int[] tex, int base, boolean top, boolean carved, boolean lit) {
        int dark = darken(base, 0.32f);
        int light = lighten(base, 0.28f);
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                int color = (x % 4 == 0) ? dark : (x % 4 == 1 ? light : base);
                if (top) {
                    if (x == 7 || x == 8) color = IconPaletteData.color("shared.pumpkinStem");
                } else if (carved && y >= 4 && y <= 11) {
                    boolean eye = (y == 4 || y == 5) && ((x >= 4 && x <= 5) || (x >= 10 && x <= 11));
                    boolean nose = (y == 7) && (x == 7 || x == 8);
                    boolean mouth = y >= 9 && y <= 11 && x >= 4 && x <= 11;
                    if (eye || nose || mouth) {
                        color = lit ? IconPaletteData.color("shared.torchGlow") : IconPaletteData.color("block.BlockObjectTextures.drawPumpkin.lit");
                    }
                }
                tex[y * SIZE + x] = OPAQUE_ALPHA | color;
            }
        }
    }

    public static void drawMelon(int[] tex, int base, boolean top) {
        int dark = darken(base, 0.35f);
        int light = lighten(base, 0.25f);
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                int color = (x % 4 == 0) ? dark : (x % 4 == 1 ? light : base);
                if (top && (x == 7 || x == 8) && y < 5) color = IconPaletteData.color("shared.pumpkinStem");
                tex[y * SIZE + x] = OPAQUE_ALPHA | color;
            }
        }
    }

    public static void drawCactusTex(int[] tex, int base, boolean top) {
        int dark = darken(base, 0.35f);
        int light = lighten(base, 0.25f);
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                int color = (x % 4 == 0) ? dark : (x % 4 == 1 ? light : base);
                if (!top && (x + y * 3) % 7 == 0) color = IconPaletteData.color("shared.cactusSpine");
                tex[y * SIZE + x] = OPAQUE_ALPHA | color;
            }
        }
    }

    public static void drawBookshelf(int[] tex, int base, int wood) {
        drawPlanks(tex, wood, 0L, false);
        int[] books = bookshelfBooks();
        for (int shelf = 0; shelf < 2; shelf++) {
            int y0 = shelf == 0 ? 2 : 9;
            fillRect(tex, 1, y0, 15, y0 + 1, darken(wood, 0.5f));
            for (int x = 2; x < 14; x++) {
                if ((x + shelf * 3) % 2 == 0) {
                    int color = books[(x + shelf * 2) % books.length];
                    fillRect(tex, x, y0 + 1, x + 1, y0 + 6, color);
                    set(tex, x, y0 + 2, lighten(color, 0.3f));
                }
            }
            fillRect(tex, 1, y0 + 6, 15, y0 + 7, darken(wood, 0.55f));
        }
    }

    public static void drawCraftingTop(int[] tex, int wood) {
        drawPlanks(tex, wood, 0L, false);
        int dark = darken(wood, 0.55f);
        for (int i = 2; i <= 13; i += 4) {
            fillRect(tex, i, 2, i + 1, 14, dark);
            fillRect(tex, 2, i, 14, i + 1, dark);
        }
        strokeRect(tex, 2, 2, 14, 14, dark);
    }

    public static void drawCraftingSide(int[] tex, BlockStyle st) {
        int wood = st.wood >= 0 ? st.wood : woodPlanksDefault();
        drawPlanks(tex, wood, st.seed, false);
        int dark = darken(wood, 0.5f);
        fillRect(tex, 2, 2, 6, 3, dark);
        fillRect(tex, 3, 3, 4, 7, IconPaletteData.color("shared.stoneGrey"));
        fillRect(tex, 10, 3, 11, 8, IconPaletteData.color("shared.lightSteel"));
        fillRect(tex, 9, 8, 13, 9, dark);
        line(tex, 4, 10, 11, 10, dark);
    }

    public static int[] furnaceFront(BlockStyle st, int[] side) {
        int[] tex = side.clone();
        int dark = IconPaletteData.color("shared.furnacefrontDark");
        fillRect(tex, 3, 5, 13, 14, dark);
        fillRect(tex, 4, 4, 12, 6, darken(st.base, 0.35f));
        fillRect(tex, 5, 11, 11, 14, st.path.contains("smoker") ? IconPaletteData.color("block.BlockObjectTextures.furnaceFront.smoker") : IconPaletteData.color("shared.lavaOrange"));
        fillRect(tex, 7, 9, 9, 14, IconPaletteData.color("shared.torchGlow"));
        if (st.path.contains("blast_furnace")) {
            fillRect(tex, 3, 2, 13, 3, darken(st.base, 0.5f));
            fillRect(tex, 3, 14, 13, 15, darken(st.base, 0.5f));
        }
        if (st.path.contains("smoker")) {
            fillRect(tex, 4, 2, 12, 4, IconPaletteData.color("shared.slateMetal"));
        }
        return tex;
    }

    public static void drawSculk(int[] tex, int base, BlockStyle st, boolean top) {
        int dark = darken(base, 0.35f);
        int light = lighten(base, 0.35f);
        int glow = IconPaletteData.color("shared.drawsculkGlow");
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                float n = noise(st.seed, x, y);
                int color = n > 0.7f ? light : n < 0.3f ? dark : base;
                if ((x * 3 + y * 5) % 11 == 0) color = glow;
                tex[y * SIZE + x] = OPAQUE_ALPHA | color;
            }
        }
        if (st.path.contains("sensor")) {
            fillCircle(tex, 8, 8, 3, IconPaletteData.color("block.BlockObjectTextures.drawSculk.sensor"));
            fillCircle(tex, 8, 8, 1, glow);
            if (st.path.contains("calibrated")) {
                fillRect(tex, 3, 1, 5, 3, IconPaletteData.color("shared.drawsculkCalibrated"));
                fillRect(tex, 11, 1, 13, 3, IconPaletteData.color("shared.drawsculkCalibrated"));
            }
        } else if (st.path.contains("shrieker")) {
            fillRect(tex, 5, 6, 11, 11, IconPaletteData.color("block.BlockObjectTextures.drawSculk.shrieker"));
            fillRect(tex, 6, 7, 10, 10, glow);
        } else if (st.path.contains("catalyst")) {
            fillCircle(tex, 8, 8, 3, glow);
            fillCircle(tex, 8, 8, 1, IconPaletteData.color("shared.white"));
        } else if (top) {
            for (int i = 0; i < 4; i++) {
                fillRect(tex, 3 + i * 3, 3, 5 + i * 3, 12, dark);
            }
        }
    }

    public static void drawTarget(int[] tex, int base, boolean top) {
        int red = IconPaletteData.color("shared.crimson");
        int white = IconPaletteData.color("shared.parchment");
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                float d = (float) Math.sqrt((x - 7.5f) * (x - 7.5f) + (y - 7.5f) * (y - 7.5f));
                int color = d > 6.2f ? IconPaletteData.color("shared.drawtargetColor") : d > 4.6f ? white : d > 3.0f ? red : d > 1.4f ? white : red;
                tex[y * SIZE + x] = OPAQUE_ALPHA | color;
            }
        }
    }

    public static void drawSpawner(int[] tex, int base, long seed, boolean trial) {
        int dark = trial ? IconPaletteData.color("block.BlockObjectTextures.drawSpawner.darkTrial") : IconPaletteData.color("shared.charcoal");
        int metal = trial ? IconPaletteData.color("block.BlockObjectTextures.drawSpawner.metalTrial") : IconPaletteData.color("block.BlockObjectTextures.drawSpawner.metalTrial2");
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                tex[y * SIZE + x] = OPAQUE_ALPHA | ((x % 4 == 0 || y % 4 == 0) ? metal : dark);
            }
        }
        set(tex, 6, 6, trial ? IconPaletteData.color("shared.trialGlow") : IconPaletteData.color("shared.copperPatinaGlow"));
        set(tex, 10, 9, trial ? IconPaletteData.color("shared.prismarineCyan") : IconPaletteData.color("shared.trialGlow"));
        set(tex, 7, 11, IconPaletteData.color("shared.copperPatinaGlow"));
    }

    public static void drawBeacon(int[] tex, int base, boolean top) {
        int glass = IconPaletteData.color("block.BlockObjectTextures.drawBeacon.glass");
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                int color = (x == 0 || y == 0 || x == SIZE - 1 || y == SIZE - 1) ? IconPaletteData.color("block.BlockObjectTextures.drawBeacon.color") : glass;
                if (x - y == 0 || x - y == 1) color = IconPaletteData.color("shared.white");
                if (y >= 13) color = IconPaletteData.color("block.BlockObjectTextures.drawBeacon.beaconBase");
                tex[y * SIZE + x] = OPAQUE_ALPHA | color;
            }
        }
        fillCircle(tex, 8, 7, 2, IconPaletteData.color("shared.white"));
    }

    public static void drawDaylight(int[] tex, int base, boolean top) {
        int panel = IconPaletteData.color("block.BlockObjectTextures.drawDaylight.panel");
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                int color = base;
                if (top && x >= 2 && x <= 13 && y >= 2 && y <= 13) {
                    color = (x == 2 || y == 2 || x == 13 || y == 13) ? IconPaletteData.color("shared.brass") : panel;
                }
                tex[y * SIZE + x] = OPAQUE_ALPHA | color;
            }
        }
    }

    public static void drawBeehive(int[] tex, int base, boolean top) {
        int dark = darken(base, 0.35f);
        int light = lighten(base, 0.28f);
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                int color = (y % 4 == 0) ? dark : (y % 4 == 1 ? light : base);
                if (!top && x >= 6 && x <= 9 && y >= 6 && y <= 11) color = IconPaletteData.color("shared.drawbeehiveColor1");
                tex[y * SIZE + x] = OPAQUE_ALPHA | color;
            }
        }
    }

    public static void drawBarrel(int[] tex, int base, boolean top) {
        int wood = stWoodOr(base);
        drawPlanks(tex, wood, 0L, false);
        int band = IconPaletteData.color("shared.darkMetal");
        fillRect(tex, 0, 3, 16, 5, band);
        fillRect(tex, 0, 11, 16, 13, band);
        if (top) {
            fillRect(tex, 0, 0, 16, 2, darken(wood, 0.3f));
            fillRect(tex, 0, 14, 16, 16, darken(wood, 0.3f));
        }
    }

    public static int stWoodOr(int base) {
        return base == 0 ? IconPaletteData.color("shared.barkBrown") : base;
    }

    public static void drawComposter(int[] tex, int base) {
        int wood = base;
        int dark = darken(wood, 0.4f);
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                int color = (x % 4 == 0) ? dark : wood;
                if (y == 0 || y == 15) color = dark;
                tex[y * SIZE + x] = OPAQUE_ALPHA | color;
            }
        }
        fillRect(tex, 3, 4, 13, 8, IconPaletteData.color("block.BlockObjectTextures.drawComposter.compostInterior"));
    }

    public static void drawJukebox(int[] tex, int base, boolean top, boolean jukebox) {
        drawPlanks(tex, jukebox ? base : IconPaletteData.color("shared.jukeboxWood"), jukebox ? 0L : 17L, false);
        if (jukebox && top) {
            fillCircle(tex, 8, 8, 4, IconPaletteData.color("shared.discBody"));
            fillCircle(tex, 8, 8, 2, IconPaletteData.color("shared.brass"));
            set(tex, 8, 8, IconPaletteData.color("shared.discHole"));
        } else if (jukebox) {
            fillRect(tex, 3, 4, 13, 12, IconPaletteData.color("block.BlockObjectTextures.drawJukebox.jukeboxBody"));
            fillCircle(tex, 8, 8, 3, IconPaletteData.color("shared.discBody"));
            fillCircle(tex, 8, 8, 1, IconPaletteData.color("shared.brass"));
        } else {
            fillRect(tex, 2, 5, 14, 11, IconPaletteData.color("shared.drawjukeboxColor1"));
            fillRect(tex, 4, 6, 7, 8, IconPaletteData.color("shared.brass"));
            fillRect(tex, 9, 6, 12, 8, IconPaletteData.color("block.BlockObjectTextures.drawJukebox.jukeboxNoteBlue"));
            fillRect(tex, 5, 9, 11, 10, IconPaletteData.color("block.BlockObjectTextures.drawJukebox.jukeboxSlot"));
            set(tex, 3, 6, IconPaletteData.color("shared.softWhite"));
        }
    }

    public static void drawPiston(int[] tex, int base, boolean top) {
        int wood = stWoodOr(base);
        drawPlanks(tex, wood, 0L, false);
        int metal = IconPaletteData.color("shared.lightSteel");
        if (top) {
            fillRect(tex, 3, 3, 13, 13, metal);
            strokeRect(tex, 3, 3, 13, 13, darken(metal, 0.4f));
        } else {
            fillRect(tex, 0, 2, 16, 4, darken(wood, 0.4f));
            fillRect(tex, 0, 12, 16, 14, darken(wood, 0.4f));
            fillRect(tex, 5, 5, 11, 11, IconPaletteData.color("shared.slateMetal"));
        }
    }

    public static void drawObserver(int[] tex, int base, boolean top) {
        int stone = IconPaletteData.color("shared.darkMetal");
        drawStoneNoise(tex, stone, 0L);
        if (!top) {
            fillRect(tex, 3, 4, 13, 11, IconPaletteData.color("shared.drawobserverColor1"));
            fillRect(tex, 6, 6, 10, 9, IconPaletteData.color("shared.crimson"));
            set(tex, 7, 7, IconPaletteData.color("shared.redstoneCore"));
        } else {
            fillRect(tex, 4, 4, 12, 12, IconPaletteData.color("shared.slateMetal"));
            line(tex, 5, 10, 10, 5, IconPaletteData.color("shared.silverSteel"));
        }
    }

    public static void drawDispenser(int[] tex, int base, boolean top) {
        drawStoneNoise(tex, base, 0L);
        if (!top) {
            fillRect(tex, 4, 4, 12, 12, IconPaletteData.color("shared.drawobserverColor1"));
            fillCircle(tex, 8, 8, 3, IconPaletteData.color("shared.furnacefrontDark"));
            fillCircle(tex, 8, 8, 1, IconPaletteData.color("shared.drawdispenserColor1"));
        }
    }

    public static void drawEnchanting(int[] tex, int base, boolean top) {
        int obsidian = IconPaletteData.color("shared.drawenchantingObsidian");
        drawStoneNoise(tex, obsidian, 0L);
        if (top) {
            fillRect(tex, 2, 2, 14, 14, IconPaletteData.color("shared.bannerCrimson"));
            fillRect(tex, 4, 4, 12, 12, IconPaletteData.color("block.BlockObjectTextures.drawEnchanting.enchantingCloth"));
            fillPoly(tex, new int[] {6, 8, 8, 5, 10, 8, 8, 11}, IconPaletteData.color("shared.parchment"));
        } else {
            fillRect(tex, 4, 4, 12, 12, IconPaletteData.color("shared.drawenchantingColor1"));
        }
    }

    public static void drawPortalFrame(int[] tex, int base, boolean top) {
        drawStoneNoise(tex, IconPaletteData.color("block.BlockObjectTextures.drawPortalFrame.portalFrameStone"), 0L);
        if (top) {
            fillCircle(tex, 8, 8, 4, IconPaletteData.color("shared.deepGreen"));
            fillCircle(tex, 8, 8, 2, IconPaletteData.color("block.BlockObjectTextures.drawPortalFrame.portalFrameGem"));
            set(tex, 8, 8, IconPaletteData.color("block.BlockObjectTextures.drawPortalFrame.portalFrameEye"));
        } else {
            fillRect(tex, 4, 5, 12, 11, IconPaletteData.color("shared.deepGreen"));
        }
    }

    public static void drawRespawnAnchor(int[] tex, int base, boolean top) {
        int obsidian = IconPaletteData.color("block.BlockObjectTextures.drawRespawnAnchor.obsidian");
        drawStoneNoise(tex, obsidian, 0L);
        if (top) {
            fillCircle(tex, 8, 8, 3, IconPaletteData.color("shared.emeraldGlow"));
            fillCircle(tex, 8, 8, 1, IconPaletteData.color("block.BlockObjectTextures.drawRespawnAnchor.respawnGlow"));
        } else {
            fillRect(tex, 5, 5, 11, 11, IconPaletteData.color("shared.drawrespawnanchorColor1"));
            set(tex, 7, 7, IconPaletteData.color("shared.drawrespawnanchorColor12"));
            set(tex, 9, 9, IconPaletteData.color("shared.drawrespawnanchorColor12"));
        }
    }

    public static void drawSeaLantern(int[] tex, int base) {
        int light = IconPaletteData.color("block.BlockObjectTextures.drawSeaLantern.light");
        int mid = IconPaletteData.color("shared.drawsealanternMid");
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                int color = ((x + y) % 5 == 0) ? light : mid;
                if (x == 0 || y == 0 || x == SIZE - 1 || y == SIZE - 1) color = IconPaletteData.color("block.BlockObjectTextures.drawSeaLantern.seaLanternRim");
                tex[y * SIZE + x] = OPAQUE_ALPHA | color;
            }
        }
    }

    public static void drawGlowstone(int[] tex, int base, long seed) {
        int light = IconPaletteData.color("shared.paleGlow");
        int dark = IconPaletteData.color("shared.honeyDark");
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                float n = noise(seed, x, y);
                tex[y * SIZE + x] = OPAQUE_ALPHA | (n > 0.65f ? light : n < 0.35f ? dark : base);
            }
        }
    }

    public static void drawHay(int[] tex, int base, boolean top) {
        int dark = IconPaletteData.color("block.BlockObjectTextures.drawHay.dark");
        int light = IconPaletteData.color("shared.warmGold");
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                int color = (x % 4 == 0) ? dark : (x % 4 == 1 ? light : base);
                if (!top && (y == 2 || y == 13)) color = IconPaletteData.color("block.BlockObjectTextures.drawHay.hayBand");
                tex[y * SIZE + x] = OPAQUE_ALPHA | color;
            }
        }
    }

    public static void drawSponge(int[] tex, int base, long seed) {
        int dark = IconPaletteData.color("block.BlockObjectTextures.drawSponge.dark");
        int light = IconPaletteData.color("block.BlockObjectTextures.drawSponge.light");
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                float n = noise(seed, x, y);
                tex[y * SIZE + x] = OPAQUE_ALPHA | (n > 0.68f ? light : n < 0.3f ? dark : base);
            }
        }
    }

    public static void drawStoneNoise(int[] tex, int base, long seed) {
        int light = lighten(base, 0.22f);
        int dark = darken(base, 0.3f);
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                float n = noise(seed, x, y);
                tex[y * SIZE + x] = OPAQUE_ALPHA | (n > 0.64f ? light : n < 0.34f ? dark : base);
            }
        }
    }


}
