package dev.modvoxel.client.ui.icon.item;

import dev.modvoxel.client.ui.icon.IconPaletteData;

import static dev.modvoxel.client.ui.icon.IconPixelOps.*;

/** 工具、武器、盔甲和手持实用工具物品精灵。 */
public final class ItemTools {
    private ItemTools() {
    }

    public static int[] drawToolItem(String path, int[] raw) {
        int[] out = new int[SIZE * SIZE];
        int metal = toolMaterial(path, raw);
        int light = lighten(metal, 0.42f);
        int dark = darken(metal, 0.38f);
        int handle = IconPaletteData.color("shared.darkWood");
        int handleLight = IconPaletteData.color("shared.hideBrown");
        int handleDark = IconPaletteData.color("shared.drawbowlitemBowl");
        if (path.contains("sword")) {
            // 刀刃
            line(out, 7, 8, 14, 1, light);
            line(out, 8, 9, 14, 3, metal);
            line(out, 7, 9, 13, 3, dark);
            line(out, 6, 10, 12, 4, light);
            line(out, 9, 10, 14, 5, metal);
            // 防护和抓地力
            line(out, 4, 8, 9, 13, darken(metal, 0.2f));
            line(out, 4, 9, 8, 13, metal);
            line(out, 2, 12, 6, 14, handle);
            line(out, 2, 13, 5, 15, handleDark);
            line(out, 2, 12, 5, 13, handleLight);
            set(out, 2, 14, IconPaletteData.color("shared.brass"));
        } else if (path.contains("trident") || path.contains("spear")) {
            line(out, 2, 14, 11, 5, handle);
            line(out, 3, 14, 11, 7, handleDark);
            line(out, 8, 8, 14, 2, light);
            line(out, 9, 9, 13, 4, metal);
            line(out, 11, 4, 14, 1, IconPaletteData.color("shared.white"));
            line(out, 9, 6, 12, 3, IconPaletteData.color("shared.white"));
            line(out, 10, 8, 14, 4, metal);
            set(out, 12, 2, IconPaletteData.color("shared.white"));
        } else if (path.contains("dagger")) {
            line(out, 6, 9, 13, 2, light);
            line(out, 7, 10, 14, 4, metal);
            line(out, 5, 10, 9, 14, darken(metal, 0.2f));
            line(out, 2, 12, 6, 15, handle);
            line(out, 2, 13, 5, 15, handleDark);
            set(out, 13, 2, IconPaletteData.color("shared.white"));
        } else if (path.contains("scythe")) {
            line(out, 2, 14, 10, 6, handle);
            line(out, 3, 14, 10, 8, handleDark);
            fillPoly(out, new int[] {9, 5, 14, 1, 15, 5, 12, 4, 9, 8}, metal);
            line(out, 10, 5, 14, 2, light);
            line(out, 10, 7, 13, 4, dark);
            set(out, 13, 2, IconPaletteData.color("shared.white"));
        } else if (path.contains("pickaxe") || path.contains("mattock")) {
            // 镐：斜柄和月牙头。
            line(out, 2, 13, 11, 4, handle);
            line(out, 3, 14, 11, 6, handleDark);
            line(out, 3, 13, 11, 5, handleLight);
            fillPoly(out, new int[] {6, 2, 10, 1, 14, 3, 15, 7, 13, 8, 11, 5, 8, 5, 6, 6}, metal);
            line(out, 7, 2, 10, 2, light);
            line(out, 11, 2, 14, 4, light);
            line(out, 14, 4, 15, 7, IconPaletteData.color("shared.white"));
            line(out, 7, 5, 11, 5, dark);
        } else if (path.contains("axe")) {
            line(out, 2, 13, 10, 5, handle);
            line(out, 3, 14, 10, 7, handleDark);
            line(out, 3, 13, 10, 6, handleLight);
            fillPoly(out, new int[] {8, 2, 13, 3, 15, 7, 14, 10, 10, 9, 8, 6}, metal);
            fillPoly(out, new int[] {9, 3, 13, 4, 14, 7, 13, 8, 10, 7}, light);
            line(out, 14, 4, 15, 8, IconPaletteData.color("shared.white"));
            line(out, 10, 9, 12, 8, dark);
        } else if (path.contains("shovel")) {
            line(out, 2, 13, 10, 5, handle);
            line(out, 3, 14, 10, 7, handleDark);
            line(out, 3, 13, 10, 6, handleLight);
            fillPoly(out, new int[] {9, 2, 13, 1, 15, 4, 13, 8, 10, 8, 8, 5}, metal);
            fillPoly(out, new int[] {10, 3, 12, 2, 14, 4, 12, 7, 10, 7}, light);
            line(out, 13, 2, 15, 5, IconPaletteData.color("shared.white"));
        } else if (path.contains("hoe")) {
            line(out, 2, 13, 10, 5, handle);
            line(out, 3, 14, 10, 7, handleDark);
            line(out, 3, 13, 10, 6, handleLight);
            fillPoly(out, new int[] {8, 2, 14, 2, 14, 4, 11, 4, 10, 7, 8, 7}, metal);
            line(out, 8, 2, 13, 2, light);
            line(out, 8, 3, 12, 3, IconPaletteData.color("shared.white"));
            line(out, 9, 4, 10, 7, dark);
        } else if (path.contains("shears") || path.contains("scissor")) {
            line(out, 3, 13, 11, 3, metal);
            line(out, 3, 3, 11, 13, metal);
            line(out, 4, 13, 11, 4, light);
            line(out, 4, 4, 10, 12, dark);
            line(out, 2, 14, 5, 11, IconPaletteData.color("shared.crimson"));
            line(out, 2, 12, 5, 14, IconPaletteData.color("shared.crimson"));
            set(out, 11, 2, IconPaletteData.color("shared.white"));
            set(out, 11, 14, IconPaletteData.color("shared.white"));
        } else if (path.contains("mace") || path.contains("hammer") || path.contains("wrench")) {
            line(out, 2, 13, 9, 6, handle);
            line(out, 3, 14, 9, 8, handleDark);
            fillCircle(out, 11, 5, 4, metal);
            fillCircle(out, 10, 4, 2, light);
            fillRect(out, 7, 1, 9, 3, dark);
            fillRect(out, 14, 6, 16, 8, dark);
            fillRect(out, 10, 9, 12, 11, dark);
            set(out, 11, 4, IconPaletteData.color("shared.white"));
        } else {
            // 通用工具/锤子备用：斜手柄和重头。
            line(out, 2, 13, 9, 6, handle);
            line(out, 3, 14, 9, 8, handleDark);
            fillPoly(out, new int[] {8, 2, 13, 3, 14, 7, 12, 9, 9, 8, 8, 5}, metal);
            line(out, 9, 3, 13, 5, light);
            line(out, 12, 7, 14, 7, IconPaletteData.color("shared.white"));
        }
        return out;
    }

    public static int[] drawArmorItem(String path, int[] raw) {
        int[] out = new int[SIZE * SIZE];
        int metal = toolMaterial(path, raw);
        int light = lighten(metal, 0.38f);
        int dark = darken(metal, 0.38f);
        boolean chain = path.contains("chainmail");
        if (path.contains("horse_armor")) {
            fillPoly(out, new int[] {5, 2, 7, 1, 8, 3, 10, 1, 12, 3, 14, 8, 12, 13, 8, 15, 4, 13, 2, 8}, metal);
            fillPoly(out, new int[] {5, 3, 8, 2, 11, 4, 12, 8, 9, 10, 6, 9, 4, 6}, light);
            line(out, 8, 3, 8, 14, dark);
            fillRect(out, 5, 7, 7, 8, IconPaletteData.color("shared.charcoal"));
            fillRect(out, 9, 7, 11, 8, IconPaletteData.color("shared.charcoal"));
            line(out, 4, 12, 12, 12, dark);
            set(out, 7, 5, IconPaletteData.color("shared.charcoal"));
            set(out, 6, 4, IconPaletteData.color("shared.white"));
            return out;
        }
        if (path.contains("nautilus_armor")) {
            fillEllipse(out, 8, 7, 6, 5, metal);
            fillEllipse(out, 8, 7, 4, 3, light);
            strokeRect(out, 4, 3, 12, 11, dark);
            fillPoly(out, new int[] {6, 8, 8, 5, 11, 6, 11, 10, 8, 12, 6, 11}, dark);
            fillCircle(out, 8, 8, 2, metal);
            fillCircle(out, 8, 8, 1, IconPaletteData.color("shared.charcoal"));
            fillRect(out, 7, 11, 9, 14, dark);
            set(out, 6, 5, IconPaletteData.color("shared.white"));
            set(out, 10, 10, lighten(metal, 0.5f));
            return out;
        }
        if (path.contains("wolf_armor")) {
            fillPoly(out, new int[] {4, 4, 7, 3, 9, 2, 11, 3, 13, 5, 12, 11, 8, 14, 4, 11}, metal);
            fillPoly(out, new int[] {5, 5, 8, 4, 11, 5, 10, 9, 8, 11, 6, 10}, light);
            fillRect(out, 3, 5, 6, 8, dark);
            fillRect(out, 10, 5, 13, 8, dark);
            fillRect(out, 4, 11, 6, 13, dark);
            fillRect(out, 10, 11, 12, 13, dark);
            line(out, 8, 4, 8, 12, dark);
            set(out, 7, 6, IconPaletteData.color("shared.white"));
            set(out, 9, 6, IconPaletteData.color("shared.charcoal"));
            return out;
        }
        if (path.contains("helmet") || path.contains("cap")) {
            fillPoly(out, new int[] {4, 9, 4, 4, 6, 2, 10, 2, 12, 4, 12, 9, 10, 11, 6, 11}, metal);
            fillRect(out, 4, 8, 12, 11, metal);
            fillPoly(out, new int[] {6, 5, 8, 3, 10, 5, 10, 9, 6, 9}, dark);
            fillPoly(out, new int[] {5, 5, 7, 3, 8, 3, 6, 6}, light);
            fillRect(out, 6, 8, 10, 9, IconPaletteData.color("shared.charcoal"));
            fillRect(out, 5, 10, 11, 11, dark);
            set(out, 6, 4, IconPaletteData.color("shared.white"));
        } else if (path.contains("chestplate") || path.contains("tunic")) {
            fillPoly(out, new int[] {5, 3, 7, 2, 9, 2, 11, 3, 14, 5, 13, 8, 11, 7, 11, 14, 5, 14, 5, 7, 3, 8, 2, 5}, metal);
            fillPoly(out, new int[] {5, 4, 7, 3, 9, 3, 9, 8, 5, 8}, light);
            fillPoly(out, new int[] {9, 3, 11, 4, 13, 5, 12, 7, 9, 7}, dark);
            line(out, 6, 9, 6, 13, dark);
            line(out, 10, 9, 10, 13, light);
            line(out, 8, 4, 8, 13, dark);
            fillRect(out, 7, 2, 9, 4, IconPaletteData.color("shared.charcoal"));
            set(out, 6, 5, IconPaletteData.color("shared.white"));
        } else if (path.contains("leggings") || path.contains("pants")) {
            fillRect(out, 4, 2, 12, 6, metal);
            fillRect(out, 4, 6, 7, 14, metal);
            fillRect(out, 9, 6, 12, 14, metal);
            fillRect(out, 7, 6, 9, 12, IconPaletteData.color("shared.charcoal"));
            line(out, 5, 3, 11, 3, light);
            line(out, 5, 7, 5, 13, light);
            line(out, 10, 7, 10, 13, light);
            line(out, 7, 7, 7, 13, dark);
            line(out, 11, 7, 11, 13, dark);
            fillRect(out, 4, 14, 7, 15, dark);
            fillRect(out, 9, 14, 12, 15, dark);
            set(out, 5, 4, IconPaletteData.color("shared.white"));
        } else {
            // 靴子
            fillRect(out, 2, 4, 7, 12, metal);
            fillRect(out, 9, 4, 14, 12, metal);
            fillPoly(out, new int[] {2, 11, 7, 11, 8, 14, 1, 14, 1, 12}, metal);
            fillPoly(out, new int[] {9, 11, 14, 11, 15, 14, 8, 14, 8, 12}, metal);
            line(out, 3, 5, 3, 11, light);
            line(out, 10, 5, 10, 11, light);
            line(out, 4, 12, 6, 12, dark);
            line(out, 11, 12, 13, 12, dark);
            fillRect(out, 1, 14, 8, 15, dark);
            fillRect(out, 8, 14, 15, 15, dark);
            set(out, 4, 6, IconPaletteData.color("shared.white"));
        }
        if (chain) {
            for (int y = 3; y < 14; y += 2) {
                for (int x = 3; x < 13; x += 2) {
                    if ((out[y * SIZE + x] >>> 24) != 0) {
                        set(out, x, y, (x + y) % 4 == 0 ? light : dark);
                    }
                }
            }
        }
        return out;
    }


    public static int[] drawStickItem(String path, int[] raw) {
        int[] out = new int[SIZE * SIZE];
        if (path.contains("wheat")) {
            int stalk = IconPaletteData.color("shared.drawstickitemStalkWheat");
            int grain = IconPaletteData.color("shared.warmGold");
            line(out, 4, 14, 7, 3, stalk);
            line(out, 7, 14, 8, 2, stalk);
            line(out, 11, 14, 9, 4, stalk);
            for (int i = 0; i < 4; i++) {
                int y = 3 + i * 2;
                fillRect(out, 5 + i / 2, y, 8 + i / 2, y + 2, grain);
                fillRect(out, 8 + i / 2, y, 11 + i / 2, y + 2, lighten(grain, 0.22f));
            }
            fillRect(out, 6, 11, 11, 13, IconPaletteData.color("shared.timberBrown"));
            set(out, 7, 4, IconPaletteData.color("shared.white"));
            return out;
        }
        if (path.contains("debug_stick")) {
            int stick = IconPaletteData.color("shared.barrelBrown");
            line(out, 3, 13, 11, 5, stick);
            line(out, 4, 14, 12, 6, darken(stick, 0.3f));
            line(out, 3, 12, 11, 4, lighten(stick, 0.3f));
            fillCircle(out, 12, 4, 2, IconPaletteData.color("shared.crimson"));
            fillCircle(out, 12, 4, 1, IconPaletteData.color("shared.redstoneCore"));
            set(out, 10, 5, IconPaletteData.color("shared.brass"));
            set(out, 11, 3, IconPaletteData.color("shared.limeGlow"));
            set(out, 13, 6, IconPaletteData.color("shared.prismarineCyan"));
            return out;
        }
        if (path.contains("on_a_stick")) {
            boolean fungus = path.contains("fungus");
            int stick = IconPaletteData.color("shared.fishingStick");
            line(out, 2, 14, 10, 6, stick);
            line(out, 3, 14, 10, 7, darken(stick, 0.3f));
            line(out, 2, 13, 10, 5, lighten(stick, 0.3f));
            if (fungus) {
                fillCircle(out, 11, 4, 3, IconPaletteData.color("shared.warpedTeal"));
                fillCircle(out, 10, 3, 1, IconPaletteData.color("shared.mintGlow"));
                set(out, 12, 5, IconPaletteData.color("tool.ItemTools.drawStickItem.fungus"));
            } else {
                fillPoly(out, new int[] {10, 2, 14, 4, 13, 8, 10, 6}, IconPaletteData.color("shared.drawfooditemBodyGolden"));
                line(out, 11, 3, 11, 6, IconPaletteData.color("shared.drawfooditemLightGolden"));
                fillRect(out, 11, 0, 12, 2, IconPaletteData.color("shared.foliageGreen"));
            }
            set(out, 9, 7, IconPaletteData.color("shared.warmGold"));
            return out;
        }
        if (path.contains("arrow")) {
            return drawBowItem("arrow", raw);
        }
        if (path.contains("bone")) {
            line(out, 4, 12, 11, 5, IconPaletteData.color("shared.parchment"));
            line(out, 5, 13, 12, 6, IconPaletteData.color("tool.ItemTools.drawStickItem.bone"));
            fillCircle(out, 4, 12, 2, IconPaletteData.color("shared.parchment"));
            fillCircle(out, 12, 5, 2, IconPaletteData.color("shared.parchment"));
            set(out, 3, 11, IconPaletteData.color("shared.white"));
            return out;
        }
        if (path.contains("blaze")) {
            line(out, 3, 12, 12, 3, IconPaletteData.color("shared.drawstickitemBlaze"));
            line(out, 4, 13, 13, 4, IconPaletteData.color("tool.ItemTools.drawStickItem.blaze"));
            fillCircle(out, 13, 3, 2, IconPaletteData.color("shared.torchGlow"));
            fillCircle(out, 12, 2, 1, IconPaletteData.color("shared.white"));
            set(out, 2, 13, IconPaletteData.color("shared.lavaOrange"));
            return out;
        }
        if (path.contains("end_rod")) {
            line(out, 4, 12, 12, 4, IconPaletteData.color("shared.softWhite"));
            line(out, 5, 13, 13, 5, IconPaletteData.color("tool.ItemTools.drawStickItem.endRod"));
            fillRect(out, 11, 2, 14, 5, IconPaletteData.color("tool.ItemTools.drawStickItem.endRod2"));
            set(out, 13, 3, IconPaletteData.color("shared.white"));
            return out;
        }
        int wood = path.contains("breeze") ? IconPaletteData.color("tool.ItemTools.drawStickItem.woodBreeze") : IconPaletteData.color("shared.fishingStick");
        line(out, 3, 12, 12, 3, wood);
        line(out, 4, 13, 12, 5, darken(wood, 0.35f));
        line(out, 4, 12, 12, 4, lighten(wood, 0.32f));
        set(out, 3, 13, darken(wood, 0.4f));
        set(out, 12, 2, lighten(wood, 0.5f));
        return out;
    }


    public static int[] drawBowItem(String path, int[] raw) {
        int[] out = new int[SIZE * SIZE];
        if (path.contains("crossbow")) {
            int stock = IconPaletteData.color("shared.darkWood");
            int metal = IconPaletteData.color("shared.lightSteel");
            line(out, 3, 13, 11, 6, stock);
            line(out, 4, 14, 12, 7, darken(stock, 0.35f));
            line(out, 2, 4, 11, 11, metal);
            line(out, 13, 3, 5, 12, metal);
            line(out, 2, 4, 3, 2, IconPaletteData.color("shared.silverSteel"));
            line(out, 13, 3, 14, 2, IconPaletteData.color("shared.silverSteel"));
            line(out, 9, 8, 14, 4, IconPaletteData.color("shared.offWhite"));
            set(out, 12, 3, IconPaletteData.color("shared.gold"));
            set(out, 8, 6, IconPaletteData.color("shared.white"));
            return out;
        }
        if (path.contains("arrow")) {
            boolean spectral = path.contains("spectral");
            boolean tipped = path.contains("tipped");
            int shaft = spectral ? IconPaletteData.color("shared.brass") : IconPaletteData.color("shared.hideBrown");
            int head = spectral ? IconPaletteData.color("shared.paleGlow") : tipped ? IconPaletteData.color("shared.amethyst") : IconPaletteData.color("shared.silverSteel");
            line(out, 3, 13, 12, 4, shaft);
            line(out, 4, 13, 12, 5, darken(shaft, 0.35f));
            fillPoly(out, new int[] {10, 2, 14, 1, 13, 5}, head);
            line(out, 3, 13, 2, 11, spectral ? IconPaletteData.color("shared.paleGlow") : IconPaletteData.color("shared.offWhite"));
            line(out, 3, 13, 5, 14, spectral ? IconPaletteData.color("shared.paleGlow") : IconPaletteData.color("shared.offWhite"));
            if (tipped) {
                fillCircle(out, 12, 3, 2, IconPaletteData.color("tool.ItemTools.drawBowItem.tipped"));
                set(out, 12, 3, IconPaletteData.color("tool.ItemTools.drawBowItem.tipped2"));
            } else if (spectral) {
                set(out, 12, 3, IconPaletteData.color("shared.white"));
                set(out, 6, 10, IconPaletteData.color("shared.drawbowitemTipped"));
                set(out, 8, 8, IconPaletteData.color("shared.drawbowitemTipped"));
            } else {
                set(out, 11, 3, IconPaletteData.color("shared.white"));
            }
            return out;
        }
        int wood = IconPaletteData.color("shared.timberBrown");
        int light = IconPaletteData.color("tool.ItemTools.drawBowItem.lightTipped");
        // 弓形弧线从左上角向右弯曲，然后回到左下角。
        for (int y = 2; y <= 14; y++) {
            int x = 4 + (int) Math.round(4.0 * Math.sin((y - 2) / 12.0 * Math.PI));
            set(out, x, y, wood);
            set(out, x - 1, y, light);
            if (y > 3 && y < 13) {
                set(out, x + 1, y, darken(wood, 0.3f));
            }
        }
        line(out, 4, 2, 4, 14, IconPaletteData.color("shared.offWhite"));
        line(out, 3, 8, 11, 8, IconPaletteData.color("shared.hideBrown"));
        fillPoly(out, new int[] {11, 8, 14, 6, 14, 10}, IconPaletteData.color("shared.silverSteel"));
        set(out, 6, 3, IconPaletteData.color("shared.white"));
        return out;
    }

    public static int[] drawShieldItem(String path, int[] raw) {
        int[] out = new int[SIZE * SIZE];
        int wood = path.contains("iron") || path.contains("diamond") || path.contains("netherite")
                ? toolMaterial(path, raw) : IconPaletteData.color("shared.barkBrown");
        int light = lighten(wood, 0.35f);
        int dark = darken(wood, 0.4f);
        fillPoly(out, new int[] {3, 2, 13, 2, 14, 8, 12, 13, 8, 15, 4, 13, 2, 8}, wood);
        fillPoly(out, new int[] {4, 3, 12, 3, 12, 8, 11, 12, 8, 14, 5, 12, 4, 8}, lighten(wood, 0.12f));
        strokeRect(out, 3, 2, 13, 12, dark);
        line(out, 8, 3, 8, 14, dark);
        line(out, 4, 7, 12, 7, dark);
        set(out, 5, 4, IconPaletteData.color("shared.white"));
        return out;
    }


    public static int[] drawFlintSteelItem(String path, int[] raw) {
        int[] out = new int[SIZE * SIZE];
        fillPoly(out, new int[] {2, 9, 5, 4, 10, 3, 12, 7, 9, 12, 4, 13}, IconPaletteData.color("shared.slateMetal"));
        fillPoly(out, new int[] {4, 8, 6, 5, 9, 5, 8, 8}, IconPaletteData.color("shared.stoneGrey"));
        fillPoly(out, new int[] {8, 9, 11, 6, 14, 8, 12, 12, 8, 13}, IconPaletteData.color("shared.lightSteel"));
        line(out, 9, 10, 12, 8, IconPaletteData.color("shared.white"));
        set(out, 6, 6, IconPaletteData.color("shared.silverSteel"));
        return out;
    }

    public static int[] drawShearsItem(String path, int[] raw) {
        int[] out = new int[SIZE * SIZE];
        int metal = IconPaletteData.color("shared.drawshearsitemMetal");
        int light = IconPaletteData.color("tool.ItemTools.drawShearsItem.light");
        int dark = IconPaletteData.color("shared.drawbucketitemDark");
        line(out, 3, 13, 11, 3, metal);
        line(out, 3, 3, 11, 13, metal);
        line(out, 4, 13, 11, 4, light);
        line(out, 4, 4, 10, 12, dark);
        fillCircle(out, 3, 13, 2, IconPaletteData.color("shared.crimson"));
        fillCircle(out, 3, 3, 2, IconPaletteData.color("shared.crimson"));
        set(out, 3, 13, IconPaletteData.color("shared.berryPink"));
        set(out, 3, 3, IconPaletteData.color("shared.berryPink"));
        set(out, 11, 2, IconPaletteData.color("shared.white"));
        set(out, 11, 14, IconPaletteData.color("shared.white"));
        return out;
    }

    public static int[] drawFishingRodItem(String path, int[] raw) {
        int[] out = new int[SIZE * SIZE];
        int rod = IconPaletteData.color("shared.timberBrown");
        line(out, 2, 14, 12, 3, rod);
        line(out, 3, 14, 13, 4, darken(rod, 0.35f));
        line(out, 2, 13, 12, 2, lighten(rod, 0.3f));
        for (int y = 4; y <= 12; y++) {
            int x = 12 - (int) Math.round((y - 3) * 0.15);
            set(out, x, y, IconPaletteData.color("shared.silverSteel"));
        }
        fillCircle(out, 11, 13, 2, IconPaletteData.color("shared.drawfooditemSkinGolden"));
        set(out, 10, 12, IconPaletteData.color("shared.drawfooditemLightGlow"));
        set(out, 12, 14, IconPaletteData.color("shared.drawfooditemDarkGolden"));
        return out;
    }


    public static int[] drawSpyglassItem(String path, int[] raw) {
        int[] out = new int[SIZE * SIZE];
        int brass = IconPaletteData.color("tool.ItemTools.drawSpyglassItem.brass");
        int dark = IconPaletteData.color("tool.ItemTools.drawSpyglassItem.dark");
        line(out, 2, 13, 11, 4, dark);
        line(out, 3, 14, 12, 5, dark);
        line(out, 3, 12, 12, 3, brass);
        line(out, 4, 13, 13, 4, brass);
        fillRect(out, 11, 2, 15, 6, brass);
        fillRect(out, 12, 3, 14, 5, IconPaletteData.color("tool.ItemTools.drawSpyglassItem.spyglassLens"));
        set(out, 12, 3, IconPaletteData.color("shared.white"));
        fillRect(out, 2, 12, 5, 15, brass);
        return out;
    }


}
