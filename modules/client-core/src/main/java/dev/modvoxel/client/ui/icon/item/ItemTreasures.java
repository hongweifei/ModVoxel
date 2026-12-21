package dev.modvoxel.client.ui.icon.item;

import dev.modvoxel.client.ui.icon.IconPaletteData;

import static dev.modvoxel.client.ui.icon.IconPixelOps.*;

/** 雪球、圆盘、碎片、烟花、图腾和鞘翅精灵。 */
public final class ItemTreasures {
    private ItemTreasures() {
    }

    public static int[] drawSnowballItem(String path) {
        int[] out = new int[SIZE * SIZE];
        boolean ice = path.contains("ice");
        int base = ice ? IconPaletteData.color("shared.drawgemitemIce") : IconPaletteData.color("treasure.ItemTreasures.drawSnowballItem.baseIce");
        int light = ice ? IconPaletteData.color("treasure.ItemTreasures.drawSnowballItem.lightIce") : IconPaletteData.color("shared.white");
        int dark = ice ? IconPaletteData.color("treasure.ItemTreasures.drawSnowballItem.darkIce") : IconPaletteData.color("treasure.ItemTreasures.drawSnowballItem.darkIce2");
        fillCircle(out, 8, 8, 6, base);
        fillCircle(out, 6, 6, 2, light);
        fillPoly(out, new int[] {4, 10, 7, 12, 9, 10, 11, 13, 8, 15, 4, 13}, dark);
        line(out, 4, 9, 6, 11, light);
        line(out, 10, 5, 12, 7, dark);
        set(out, 5, 5, IconPaletteData.color("shared.white"));
        set(out, 10, 11, light);
        return out;
    }


    public static int[] drawDiscFragmentItem(String path, int[] raw) {
        int[] out = new int[SIZE * SIZE];
        int disc = IconPaletteData.color("shared.discBody");
        int rim = IconPaletteData.color("shared.drawdiscitemRim");
        int label = discColor(path);
        fillPoly(out, new int[] {3, 8, 6, 3, 11, 2, 14, 5, 10, 8, 6, 11}, rim);
        fillPoly(out, new int[] {4, 8, 6, 4, 10, 3, 12, 5, 9, 7, 6, 10}, disc);
        fillPoly(out, new int[] {6, 7, 9, 5, 10, 6, 7, 9}, label);
        line(out, 4, 9, 11, 3, IconPaletteData.color("shared.discRim"));
        set(out, 6, 4, IconPaletteData.color("shared.white"));
        set(out, 11, 9, IconPaletteData.color("shared.discHole"));
        return out;
    }

    public static int[] drawRabbitFootItem(String path) {
        int[] out = new int[SIZE * SIZE];
        int fur = IconPaletteData.color("treasure.ItemTreasures.drawRabbitFootItem.fur");
        int light = lighten(fur, 0.3f);
        int dark = darken(fur, 0.32f);
        fillEllipse(out, 8, 9, 4, 5, fur);
        fillCircle(out, 8, 5, 3, fur);
        fillCircle(out, 6, 4, 1, light);
        fillCircle(out, 10, 4, 1, light);
        fillCircle(out, 8, 4, 1, light);
        fillEllipse(out, 8, 10, 3, 2, IconPaletteData.color("treasure.ItemTreasures.drawRabbitFootItem.rabbitFootFur"));
        set(out, 8, 10, IconPaletteData.color("treasure.ItemTreasures.drawRabbitFootItem.rabbitFootShade"));
        set(out, 6, 8, IconPaletteData.color("shared.white"));
        line(out, 6, 13, 6, 14, dark);
        line(out, 10, 13, 10, 14, dark);
        return out;
    }

    public static int[] drawFireworkItem(String path, boolean star) {
        int[] out = new int[SIZE * SIZE];
        int color = hashColor(path);
        int light = lighten(color, 0.35f);
        int dark = darken(color, 0.35f);
        if (star) {
            fillPoly(out, new int[] {8, 2, 10, 6, 14, 6, 11, 9, 12, 14, 8, 11, 4, 14, 5, 9, 2, 6, 6, 6}, color);
            fillCircle(out, 8, 8, 2, light);
            set(out, 8, 8, IconPaletteData.color("shared.white"));
            set(out, 5, 6, lighten(color, 0.55f));
        } else {
            fillRect(out, 6, 2, 10, 11, IconPaletteData.color("shared.crimson"));
            fillRect(out, 7, 3, 9, 10, IconPaletteData.color("shared.parchment"));
            fillPoly(out, new int[] {8, 0, 10, 3, 6, 3}, color);
            line(out, 8, 11, 8, 15, IconPaletteData.color("shared.fishingStick"));
            line(out, 5, 12, 4, 15, IconPaletteData.color("shared.brass"));
            line(out, 11, 12, 12, 15, IconPaletteData.color("shared.brass"));
            set(out, 7, 4, IconPaletteData.color("shared.white"));
            set(out, 9, 8, IconPaletteData.color("shared.drawfooditemYellow"));
        }
        return out;
    }

    public static int[] drawTotemItem(String path) {
        int[] out = new int[SIZE * SIZE];
        int gold = IconPaletteData.color("shared.brass");
        int light = lighten(gold, 0.35f);
        int dark = darken(gold, 0.4f);
        fillRect(out, 5, 3, 11, 8, gold);
        fillRect(out, 4, 4, 5, 7, gold);
        fillRect(out, 11, 4, 12, 7, gold);
        fillRect(out, 6, 2, 10, 3, light);
        fillRect(out, 5, 8, 11, 13, gold);
        fillRect(out, 3, 8, 5, 11, gold);
        fillRect(out, 11, 8, 13, 11, gold);
        fillRect(out, 6, 13, 10, 15, dark);
        fillRect(out, 6, 5, 7, 6, IconPaletteData.color("shared.emeraldGlow"));
        fillRect(out, 9, 5, 10, 6, IconPaletteData.color("shared.emeraldGlow"));
        line(out, 7, 9, 9, 9, dark);
        line(out, 8, 9, 8, 12, dark);
        line(out, 6, 3, 10, 3, light);
        set(out, 6, 4, IconPaletteData.color("shared.white"));
        return out;
    }

    public static int[] drawElytraItem(String path) {
        int[] out = new int[SIZE * SIZE];
        int wing = IconPaletteData.color("shared.discRim");
        int light = lighten(wing, 0.32f);
        int dark = darken(wing, 0.35f);
        fillPoly(out, new int[] {7, 3, 3, 5, 1, 10, 3, 14, 7, 12, 8, 7}, wing);
        fillPoly(out, new int[] {9, 3, 13, 5, 15, 10, 13, 14, 9, 12, 8, 7}, wing);
        line(out, 6, 4, 2, 10, light);
        line(out, 10, 4, 14, 10, light);
        line(out, 4, 12, 7, 8, dark);
        line(out, 12, 12, 9, 8, dark);
        fillRect(out, 7, 2, 9, 4, IconPaletteData.color("treasure.ItemTreasures.drawElytraItem.elytraBand"));
        set(out, 6, 5, IconPaletteData.color("shared.white"));
        return out;
    }


}
