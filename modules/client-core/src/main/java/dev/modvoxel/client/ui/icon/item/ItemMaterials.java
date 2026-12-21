package dev.modvoxel.client.ui.icon.item;

import dev.modvoxel.client.ui.icon.IconPaletteData;

import static dev.modvoxel.client.ui.icon.IconPixelOps.*;

/** 锭、金块、原矿石、宝石、粉末和染料。 */
public final class ItemMaterials {
    private ItemMaterials() {
    }

    public static int[] drawIngotItem(String path, int[] raw) {
        int[] out = new int[SIZE * SIZE];
        int metal;
        if (path.contains("clay_ball")) {
            metal = IconPaletteData.color("shared.drawingotitemClayBall");
            fillCircle(out, 8, 9, 5, metal);
            fillCircle(out, 6, 7, 2, lighten(metal, 0.35f));
            set(out, 10, 11, darken(metal, 0.3f));
            return out;
        }
        metal = toolMaterial(path, raw);
        int materialOverride = ingotMaterialOverride(path);
        if (materialOverride >= 0) {
            metal = materialOverride;
        }
        int light = lighten(metal, 0.42f);
        int dark = darken(metal, 0.38f);
        fillPoly(out, new int[] {2, 8, 10, 4, 14, 7, 6, 12}, light);
        fillPoly(out, new int[] {2, 8, 6, 12, 6, 14, 2, 10}, dark);
        fillPoly(out, new int[] {6, 12, 14, 7, 14, 9, 6, 14}, metal);
        line(out, 4, 8, 10, 5, IconPaletteData.color("shared.white"));
        line(out, 7, 12, 13, 8, dark);
        set(out, 3, 9, IconPaletteData.color("shared.white"));
        return out;
    }

    public static int[] drawNuggetItem(String path, int[] raw) {
        int[] out = new int[SIZE * SIZE];
        int metal = toolMaterial(path, raw);
        int light = lighten(metal, 0.42f);
        int dark = darken(metal, 0.38f);
        fillPoly(out, new int[] {4, 8, 6, 5, 11, 4, 13, 8, 11, 12, 6, 12}, metal);
        fillPoly(out, new int[] {5, 8, 7, 5, 10, 5, 8, 8}, light);
        fillPoly(out, new int[] {9, 8, 12, 8, 11, 11, 7, 11}, dark);
        set(out, 7, 6, IconPaletteData.color("shared.white"));
        return out;
    }

    public static int[] drawRawOreItem(String path, int[] raw) {
        int[] out = new int[SIZE * SIZE];
        int color = rawOreColor(path);
        int light = lighten(color, 0.36f);
        int dark = darken(color, 0.4f);
        fillPoly(out, new int[] {3, 7, 6, 3, 11, 2, 14, 6, 13, 11, 9, 14, 4, 12}, color);
        fillPoly(out, new int[] {4, 7, 7, 4, 10, 4, 8, 7}, light);
        fillPoly(out, new int[] {9, 8, 13, 7, 12, 10, 8, 13}, dark);
        fillCircle(out, 6, 9, 2, lighten(color, 0.5f));
        set(out, 10, 6, IconPaletteData.color("shared.white"));
        set(out, 5, 11, darken(color, 0.25f));
        return out;
    }

    public static int[] drawGemItem(String path, int[] raw) {
        int[] out = new int[SIZE * SIZE];
        int color;
        if (path.contains("diamond")) {
            color = IconPaletteData.color("shared.drawgemitemDiamond");
            fillPoly(out, new int[] {8, 1, 13, 5, 12, 13, 8, 15, 4, 13, 3, 5}, color);
            fillPoly(out, new int[] {8, 2, 11, 6, 8, 9, 5, 6}, lighten(color, 0.48f));
            fillPoly(out, new int[] {5, 7, 8, 10, 8, 14, 5, 12}, darken(color, 0.35f));
            line(out, 4, 6, 8, 9, IconPaletteData.color("shared.white"));
            line(out, 8, 9, 12, 6, darken(color, 0.3f));
            set(out, 7, 3, IconPaletteData.color("shared.white"));
            return out;
        }
        if (path.contains("emerald")) {
            color = IconPaletteData.color("shared.drawgemitemEmerald");
            fillPoly(out, new int[] {5, 2, 11, 2, 14, 6, 13, 12, 9, 15, 4, 13, 2, 7}, color);
            fillPoly(out, new int[] {6, 3, 10, 3, 11, 7, 8, 10, 5, 7}, lighten(color, 0.4f));
            fillPoly(out, new int[] {8, 10, 12, 8, 12, 11, 9, 13}, darken(color, 0.35f));
            set(out, 7, 4, IconPaletteData.color("shared.white"));
            return out;
        }
        if (path.contains("lapis_")) {
            color = IconPaletteData.color("shared.drawgemitemLapis");
            if (path.contains("lazuli")) {
                fillPoly(out, new int[] {8, 2, 12, 5, 13, 10, 9, 14, 4, 12, 3, 7}, color);
                fillPoly(out, new int[] {8, 3, 10, 6, 8, 9, 6, 6}, lighten(color, 0.45f));
                line(out, 5, 10, 10, 11, darken(color, 0.3f));
                set(out, 8, 3, IconPaletteData.color("shared.white"));
                set(out, 11, 8, IconPaletteData.color("item.ItemMaterials.drawGemItem.lazuli"));
            } else {
                fillPoly(out, new int[] {4, 6, 8, 3, 12, 5, 13, 10, 9, 14, 4, 12}, color);
                fillPoly(out, new int[] {6, 6, 8, 4, 10, 6, 8, 9}, lighten(color, 0.45f));
                set(out, 7, 5, IconPaletteData.color("shared.white"));
            }
            return out;
        }
        if (path.contains("prismarine_crystals") || path.contains("prismarine_crystal")) {
            color = IconPaletteData.color("shared.drawgemitemPrismarineCrystal");
            fillPoly(out, new int[] {8, 1, 10, 5, 8, 8, 6, 5}, color);
            fillPoly(out, new int[] {4, 6, 7, 5, 7, 11, 5, 10}, darken(color, 0.15f));
            fillPoly(out, new int[] {12, 6, 9, 5, 9, 11, 11, 10}, lighten(color, 0.2f));
            line(out, 8, 2, 8, 7, lighten(color, 0.6f));
            line(out, 5, 7, 6, 9, lighten(color, 0.5f));
            line(out, 11, 7, 10, 9, lighten(color, 0.5f));
            set(out, 8, 3, IconPaletteData.color("shared.white"));
            set(out, 7, 14, IconPaletteData.color("item.ItemMaterials.drawGemItem.prismarineCrystal"));
            return out;
        }
        if (path.contains("prismarine")) {
            color = IconPaletteData.color("shared.drawgemitemPrismarineCrystal");
            fillPoly(out, new int[] {5, 2, 10, 4, 14, 9, 11, 14, 6, 13, 2, 8}, color);
            fillPoly(out, new int[] {6, 4, 9, 5, 11, 8, 8, 7}, lighten(color, 0.45f));
            line(out, 6, 10, 12, 8, darken(color, 0.3f));
            set(out, 7, 5, IconPaletteData.color("shared.white"));
            return out;
        }
        if (path.contains("amethyst") || path.contains("crystal") || path.contains("shard")) {
            color = path.contains("amethyst") ? IconPaletteData.color("shared.amethyst") : path.contains("ice") ? IconPaletteData.color("shared.drawgemitemIce")
                    : path.contains("quartz") ? IconPaletteData.color("shared.drawgemitemQuartz") : path.contains("echo") ? IconPaletteData.color("item.ItemMaterials.drawGemItem.echo") : IconPaletteData.color("shared.drawgemitemEcho");
            fillPoly(out, new int[] {8, 1, 12, 5, 11, 12, 8, 15, 5, 12, 4, 5}, color);
            fillPoly(out, new int[] {8, 2, 10, 6, 8, 10, 6, 6}, lighten(color, 0.45f));
            line(out, 8, 2, 8, 14, lighten(color, 0.65f));
            line(out, 5, 7, 8, 10, darken(color, 0.3f));
            set(out, 7, 3, IconPaletteData.color("shared.white"));
            return out;
        }
        if (path.contains("ender_eye") || path.contains("eye")) {
            color = IconPaletteData.color("item.ItemMaterials.drawGemItem.eye");
            fillCircle(out, 8, 8, 6, IconPaletteData.color("item.ItemMaterials.drawGemItem.eye2"));
            fillCircle(out, 8, 8, 4, color);
            fillCircle(out, 8, 8, 2, IconPaletteData.color("item.ItemMaterials.drawGemItem.eye3"));
            fillRect(out, 7, 7, 9, 9, IconPaletteData.color("item.ItemMaterials.drawGemItem.eye4"));
            set(out, 6, 5, IconPaletteData.color("shared.white"));
            set(out, 10, 10, IconPaletteData.color("item.ItemMaterials.drawGemItem.eye5"));
            return out;
        }
        if (path.contains("pearl")) {
            color = path.contains("ender") ? IconPaletteData.color("item.ItemMaterials.drawGemItem.ender") : IconPaletteData.color("item.ItemMaterials.drawGemItem.ender2");
            fillCircle(out, 8, 8, 5, color);
            fillCircle(out, 6, 6, 2, lighten(color, 0.45f));
            line(out, 5, 11, 10, 6, darken(color, 0.3f));
            set(out, 6, 5, IconPaletteData.color("shared.white"));
            return out;
        }
        if (path.contains("star")) {
            color = IconPaletteData.color("item.ItemMaterials.drawGemItem.star");
            fillPoly(out, new int[] {8, 1, 9, 6, 14, 6, 10, 9, 12, 14, 8, 11, 4, 14, 6, 9, 2, 6, 7, 6}, color);
            line(out, 8, 3, 8, 10, IconPaletteData.color("shared.white"));
            line(out, 5, 7, 9, 8, IconPaletteData.color("shared.white"));
            set(out, 8, 1, IconPaletteData.color("shared.white"));
            set(out, 12, 14, IconPaletteData.color("item.ItemMaterials.drawGemItem.star2"));
            return out;
        }
        if (path.contains("heart_of_the_sea")) {
            color = IconPaletteData.color("item.ItemMaterials.drawGemItem.heartOfTheSea");
            fillCircle(out, 6, 7, 3, color);
            fillCircle(out, 10, 7, 3, color);
            fillPoly(out, new int[] {3, 8, 8, 14, 13, 8, 10, 11, 8, 9, 6, 11}, color);
            fillCircle(out, 6, 6, 1, lighten(color, 0.5f));
            set(out, 6, 6, IconPaletteData.color("shared.white"));
            return out;
        }
        if (path.contains("coal") || path.contains("charcoal")) {
            color = path.contains("charcoal") ? IconPaletteData.color("item.ItemMaterials.drawGemItem.charcoal") : IconPaletteData.color("shared.drawgemitemCharcoal");
            fillPoly(out, new int[] {3, 8, 6, 4, 10, 3, 14, 7, 13, 12, 8, 14, 4, 12}, color);
            fillPoly(out, new int[] {5, 7, 8, 5, 10, 7, 7, 9}, lighten(color, 0.35f));
            set(out, 6, 6, IconPaletteData.color("item.ItemMaterials.drawGemItem.charcoal2"));
            set(out, 11, 10, IconPaletteData.color("item.ItemMaterials.drawGemItem.charcoal3"));
            return out;
        }
        if (path.contains("flint")) {
            fillPoly(out, new int[] {4, 8, 7, 3, 12, 2, 14, 8, 10, 13, 5, 12}, IconPaletteData.color("shared.slateMetal"));
            fillPoly(out, new int[] {6, 7, 8, 4, 11, 4, 9, 8}, IconPaletteData.color("shared.stoneGrey"));
            set(out, 8, 5, IconPaletteData.color("shared.silverSteel"));
            return out;
        }
        color = path.contains("quartz") ? IconPaletteData.color("shared.drawgemitemQuartz") : path.contains("redstone") ? IconPaletteData.color("shared.crimson")
                : path.contains("sulfur") ? IconPaletteData.color("shared.drawgemitemSulfur") : IconPaletteData.color("shared.drawgemitemEcho");
        fillPoly(out, new int[] {8, 2, 12, 6, 11, 13, 5, 13, 3, 6}, color);
        fillPoly(out, new int[] {8, 3, 10, 7, 8, 10, 6, 7}, lighten(color, 0.45f));
        set(out, 7, 4, IconPaletteData.color("shared.white"));
        return out;
    }

    public static int[] drawDustItem(String path, int[] raw) {
        int[] out = new int[SIZE * SIZE];
        if (path.contains("dye")) return drawDyeItem(path, raw);
        int color = dustColor(path, raw);
        int light = lighten(color, 0.35f);
        int dark = darken(color, 0.35f);
        for (int x = 2; x <= 13; x++) {
            int h = 3 + (int) Math.round(4.0 * Math.sin((x - 1) / 12.0 * Math.PI));
            for (int y = 14 - h; y <= 14; y++) {
                int jitter = ((x * 7 + y * 11) % 5);
                set(out, x, y, jitter == 0 ? light : jitter == 4 ? dark : color);
            }
        }
        fillRect(out, 3, 13, 14, 15, darken(color, 0.25f));
        set(out, 5, 8, lighten(color, 0.55f));
        set(out, 10, 7, lighten(color, 0.55f));
        set(out, 8, 10, IconPaletteData.color("shared.white"));
        return out;
    }


    public static int[] drawDyeItem(String path, int[] raw) {
        int[] out = new int[SIZE * SIZE];
        int color = colorForName(path);
        if (color < 0) color = IconPaletteData.color("shared.drawdyeitemColor1");
        int light = lighten(color, 0.35f);
        int dark = darken(color, 0.38f);
        fillPoly(out, new int[] {4, 5, 12, 5, 13, 10, 11, 14, 5, 14, 3, 10}, color);
        fillRect(out, 5, 4, 11, 6, light);
        fillRect(out, 6, 3, 10, 4, darken(color, 0.25f));
        line(out, 4, 6, 3, 10, light);
        line(out, 12, 6, 13, 10, dark);
        fillRect(out, 6, 7, 10, 8, lighten(color, 0.55f));
        set(out, 11, 12, dark);
        set(out, 4, 13, light);
        return out;
    }


}
