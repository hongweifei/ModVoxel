package dev.modvoxel.client.ui.icon.item;

import dev.modvoxel.client.ui.icon.IconPaletteData;

import static dev.modvoxel.client.ui.icon.IconPixelOps.*;

/** 实用物品、运输、纸张、设备配件和后备产物。 */
public final class ItemObjects {
    private ItemObjects() {
    }

    public static int[] drawDiscItem(String path, int[] raw) {
        int[] out = new int[SIZE * SIZE];
        int hash = path.hashCode();
        int disc = IconPaletteData.color("shared.discBody");
        int rim = IconPaletteData.color("shared.drawdiscitemRim");
        int label = discColor(path);
        fillCircle(out, 8, 8, 6, rim);
        fillCircle(out, 8, 8, 5, disc);
        fillCircle(out, 8, 8, 2, label);
        set(out, 8, 8, IconPaletteData.color("shared.discHole"));
        for (int x = 4; x <= 11; x++) {
            if ((x + 2) % 3 == 0) {
                set(out, x, 4, IconPaletteData.color("shared.discRim"));
            }
        }
        int arc = Math.floorMod(hash, 4);
        if (arc == 1) {
            fillRect(out, 5, 6, 7, 8, label);
        } else if (arc == 2) {
            fillRect(out, 9, 6, 11, 8, label);
        } else if (arc == 3) {
            fillRect(out, 7, 10, 9, 12, label);
        }
        line(out, 5, 4, 10, 3, IconPaletteData.color("object.ItemObjects.drawDiscItem.discGroove"));
        set(out, 6, 5, IconPaletteData.color("shared.white"));
        return out;
    }

    public static int[] drawEggItem(String path, int[] raw) {
        int[] out = new int[SIZE * SIZE];
        int hash = path.hashCode();
        int base = eggColor(path);
        int accent = hsl(Math.floorMod(hash * 0x9E3779B9, 360) / 360.0f, 0.72f, 0.56f);
        int light = lighten(base, 0.35f);
        int dark = darken(base, 0.35f);
        fillEllipse(out, 8, 8, 5, 6, base);
        fillEllipse(out, 6, 5, 2, 2, light);
        int spots = 3 + Math.floorMod(hash >>> 3, 3);
        for (int i = 0; i < spots; i++) {
            int sx = 4 + Math.floorMod(hash >>> (i * 5 + 2), 8);
            int sy = 4 + Math.floorMod(hash >>> (i * 5 + 5), 9);
            fillCircle(out, sx, sy, 1, (i % 2 == 0) ? accent : dark);
            set(out, sx, sy - 1, lighten(accent, 0.35f));
        }
        set(out, 10, 8, dark);
        set(out, 6, 10, dark);
        set(out, 9, 12, dark);
        if (path.contains("spawn")) {
            fillRect(out, 7, 7, 9, 9, lighten(base, 0.55f));
            set(out, 8, 8, accent);
        }
        return out;
    }


    public static int[] drawPaperItem(String path, int[] raw) {
        int[] out = new int[SIZE * SIZE];
        if (path.contains("book")) {
            boolean knowledge = path.contains("knowledge");
            boolean writable = path.contains("writable");
            boolean written = path.contains("written");
            boolean enchanted = path.contains("enchanted");
            int cover = knowledge ? IconPaletteData.color("shared.deepGreen") : writable ? IconPaletteData.color("shared.jukeboxWood") : written ? IconPaletteData.color("object.ItemObjects.drawPaperItem.coverWritten")
                    : enchanted ? IconPaletteData.color("object.ItemObjects.drawPaperItem.enchanted") : path.contains("red") ? IconPaletteData.color("shared.crimsonRoot") : IconPaletteData.color("shared.drawenchantingColor1");
            fillRect(out, 3, 2, 13, 14, cover);
            fillRect(out, 4, 3, 12, 13, lighten(cover, 0.15f));
            fillRect(out, 3, 3, 4, 14, darken(cover, 0.35f));
            fillRect(out, 5, 4, 11, 5, IconPaletteData.color("shared.parchment"));
            fillRect(out, 5, 12, 11, 13, IconPaletteData.color("shared.parchment"));
            fillRect(out, 7, 5, 9, 12, (knowledge || writable) ? IconPaletteData.color("shared.brass") : IconPaletteData.color("shared.gold"));
            if (knowledge) {
                fillCircle(out, 8, 8, 2, IconPaletteData.color("shared.warmGold"));
                set(out, 8, 8, IconPaletteData.color("object.ItemObjects.drawPaperItem.red"));
            } else if (writable) {
                line(out, 2, 13, 13, 3, IconPaletteData.color("shared.drawpaperitemRed3"));
                fillPoly(out, new int[] {4, 12, 2, 15, 6, 14}, IconPaletteData.color("shared.parchment"));
            } else if (written) {
                fillRect(out, 10, 2, 13, 4, IconPaletteData.color("shared.crimson"));
                line(out, 6, 7, 10, 7, IconPaletteData.color("shared.drawpaperitemRed"));
                line(out, 6, 9, 10, 9, IconPaletteData.color("shared.drawpaperitemRed"));
            } else if (enchanted) {
                set(out, 9, 6, IconPaletteData.color("shared.drawpaperitemRed2"));
                set(out, 6, 9, IconPaletteData.color("shared.drawpaperitemRed2"));
                set(out, 8, 10, IconPaletteData.color("shared.white"));
            }
            return out;
        }
        if (path.contains("map")) {
            int hash = path.hashCode();
            int paper = mix(IconPaletteData.color("object.ItemObjects.drawPaperItem.paperMap"), hashColor(path), 0.24f);
            int land = mix(IconPaletteData.color("object.ItemObjects.drawPaperItem.landMap"), hashColor(path + "#land"), 0.34f);
            int water = mix(IconPaletteData.color("object.ItemObjects.drawPaperItem.waterMap"), hashColor(path + "#water"), 0.25f);
            fillPoly(out, new int[] {2, 3, 13, 2, 14, 12, 3, 14}, paper);
            fillPoly(out, new int[] {2, 3, 13, 2, 14, 12, 3, 14}, 0);
            fillPoly(out, new int[] {2, 3, 13, 2, 14, 12, 3, 14}, paper);
            int ox = Math.floorMod(hash >>> 4, 3);
            int oy = Math.floorMod(hash >>> 7, 2);
            fillPoly(out, new int[] {4 + ox, 5 + oy, 8, 4, 10 + ox, 8, 6, 9}, land);
            fillPoly(out, new int[] {5, 10, 9 + ox, 9, 11, 12 - oy, 6, 12}, water);
            line(out, 7, 8, 12, 10, IconPaletteData.color("shared.drawpottedTwigDead"));
            for (int mark = 0; mark < 2; mark++) {
                int mx = 5 + Math.floorMod(hash >>> (mark * 5 + 8), 7);
                int my = 5 + Math.floorMod(hash >>> (mark * 5 + 11), 6);
                set(out, mx, my, mark == 0 ? IconPaletteData.color("shared.crimson") : IconPaletteData.color("shared.brass"));
            }
            return out;
        }
        int paper = IconPaletteData.color("shared.parchment");
        fillPoly(out, new int[] {3, 2, 12, 2, 14, 4, 14, 14, 3, 14}, paper);
        fillPoly(out, new int[] {12, 2, 12, 4, 14, 4}, IconPaletteData.color("shared.drawpaperitemMap"));
        for (int y = 5; y <= 12; y += 2) {
            line(out, 5, y, 11, y, IconPaletteData.color("shared.stoneGrey"));
        }
        return out;
    }

    public static int[] drawCompassItem(String path, int[] raw) {
        int[] out = new int[SIZE * SIZE];
        boolean clock = path.contains("clock");
        boolean recovery = path.contains("recovery");
        int metal = clock ? IconPaletteData.color("object.ItemObjects.drawCompassItem.metalClock") : recovery ? IconPaletteData.color("object.ItemObjects.drawCompassItem.metalRecovery") : IconPaletteData.color("shared.drawcompassitemMetalRecovery");
        fillCircle(out, 8, 8, 6, darken(metal, 0.4f));
        fillCircle(out, 8, 8, 5, metal);
        fillCircle(out, 8, 8, 4, clock ? IconPaletteData.color("object.ItemObjects.drawCompassItem.clock") : recovery ? IconPaletteData.color("object.ItemObjects.drawCompassItem.recovery") : IconPaletteData.color("object.ItemObjects.drawCompassItem.recovery2"));
        if (clock) {
            line(out, 8, 8, 8, 5, IconPaletteData.color("shared.softWhite"));
            line(out, 8, 8, 11, 9, IconPaletteData.color("shared.softWhite"));
            set(out, 8, 8, IconPaletteData.color("shared.gold"));
        } else if (recovery) {
            fillPoly(out, new int[] {8, 4, 10, 8, 8, 11, 6, 8}, IconPaletteData.color("shared.prismarineCyan"));
            line(out, 8, 5, 8, 10, IconPaletteData.color("shared.drawtorchFlamecoreSoul"));
            fillCircle(out, 8, 8, 1, IconPaletteData.color("object.ItemObjects.drawCompassItem.recovery3"));
            set(out, 5, 4, IconPaletteData.color("shared.white"));
            set(out, 10, 10, IconPaletteData.color("shared.mintGlow"));
        } else {
            fillPoly(out, new int[] {8, 4, 10, 8, 8, 11, 6, 8}, IconPaletteData.color("shared.crimson"));
            line(out, 8, 5, 8, 10, IconPaletteData.color("shared.softWhite"));
            set(out, 8, 8, IconPaletteData.color("shared.gold"));
        }
        set(out, 5, 4, IconPaletteData.color("shared.white"));
        return out;
    }

    public static int[] drawBoatItem(String path, int[] raw) {
        int[] out = new int[SIZE * SIZE];
        int wood = path.contains("bamboo") ? IconPaletteData.color("shared.drawleverColor1") : path.contains("cherry") ? IconPaletteData.color("shared.drawboatitemWoodCherry")
                : path.contains("acacia") ? IconPaletteData.color("shared.drawboatitemAcacia") : path.contains("birch") ? IconPaletteData.color("shared.drawboatitemBirch")
                : path.contains("dark_oak") ? IconPaletteData.color("object.ItemObjects.drawBoatItem.darkOak") : path.contains("jungle") ? IconPaletteData.color("object.ItemObjects.drawBoatItem.jungle")
                : path.contains("mangrove") ? IconPaletteData.color("object.ItemObjects.drawBoatItem.mangrove") : path.contains("pale_oak") ? IconPaletteData.color("shared.drawboatitemPaleOak")
                : path.contains("poplar") ? IconPaletteData.color("object.ItemObjects.drawBoatItem.poplar")
                : path.contains("spruce") ? IconPaletteData.color("shared.drawboatitemSpruce")
                : path.contains("oak") ? IconPaletteData.color("shared.drawboatitemOak") : IconPaletteData.color("shared.drawplantTwigDeadBush");
        fillPoly(out, new int[] {1, 7, 5, 11, 13, 11, 15, 7, 12, 9, 4, 9}, wood);
        fillPoly(out, new int[] {2, 7, 5, 6, 12, 6, 14, 7, 11, 8, 4, 8}, lighten(wood, 0.35f));
        fillPoly(out, new int[] {2, 8, 5, 12, 13, 12, 14, 8, 11, 10, 4, 10}, darken(wood, 0.3f));
        line(out, 4, 12, 2, 15, IconPaletteData.color("shared.barrelBrown"));
        line(out, 12, 12, 14, 15, IconPaletteData.color("shared.barrelBrown"));
        line(out, 7, 10, 8, 14, IconPaletteData.color("shared.barrelBrown"));
        if (path.contains("chest")) {
            fillRect(out, 6, 5, 10, 8, IconPaletteData.color("shared.timberBrown"));
            fillRect(out, 7, 6, 9, 7, IconPaletteData.color("shared.brass"));
        }
        return out;
    }

    public static int[] drawMinecartItem(String path, int[] raw) {
        int[] out = new int[SIZE * SIZE];
        int metal = IconPaletteData.color("shared.drawdispenserColor1");
        fillPoly(out, new int[] {2, 4, 14, 4, 12, 11, 4, 11}, metal);
        fillRect(out, 2, 3, 14, 5, lighten(metal, 0.35f));
        fillRect(out, 3, 5, 13, 6, darken(metal, 0.45f));
        strokeRect(out, 2, 4, 14, 11, darken(metal, 0.5f));
        fillCircle(out, 5, 12, 2, IconPaletteData.color("shared.emptyContainer"));
        fillCircle(out, 11, 12, 2, IconPaletteData.color("shared.emptyContainer"));
        set(out, 5, 12, IconPaletteData.color("shared.lightSteel"));
        set(out, 11, 12, IconPaletteData.color("shared.lightSteel"));
        if (path.contains("chest")) {
            fillRect(out, 5, 1, 11, 5, IconPaletteData.color("shared.timberBrown"));
            fillRect(out, 7, 2, 9, 4, IconPaletteData.color("shared.brass"));
        } else if (path.contains("hopper")) {
            fillPoly(out, new int[] {4, 1, 12, 1, 10, 4, 6, 4}, IconPaletteData.color("shared.darkMetal"));
            fillRect(out, 5, 2, 11, 3, IconPaletteData.color("shared.lightSteel"));
            fillRect(out, 7, 3, 9, 5, IconPaletteData.color("shared.slateMetal"));
        } else if (path.contains("furnace")) {
            fillRect(out, 5, 1, 11, 5, IconPaletteData.color("shared.greyStone"));
            fillRect(out, 7, 2, 9, 4, IconPaletteData.color("shared.lavaOrange"));
        } else if (path.contains("command_block")) {
            fillRect(out, 5, 1, 11, 5, IconPaletteData.color("shared.drawminecartitemCommandBlock2"));
            fillRect(out, 6, 2, 10, 4, IconPaletteData.color("shared.drawminecartitemCommandBlock3"));
            set(out, 7, 2, IconPaletteData.color("shared.crimson"));
            set(out, 9, 3, IconPaletteData.color("shared.drawminecartitemCommandBlock"));
        } else if (path.contains("spawner")) {
            fillRect(out, 5, 1, 11, 5, IconPaletteData.color("object.ItemObjects.drawMinecartItem.spawner"));
            set(out, 7, 2, IconPaletteData.color("shared.copperPatinaGlow"));
            set(out, 9, 3, IconPaletteData.color("shared.trialGlow"));
            line(out, 5, 2, 11, 2, IconPaletteData.color("object.ItemObjects.drawMinecartItem.spawner2"));
        } else if (path.contains("tnt")) {
            fillRect(out, 5, 1, 11, 5, IconPaletteData.color("shared.crimson"));
            fillRect(out, 7, 1, 9, 5, IconPaletteData.color("shared.parchment"));
        }
        return out;
    }


    public static int[] drawLeatherItem(String path, int[] raw) {
        int[] out = new int[SIZE * SIZE];
        if (path.contains("membrane")) {
            int color = IconPaletteData.color("object.ItemObjects.drawLeatherItem.colorMembrane");
            fillPoly(out, new int[] {8, 1, 14, 6, 11, 14, 5, 12, 2, 6}, color);
            fillPoly(out, new int[] {8, 3, 11, 7, 9, 11, 6, 9, 4, 6}, lighten(color, 0.35f));
            line(out, 8, 2, 8, 12, IconPaletteData.color("shared.drawleatheritemMembrane2"));
            line(out, 3, 7, 8, 9, IconPaletteData.color("shared.drawleatheritemMembrane"));
            line(out, 8, 9, 13, 7, IconPaletteData.color("shared.drawleatheritemMembrane"));
            set(out, 6, 5, IconPaletteData.color("shared.white"));
            return out;
        }
        if (path.contains("rabbit_hide")) {
            int color = IconPaletteData.color("object.ItemObjects.drawLeatherItem.colorRabbitHide");
            fillEllipse(out, 8, 8, 5, 4, color);
            fillEllipse(out, 8, 8, 3, 2, lighten(color, 0.3f));
            line(out, 4, 9, 12, 7, darken(color, 0.3f));
            set(out, 6, 6, IconPaletteData.color("shared.white"));
            return out;
        }
        int leather = IconPaletteData.color("shared.drawfooditemMeatCooked");
        fillPoly(out, new int[] {3, 3, 8, 5, 13, 3, 14, 8, 11, 13, 6, 14, 2, 9}, leather);
        fillPoly(out, new int[] {5, 5, 8, 6, 11, 5, 12, 8, 10, 11, 6, 12, 4, 9}, lighten(leather, 0.28f));
        set(out, 6, 6, IconPaletteData.color("shared.white"));
        line(out, 9, 9, 12, 8, darken(leather, 0.3f));
        return out;
    }

    public static int[] drawFeatherItem(String path, int[] raw) {
        int[] out = new int[SIZE * SIZE];
        int feather = IconPaletteData.color("object.ItemObjects.drawFeatherItem.feather");
        int light = IconPaletteData.color("shared.white");
        int dark = IconPaletteData.color("object.ItemObjects.drawFeatherItem.dark");
        line(out, 2, 14, 13, 2, dark);
        fillPoly(out, new int[] {5, 11, 8, 4, 13, 1, 14, 4, 10, 9, 6, 12}, feather);
        line(out, 8, 5, 12, 2, light);
        line(out, 6, 10, 10, 7, light);
        line(out, 4, 13, 7, 11, dark);
        set(out, 12, 3, light);
        return out;
    }

    public static int[] drawStringItem(String path, int[] raw) {
        int[] out = new int[SIZE * SIZE];
        int white = IconPaletteData.color("object.ItemObjects.drawStringItem.white");
        int shadow = IconPaletteData.color("object.ItemObjects.drawStringItem.shadow");
        line(out, 2, 12, 6, 4, white);
        line(out, 3, 13, 7, 5, shadow);
        line(out, 6, 4, 10, 12, white);
        line(out, 7, 5, 11, 13, shadow);
        line(out, 10, 12, 14, 5, white);
        line(out, 11, 13, 14, 7, shadow);
        line(out, 4, 8, 11, 8, white);
        set(out, 12, 4, IconPaletteData.color("shared.white"));
        return out;
    }

    public static int[] drawShellItem(String path, int[] raw) {
        int[] out = new int[SIZE * SIZE];
        boolean scute = path.contains("scute");
        int color = scute ? (path.contains("armadillo") ? IconPaletteData.color("shared.hideBrown") : path.contains("turtle") ? IconPaletteData.color("shared.drawcropblockPumpkin") : IconPaletteData.color("object.ItemObjects.drawShellItem.colorScute"))
                : path.contains("shulker") ? IconPaletteData.color("object.ItemObjects.drawShellItem.shulker") : path.contains("nautilus") ? IconPaletteData.color("object.ItemObjects.drawShellItem.nautilus") : IconPaletteData.color("object.ItemObjects.drawShellItem.nautilus2");
        int light = lighten(color, 0.35f);
        int dark = darken(color, 0.4f);
        if (scute) {
            fillPoly(out, new int[] {3, 4, 13, 3, 14, 9, 10, 14, 5, 13, 2, 8}, color);
            fillPoly(out, new int[] {5, 5, 11, 5, 11, 9, 8, 11, 5, 9}, light);
            line(out, 4, 8, 11, 12, dark);
        } else {
            fillPoly(out, new int[] {8, 2, 13, 4, 14, 10, 10, 14, 5, 13, 2, 9, 3, 4}, color);
            fillPoly(out, new int[] {8, 3, 11, 5, 12, 9, 9, 12, 5, 11, 4, 8, 4, 5}, light);
            line(out, 8, 3, 8, 13, dark);
            set(out, 6, 5, IconPaletteData.color("shared.white"));
        }
        return out;
    }


    public static int[] drawBannerPatternItem(String path, int[] raw) {
        int[] out = new int[SIZE * SIZE];
        int hash = path.hashCode();
        int cloth = hsl(Math.floorMod(hash * 0x9E3779B9, 360) / 360.0f, 0.55f, 0.52f);
        int accent = hsl(Math.floorMod(hash * 0x85EBCA6B + 140, 360) / 360.0f, 0.7f, 0.62f);
        fillPoly(out, new int[] {3, 2, 13, 2, 13, 14, 3, 14}, cloth);
        strokeRect(out, 3, 2, 13, 14, darken(cloth, 0.35f));
        int motif = Math.floorMod(hash >>> 4, 6);
        if (motif == 0) {
            fillPoly(out, new int[] {5, 5, 8, 3, 11, 5, 11, 10, 8, 12, 5, 10}, accent);
        } else if (motif == 1) {
            fillRect(out, 5, 5, 11, 7, accent);
            fillRect(out, 7, 7, 9, 12, accent);
        } else if (motif == 2) {
            fillCircle(out, 8, 7, 3, accent);
            fillRect(out, 5, 10, 11, 12, accent);
        } else if (motif == 3) {
            line(out, 4, 12, 12, 4, accent);
            line(out, 4, 8, 8, 4, accent);
            line(out, 8, 12, 12, 8, accent);
        } else if (motif == 4) {
            fillPoly(out, new int[] {4, 11, 8, 4, 12, 11}, accent);
        } else {
            fillRect(out, 5, 5, 8, 8, accent);
            fillRect(out, 9, 9, 12, 12, accent);
        }
        set(out, 8, 7, lighten(accent, 0.45f));
        return out;
    }

    public static int[] drawTemplateItem(String path, int[] raw) {
        int[] out = new int[SIZE * SIZE];
        int hash = path.hashCode();
        boolean upgrade = path.contains("upgrade");
        int baseOuter = upgrade ? IconPaletteData.color("object.ItemObjects.drawTemplateItem.baseouterUpgrade") : mix(IconPaletteData.color("shared.greyStone"), hashColor(path), 0.28f);
        int baseInner = mix(IconPaletteData.color("shared.drawcompassitemMetalRecovery"), hashColor(path + "#inner"), 0.25f);
        int accent = hsl(Math.floorMod(hash * 0x9E3779B9 + 190, 360) / 360.0f, 0.68f, 0.58f);
        int accent2 = hsl(Math.floorMod(hash * 0x85EBCA6B + 40, 360) / 360.0f, 0.62f, 0.48f);
        fillPoly(out, new int[] {3, 2, 13, 2, 14, 4, 14, 13, 12, 14, 4, 14, 2, 12, 2, 4}, baseOuter);
        fillPoly(out, new int[] {4, 3, 12, 3, 13, 5, 13, 12, 11, 13, 5, 13, 3, 11, 3, 5}, baseInner);
        int motif = Math.floorMod(hash >>> 5, 6);
        if (motif == 0) {
            fillRect(out, 5, 5, 11, 6, accent);
            fillRect(out, 7, 7, 9, 12, accent2);
        } else if (motif == 1) {
            fillPoly(out, new int[] {8, 4, 11, 8, 8, 12, 5, 8}, accent);
            set(out, 8, 8, accent2);
        } else if (motif == 2) {
            fillRect(out, 5, 6, 11, 8, accent2);
            fillRect(out, 5, 10, 11, 12, accent);
        } else if (motif == 3) {
            line(out, 5, 5, 11, 12, accent);
            line(out, 11, 5, 5, 12, accent2);
        } else if (motif == 4) {
            fillCircle(out, 8, 8, 3, accent);
            fillCircle(out, 8, 8, 1, accent2);
        } else {
            fillRect(out, 5, 5, 7, 12, accent);
            fillRect(out, 9, 5, 11, 12, accent2);
        }
        if (upgrade) {
            fillRect(out, 6, 12, 10, 13, IconPaletteData.color("shared.brass"));
        }
        set(out, 6, 4, IconPaletteData.color("shared.white"));
        return out;
    }

    public static int[] drawTagItem(String path, int[] raw) {
        int[] out = new int[SIZE * SIZE];
        line(out, 3, 3, 9, 9, IconPaletteData.color("object.ItemObjects.drawTagItem.tagPaper"));
        fillPoly(out, new int[] {7, 8, 14, 8, 14, 14, 8, 14}, IconPaletteData.color("shared.drawpaperitemRed3"));
        fillRect(out, 9, 10, 13, 11, IconPaletteData.color("object.ItemObjects.drawTagItem.tagString"));
        fillCircle(out, 9, 10, 1, IconPaletteData.color("shared.emptyContainer"));
        return out;
    }

    public static int[] drawLeadItem(String path, int[] raw) {
        int[] out = new int[SIZE * SIZE];
        int rope = IconPaletteData.color("shared.hideBrown");
        line(out, 2, 12, 6, 5, rope);
        line(out, 6, 5, 10, 12, rope);
        line(out, 10, 12, 14, 6, rope);
        line(out, 4, 13, 8, 7, darken(rope, 0.35f));
        line(out, 8, 7, 12, 13, darken(rope, 0.35f));
        fillCircle(out, 2, 12, 2, IconPaletteData.color("shared.stoneGrey"));
        fillCircle(out, 14, 6, 2, IconPaletteData.color("shared.stoneGrey"));
        return out;
    }

    public static int[] drawSaddleItem(String path, int[] raw) {
        int[] out = new int[SIZE * SIZE];
        int leather = IconPaletteData.color("object.ItemObjects.drawSaddleItem.leather");
        fillPoly(out, new int[] {2, 6, 6, 3, 11, 4, 14, 8, 12, 12, 7, 10, 4, 12}, leather);
        fillPoly(out, new int[] {4, 6, 7, 4, 10, 5, 12, 8, 10, 10, 7, 8, 5, 9}, lighten(leather, 0.28f));
        fillRect(out, 8, 3, 10, 7, IconPaletteData.color("shared.brass"));
        line(out, 3, 9, 5, 12, darken(leather, 0.35f));
        line(out, 11, 10, 13, 8, darken(leather, 0.35f));
        return out;
    }


    public static int[] drawCushionItem(String path) {
        int[] out = new int[SIZE * SIZE];
        int color = colorForName(path);
        if (color < 0) color = IconPaletteData.color("shared.drawpaperitemMap");
        int light = lighten(color, 0.32f);
        int dark = darken(color, 0.35f);
        fillPoly(out, new int[] {3, 6, 8, 4, 13, 6, 13, 11, 8, 13, 3, 11}, color);
        fillPoly(out, new int[] {4, 6, 8, 5, 12, 6, 12, 10, 8, 12, 4, 10}, lighten(color, 0.14f));
        strokeRect(out, 3, 6, 13, 11, dark);
        line(out, 5, 6, 11, 11, dark);
        line(out, 11, 6, 5, 11, dark);
        set(out, 8, 8, IconPaletteData.color("shared.warmGold"));
        set(out, 4, 7, IconPaletteData.color("shared.white"));
        set(out, 12, 10, dark);
        return out;
    }

    public static int[] drawHarnessItem(String path) {
        int[] out = new int[SIZE * SIZE];
        int color = colorForName(path);
        if (color < 0) color = IconPaletteData.color("shared.jukeboxWood");
        int light = lighten(color, 0.3f);
        int dark = darken(color, 0.35f);
        fillEllipse(out, 8, 8, 6, 4, color);
        fillEllipse(out, 8, 8, 4, 2, IconPaletteData.color("shared.charcoal"));
        strokeRect(out, 2, 4, 14, 12, dark);
        line(out, 3, 5, 13, 5, light);
        fillRect(out, 6, 1, 10, 4, color);
        fillRect(out, 7, 2, 9, 3, IconPaletteData.color("shared.gold"));
        line(out, 8, 4, 8, 13, dark);
        fillRect(out, 7, 8, 9, 11, IconPaletteData.color("shared.gold"));
        set(out, 3, 6, IconPaletteData.color("shared.white"));
        return out;
    }

    public static int[] drawBundleItem(String path) {
        int[] out = new int[SIZE * SIZE];
        int color = colorForName(path);
        if (color < 0) color = IconPaletteData.color("shared.hideBrown");
        int light = lighten(color, 0.28f);
        int dark = darken(color, 0.36f);
        fillPoly(out, new int[] {4, 6, 12, 6, 14, 11, 12, 14, 4, 14, 2, 11}, color);
        fillEllipse(out, 8, 8, 5, 3, lighten(color, 0.14f));
        line(out, 3, 7, 13, 7, dark);
        fillPoly(out, new int[] {5, 5, 8, 3, 11, 5, 9, 7, 7, 7}, color);
        line(out, 7, 5, 5, 2, IconPaletteData.color("shared.drawbundleitemColor1"));
        line(out, 9, 5, 11, 2, IconPaletteData.color("shared.drawbundleitemColor1"));
        fillRect(out, 7, 7, 9, 9, IconPaletteData.color("shared.brass"));
        line(out, 4, 9, 4, 12, light);
        set(out, 5, 10, IconPaletteData.color("shared.white"));
        return out;
    }

    public static int[] drawSherdItem(String path) {
        int[] out = new int[SIZE * SIZE];
        int hash = path.hashCode();
        int clay = ((hash & 1) == 0) ? IconPaletteData.color("shared.drawfooditemMeatCooked2") : IconPaletteData.color("object.ItemObjects.drawSherdItem.clay");
        int light = lighten(clay, 0.28f);
        int dark = darken(clay, 0.35f);
        int accent = hsl(Math.floorMod(hash * 0x9E3779B9 + 73, 360) / 360.0f, 0.66f, 0.54f);
        fillPoly(out, new int[] {4, 2, 12, 3, 14, 8, 11, 14, 5, 13, 2, 9}, clay);
        fillPoly(out, new int[] {5, 3, 11, 4, 12, 7, 7, 6}, light);
        line(out, 4, 10, 10, 11, dark);
        line(out, 9, 5, 11, 9, dark);
        int motif = Math.floorMod(hash >>> 3, 7);
        for (int dot = 0; dot < 3; dot++) {
            int dx = 4 + Math.floorMod(hash >>> (dot * 4 + 5), 8);
            int dy = 4 + Math.floorMod(hash >>> (dot * 4 + 8), 8);
            set(out, dx, dy, accent);
        }
        if (motif == 0) {
            fillCircle(out, 8, 8, 2, accent);
            set(out, 8, 8, IconPaletteData.color("shared.discHole"));
        } else if (motif == 1) {
            fillRect(out, 6, 6, 10, 8, accent);
            fillRect(out, 7, 8, 9, 10, accent);
        } else if (motif == 2) {
            line(out, 5, 9, 11, 5, accent);
            line(out, 5, 10, 11, 6, accent);
        } else if (motif == 3) {
            fillCircle(out, 7, 7, 2, accent);
            fillCircle(out, 10, 9, 2, accent);
        } else if (motif == 4) {
            fillPoly(out, new int[] {5, 9, 8, 4, 11, 9}, accent);
        } else if (motif == 5) {
            fillRect(out, 5, 5, 11, 7, accent);
            line(out, 8, 7, 8, 11, accent);
        } else {
            fillRect(out, 6, 9, 10, 11, accent);
            set(out, 8, 6, accent);
        }
        set(out, 6, 4, IconPaletteData.color("shared.white"));
        return out;
    }

    public static int[] drawGoatHornItem(String path) {
        int[] out = new int[SIZE * SIZE];
        int horn = IconPaletteData.color("object.ItemObjects.drawGoatHornItem.horn");
        int light = lighten(horn, 0.3f);
        int dark = darken(horn, 0.35f);
        fillPoly(out, new int[] {2, 11, 4, 6, 8, 3, 13, 2, 14, 5, 10, 7, 8, 10, 5, 14}, horn);
        fillPoly(out, new int[] {3, 11, 5, 7, 9, 4, 12, 3, 10, 6, 7, 9, 5, 13}, light);
        for (int i = 0; i < 4; i++) {
            line(out, 5 + i * 2, 11 - i * 2, 7 + i * 2, 12 - i * 2, dark);
        }
        fillCircle(out, 13, 3, 1, IconPaletteData.color("shared.brass"));
        set(out, 4, 9, IconPaletteData.color("shared.white"));
        return out;
    }

    public static int[] drawArmorStandItem(String path) {
        int[] out = new int[SIZE * SIZE];
        int wood = IconPaletteData.color("shared.drawsignWood");
        int light = lighten(wood, 0.3f);
        int dark = darken(wood, 0.38f);
        fillRect(out, 7, 3, 9, 14, wood);
        fillRect(out, 4, 5, 12, 7, wood);
        line(out, 5, 5, 11, 5, light);
        fillRect(out, 3, 13, 13, 15, dark);
        fillRect(out, 6, 1, 10, 4, lighten(wood, 0.18f));
        line(out, 7, 2, 9, 2, IconPaletteData.color("object.ItemObjects.drawArmorStandItem.armorStandWood"));
        line(out, 8, 3, 8, 13, light);
        set(out, 4, 6, IconPaletteData.color("shared.gold"));
        set(out, 12, 6, IconPaletteData.color("shared.gold"));
        return out;
    }


    public static int[] drawKeyItem(String path) {
        int[] out = new int[SIZE * SIZE];
        boolean ominous = path.contains("ominous");
        int metal = ominous ? IconPaletteData.color("shared.drawrespawnanchorColor1") : IconPaletteData.color("shared.brass");
        int light = lighten(metal, 0.38f);
        int dark = darken(metal, 0.38f);
        fillCircle(out, 5, 5, 3, metal);
        fillCircle(out, 5, 5, 1, IconPaletteData.color("shared.charcoal"));
        line(out, 7, 7, 13, 13, metal);
        line(out, 8, 7, 13, 12, light);
        fillRect(out, 10, 11, 12, 13, metal);
        fillRect(out, 12, 9, 14, 11, metal);
        set(out, 4, 4, IconPaletteData.color("shared.white"));
        if (ominous) {
            set(out, 11, 12, IconPaletteData.color("shared.limeGlow"));
            set(out, 4, 5, IconPaletteData.color("shared.limeGlow"));
        }
        return out;
    }

    public static int[] drawFallbackItem(String path, int[] raw) {
        int[] out = new int[SIZE * SIZE];
        int base = raw != null ? average(raw, hashColor(path)) : hashColor(path);
        // 如果图集具有有意义的非默认轮廓，请将其用作基础。
        if (raw != null && alphaCoverage(raw) < 0.82f && alphaCoverage(raw) > 0.18f && variance(raw) > 120) {
            System.arraycopy(raw, 0, out, 0, out.length);
            return out;
        }
        // 否则绘制一个带框的多面体，不绘制扁平斑点。
        int light = lighten(base, 0.38f);
        int dark = darken(base, 0.38f);
        fillPoly(out, new int[] {8, 1, 13, 5, 13, 10, 8, 15, 3, 10, 3, 5}, base);
        fillPoly(out, new int[] {8, 2, 11, 6, 8, 9, 5, 6}, light);
        fillPoly(out, new int[] {8, 9, 12, 6, 12, 10, 8, 13}, dark);
        line(out, 8, 2, 8, 14, lighten(base, 0.55f));
        set(out, 7, 4, IconPaletteData.color("shared.white"));
        return out;
    }


}
