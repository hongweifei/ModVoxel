package dev.modvoxel.client.ui.icon.item;

import dev.modvoxel.client.ui.icon.IconPaletteData;

import static dev.modvoxel.client.ui.icon.IconPixelOps.*;

/** 食物、碗、种子、桶、瓶子和蜂窝消耗品。 */
public final class ItemFood {
    private ItemFood() {
    }

    public static int[] drawFoodItem(String path, int[] raw) {
        int[] out = new int[SIZE * SIZE];
        if (path.contains("bread")) {
            int crust = IconPaletteData.color("shared.breadCrust");
            int light = IconPaletteData.color("food.ItemFood.drawFoodItem.lightBread");
            fillEllipse(out, 8, 8, 6, 4, crust);
            line(out, 3, 7, 12, 5, light);
            line(out, 3, 9, 12, 7, light);
            line(out, 4, 11, 12, 9, darken(crust, 0.25f));
            set(out, 5, 6, IconPaletteData.color("shared.drawvinePlant"));
            return out;
        }
        if (path.contains("pie")) {
            int crust = IconPaletteData.color("shared.pieCrust");
            int filling = path.contains("pumpkin") ? IconPaletteData.color("shared.pumpkinOrange") : IconPaletteData.color("shared.drawfooditemFillingPumpkin");
            fillPoly(out, new int[] {2, 10, 8, 3, 14, 10, 11, 13, 5, 13}, crust);
            fillPoly(out, new int[] {4, 10, 8, 5, 12, 10, 10, 11, 6, 11}, filling);
            line(out, 3, 10, 8, 4, lighten(crust, 0.35f));
            return out;
        }
        if (path.contains("cookie")) {
            fillCircle(out, 8, 8, 5, IconPaletteData.color("food.ItemFood.drawFoodItem.cookie"));
            fillCircle(out, 7, 6, 2, IconPaletteData.color("food.ItemFood.drawFoodItem.cookie2"));
            for (int[] c : new int[][] {{6, 8}, {10, 7}, {8, 11}, {11, 10}}) {
                fillRect(out, c[0], c[1], c[0] + 1, c[1] + 1, IconPaletteData.color("food.ItemFood.drawFoodItem.cookie3"));
            }
            return out;
        }
        if (path.contains("melon_slice")) {
            boolean golden = path.contains("glistering") || path.contains("golden");
            int rind = golden ? IconPaletteData.color("food.ItemFood.drawFoodItem.rindGolden") : IconPaletteData.color("shared.foliageGreen");
            int flesh = golden ? IconPaletteData.color("shared.gold") : IconPaletteData.color("food.ItemFood.drawFoodItem.fleshGolden");
            fillPoly(out, new int[] {2, 13, 5, 4, 11, 2, 14, 5, 12, 11, 6, 14}, rind);
            fillPoly(out, new int[] {4, 12, 6, 5, 11, 4, 12, 7, 9, 12}, flesh);
            fillRect(out, 8, 6, 9, 7, golden ? IconPaletteData.color("shared.goldenHighlight") : IconPaletteData.color("shared.inkBlack"));
            fillRect(out, 9, 9, 10, 10, golden ? IconPaletteData.color("shared.goldenHighlight") : IconPaletteData.color("shared.inkBlack"));
            fillRect(out, 6, 10, 7, 11, golden ? IconPaletteData.color("shared.goldenHighlight") : IconPaletteData.color("shared.inkBlack"));
            if (golden) {
                set(out, 4, 6, IconPaletteData.color("shared.white"));
                set(out, 12, 5, IconPaletteData.color("shared.white"));
                set(out, 6, 3, IconPaletteData.color("shared.creamHighlight"));
            }
            return out;
        }
        if (path.contains("carrot")) {
            boolean golden = path.contains("golden");
            int body = golden ? IconPaletteData.color("shared.gold") : IconPaletteData.color("shared.drawfooditemBodyGolden");
            int light = golden ? IconPaletteData.color("shared.paleGlow") : IconPaletteData.color("shared.drawfooditemLightGolden");
            int dark = golden ? IconPaletteData.color("shared.honeyDark") : IconPaletteData.color("food.ItemFood.drawFoodItem.darkGolden");
            fillPoly(out, new int[] {6, 4, 10, 4, 12, 8, 8, 15, 5, 12}, body);
            line(out, 7, 5, 7, 13, light);
            line(out, 9, 5, 8, 12, dark);
            fillRect(out, 6, 1, 7, 4, IconPaletteData.color("shared.foliageGreen"));
            fillRect(out, 8, 1, 9, 4, IconPaletteData.color("shared.sproutGreen"));
            fillRect(out, 10, 2, 11, 4, IconPaletteData.color("shared.forestGreen"));
            if (golden) {
                set(out, 6, 5, IconPaletteData.color("shared.white"));
                set(out, 8, 7, IconPaletteData.color("shared.creamHighlight"));
                set(out, 9, 10, IconPaletteData.color("shared.white"));
            }
            return out;
        }
        if (path.contains("potato")) {
            boolean baked = path.contains("baked");
            boolean poison = path.contains("poison");
            boolean golden = path.contains("golden");
            int skin = golden ? IconPaletteData.color("shared.gold") : poison ? IconPaletteData.color("food.ItemFood.drawFoodItem.skinPoison") : baked ? IconPaletteData.color("shared.pieCrust") : IconPaletteData.color("food.ItemFood.drawFoodItem.skinBaked");
            fillEllipse(out, 8, 9, 5, 4, skin);
            fillEllipse(out, 6, 7, 2, 2, lighten(skin, 0.3f));
            set(out, 10, 9, darken(skin, 0.3f));
            set(out, 7, 11, darken(skin, 0.3f));
            if (baked) {
                line(out, 6, 8, 10, 7, IconPaletteData.color("shared.warmGold"));
            }
            if (poison) {
                set(out, 10, 7, IconPaletteData.color("shared.drawfooditemGolden"));
                set(out, 8, 10, IconPaletteData.color("shared.drawfooditemGolden"));
                set(out, 6, 9, IconPaletteData.color("shared.drawcropblockPitcherCrop"));
            }
            if (golden) {
                set(out, 6, 7, IconPaletteData.color("shared.white"));
                set(out, 9, 10, IconPaletteData.color("shared.creamHighlight"));
            }
            return out;
        }
        if (path.contains("beetroot")) {
            fillCircle(out, 8, 10, 4, IconPaletteData.color("shared.drawcropblockBeetroots"));
            fillCircle(out, 6, 8, 2, IconPaletteData.color("food.ItemFood.drawFoodItem.beetroot"));
            fillRect(out, 7, 2, 8, 7, IconPaletteData.color("shared.foliageGreen"));
            fillRect(out, 5, 3, 6, 7, IconPaletteData.color("shared.forestGreen"));
            fillRect(out, 10, 4, 11, 7, IconPaletteData.color("shared.sproutGreen"));
            return out;
        }
        if (path.contains("berries")) {
            boolean glow = path.contains("glow");
            int berry = glow ? IconPaletteData.color("food.ItemFood.drawFoodItem.berryGlow") : IconPaletteData.color("shared.crimson");
            int dark = glow ? IconPaletteData.color("food.ItemFood.drawFoodItem.darkGlow") : IconPaletteData.color("food.ItemFood.drawFoodItem.darkGlow2");
            int light = glow ? IconPaletteData.color("shared.drawbulbColor12") : IconPaletteData.color("shared.drawfooditemLightGlow");
            fillCircle(out, 6, 8, 3, berry);
            fillCircle(out, 10, 9, 3, dark);
            fillCircle(out, 8, 12, 3, lighten(berry, 0.14f));
            set(out, 5, 6, light);
            set(out, 9, 7, light);
            fillPoly(out, new int[] {8, 4, 10, 2, 12, 3, 10, 5}, glow ? IconPaletteData.color("food.ItemFood.drawFoodItem.glow") : IconPaletteData.color("shared.foliageGreen"));
            if (glow) {
                set(out, 11, 11, IconPaletteData.color("shared.drawfooditemGlow"));
                set(out, 7, 11, IconPaletteData.color("shared.drawfooditemGlow"));
            }
            return out;
        }
        if (path.contains("pufferfish")) {
            int body = IconPaletteData.color("shared.drawfooditemBodyPufferfish");
            fillCircle(out, 8, 8, 5, body);
            fillCircle(out, 7, 7, 2, lighten(body, 0.35f));
            for (int[] spike : new int[][] {{8, 1}, {13, 4}, {14, 9}, {10, 14}, {5, 14}, {2, 10}, {2, 5}, {5, 2}}) {
                line(out, 8, 8, spike[0] + (spike[0] - 8) / 2, spike[1] + (spike[1] - 8) / 2, darken(body, 0.25f));
            }
            fillCircle(out, 6, 7, 1, IconPaletteData.color("shared.charcoal"));
            fillPoly(out, new int[] {8, 11, 10, 12, 9, 13}, IconPaletteData.color("shared.drawfooditemPufferfish"));
            set(out, 6, 5, IconPaletteData.color("shared.white"));
            return out;
        }
        if (path.contains("tropical")) {
            int body = path.contains("blue") ? IconPaletteData.color("food.ItemFood.drawFoodItem.bodyBlue") : path.contains("yellow") ? IconPaletteData.color("food.ItemFood.drawFoodItem.bodyYellow") : IconPaletteData.color("shared.drawfooditemPufferfish");
            fillPoly(out, new int[] {2, 9, 6, 5, 11, 6, 13, 9, 11, 12, 6, 13}, body);
            fillPoly(out, new int[] {13, 9, 15, 6, 15, 12}, lighten(body, 0.25f));
            fillPoly(out, new int[] {7, 5, 9, 3, 10, 6}, IconPaletteData.color("shared.gold"));
            fillRect(out, 6, 7, 8, 11, IconPaletteData.color("shared.gold"));
            fillRect(out, 9, 8, 11, 11, IconPaletteData.color("shared.drawfooditemYellow"));
            fillCircle(out, 5, 8, 1, IconPaletteData.color("shared.charcoal"));
            set(out, 6, 6, IconPaletteData.color("shared.white"));
            return out;
        }
        if (path.contains("cod") || path.contains("salmon") || path.contains("fish")) {
            boolean salmon = path.contains("salmon");
            boolean cooked = path.contains("cooked");
            int body = salmon ? (cooked ? IconPaletteData.color("food.ItemFood.drawFoodItem.bodyCooked") : IconPaletteData.color("shared.drawfooditemBodyCooked"))
                    : cooked ? IconPaletteData.color("shared.drawfooditemCooked") : IconPaletteData.color("shared.drawfooditemCooked4");
            fillPoly(out, new int[] {2, 8, 6, 4, 11, 5, 13, 8, 11, 11, 6, 12}, body);
            fillPoly(out, new int[] {13, 8, 15, 5, 15, 11}, body);
            fillPoly(out, new int[] {6, 4, 9, 2, 10, 5}, darken(body, 0.2f));
            fillPoly(out, new int[] {6, 12, 9, 14, 10, 11}, darken(body, 0.2f));
            fillCircle(out, 5, 7, 1, IconPaletteData.color("shared.charcoal"));
            line(out, 4, 10, 10, 9, lighten(body, 0.3f));
            if (salmon) {
                line(out, 7, 5, 8, 11, IconPaletteData.color("shared.parchment"));
            }
            if (cooked) {
                set(out, 9, 6, IconPaletteData.color("shared.drawfooditemCooked2"));
                set(out, 7, 9, IconPaletteData.color("shared.drawfooditemCooked2"));
            }
            return out;
        }
        if (path.contains("chicken")) {
            boolean cooked = path.contains("cooked");
            int meat = cooked ? IconPaletteData.color("shared.breadCrust") : IconPaletteData.color("shared.drawfooditemMeatCooked3");
            fillCircle(out, 7, 7, 4, meat);
            fillPoly(out, new int[] {9, 9, 13, 13, 12, 15, 8, 11}, meat);
            fillRect(out, 11, 13, 14, 15, IconPaletteData.color("shared.parchment"));
            fillCircle(out, 6, 5, 2, lighten(meat, 0.3f));
            set(out, 6, 5, IconPaletteData.color("shared.white"));
            line(out, 9, 10, 11, 12, darken(meat, 0.25f));
            return out;
        }
        if (path.contains("rabbit")) {
            boolean cooked = path.contains("cooked");
            boolean hide = path.contains("hide");
            int meat = hide ? IconPaletteData.color("shared.hideBrown") : cooked ? IconPaletteData.color("shared.drawfooditemMeatCooked") : IconPaletteData.color("food.ItemFood.drawFoodItem.meatCooked");
            fillEllipse(out, 7, 8, 5, 4, meat);
            fillPoly(out, new int[] {10, 10, 14, 13, 12, 15, 8, 12}, meat);
            fillRect(out, 12, 13, 15, 15, IconPaletteData.color("shared.parchment"));
            fillEllipse(out, 6, 6, 2, 2, lighten(meat, 0.3f));
            set(out, 6, 6, IconPaletteData.color("shared.white"));
            return out;
        }
        if (path.contains("porkchop")) {
            boolean cooked = path.contains("cooked");
            int meat = cooked ? IconPaletteData.color("shared.drawfooditemMeatCooked2") : IconPaletteData.color("shared.drawfooditemMeatCooked3");
            fillEllipse(out, 9, 9, 5, 4, meat);
            fillPoly(out, new int[] {2, 5, 6, 7, 8, 5, 4, 2}, meat);
            fillCircle(out, 4, 4, 2, IconPaletteData.color("shared.parchment"));
            fillEllipse(out, 8, 8, 3, 2, lighten(meat, 0.3f));
            line(out, 7, 11, 12, 10, darken(meat, 0.3f));
            set(out, 7, 6, IconPaletteData.color("shared.white"));
            return out;
        }
        if (path.contains("mutton")) {
            boolean cooked = path.contains("cooked");
            int meat = cooked ? IconPaletteData.color("food.ItemFood.drawFoodItem.meatCooked2") : IconPaletteData.color("food.ItemFood.drawFoodItem.meatCooked3");
            fillEllipse(out, 8, 9, 5, 4, meat);
            fillPoly(out, new int[] {8, 12, 12, 14, 11, 10}, meat);
            fillRect(out, 11, 13, 15, 15, IconPaletteData.color("shared.parchment"));
            fillEllipse(out, 6, 7, 2, 2, lighten(meat, 0.3f));
            line(out, 6, 10, 10, 11, darken(meat, 0.3f));
            set(out, 6, 6, IconPaletteData.color("shared.white"));
            return out;
        }
        if (path.contains("beef") || path.contains("meat")) {
            boolean cooked = path.contains("cooked");
            int meat = cooked ? IconPaletteData.color("food.ItemFood.drawFoodItem.meatCooked4") : IconPaletteData.color("food.ItemFood.drawFoodItem.meatCooked5");
            fillPoly(out, new int[] {2, 7, 5, 4, 11, 4, 14, 8, 12, 12, 6, 13, 3, 11}, meat);
            fillPoly(out, new int[] {4, 7, 6, 5, 10, 5, 8, 8}, lighten(meat, 0.3f));
            fillPoly(out, new int[] {8, 9, 12, 8, 11, 11, 7, 12}, darken(meat, 0.3f));
            line(out, 4, 10, 7, 8, IconPaletteData.color("shared.drawfooditemCooked3"));
            line(out, 9, 11, 11, 8, IconPaletteData.color("shared.drawfooditemCooked3"));
            set(out, 5, 6, IconPaletteData.color("shared.white"));
            return out;
        }
        if (path.contains("rotten") || path.contains("flesh")) {
            fillPoly(out, new int[] {3, 7, 6, 3, 12, 4, 14, 9, 10, 13, 5, 12}, IconPaletteData.color("food.ItemFood.drawFoodItem.flesh"));
            set(out, 5, 6, IconPaletteData.color("shared.drawfooditemFlesh"));
            set(out, 9, 8, IconPaletteData.color("shared.drawfooditemFlesh"));
            set(out, 11, 10, IconPaletteData.color("food.ItemFood.drawFoodItem.flesh2"));
            return out;
        }
        if (path.contains("soup") || path.contains("stew")) {
            return drawBowlItem(path, raw);
        }
        if (path.contains("chorus")) {
            boolean popped = path.contains("popped");
            int skin = popped ? IconPaletteData.color("food.ItemFood.drawFoodItem.skinPopped") : IconPaletteData.color("shared.drawfooditemSkinPopped");
            int light = popped ? IconPaletteData.color("food.ItemFood.drawFoodItem.lightPopped") : IconPaletteData.color("food.ItemFood.drawFoodItem.lightPopped2");
            if (popped) {
                fillCircle(out, 6, 9, 3, skin);
                fillCircle(out, 10, 8, 3, lighten(skin, 0.15f));
                fillCircle(out, 8, 12, 3, darken(skin, 0.12f));
                set(out, 5, 8, light);
                set(out, 9, 7, light);
                fillPoly(out, new int[] {8, 5, 10, 2, 11, 5}, IconPaletteData.color("shared.drawfooditemPopped"));
            } else {
                fillCircle(out, 8, 8, 5, skin);
                fillEllipse(out, 6, 6, 2, 2, light);
                fillRect(out, 7, 1, 9, 4, IconPaletteData.color("shared.drawfooditemPopped"));
                fillPoly(out, new int[] {9, 3, 13, 2, 11, 5, 9, 5}, IconPaletteData.color("food.ItemFood.drawFoodItem.popped"));
                set(out, 5, 5, IconPaletteData.color("shared.white"));
            }
            return out;
        }
        if (path.contains("dried_kelp")) {
            fillPoly(out, new int[] {3, 5, 7, 3, 10, 5, 13, 4, 12, 12, 8, 14, 4, 12}, IconPaletteData.color("food.ItemFood.drawFoodItem.driedKelp"));
            fillPoly(out, new int[] {4, 6, 7, 5, 10, 7, 12, 6, 11, 10, 8, 12, 5, 10}, IconPaletteData.color("food.ItemFood.drawFoodItem.driedKelp2"));
            line(out, 5, 7, 10, 10, IconPaletteData.color("food.ItemFood.drawFoodItem.driedKelp3"));
            set(out, 6, 6, IconPaletteData.color("shared.seedLight"));
            return out;
        }
        if (path.contains("spider_eye")) {
            boolean fermented = path.contains("fermented");
            int body = fermented ? IconPaletteData.color("food.ItemFood.drawFoodItem.bodyFermented") : IconPaletteData.color("shared.drawfooditemFillingPumpkin");
            int light = fermented ? IconPaletteData.color("food.ItemFood.drawFoodItem.lightFermented") : IconPaletteData.color("shared.berryHighlight");
            fillCircle(out, 8, 8, 6, body);
            fillEllipse(out, 8, 8, 3, 4, lighten(body, 0.22f));
            fillRect(out, 7, 5, 9, 11, IconPaletteData.color("shared.charcoal"));
            fillRect(out, 5, 7, 11, 9, IconPaletteData.color("shared.charcoal"));
            set(out, 6, 6, light);
            set(out, 10, 10, darken(body, 0.3f));
            if (fermented) {
                set(out, 11, 4, IconPaletteData.color("shared.limeGlow"));
                set(out, 4, 11, IconPaletteData.color("shared.limeGlow"));
                set(out, 8, 8, IconPaletteData.color("shared.limeGlow"));
            } else {
                set(out, 8, 8, IconPaletteData.color("shared.warmGold"));
            }
            return out;
        }
        // 苹果/金苹果/普通水果。
        boolean golden = path.contains("golden");
        boolean enchanted = path.contains("enchanted");
        int skin = golden ? IconPaletteData.color("shared.gold") : IconPaletteData.color("shared.drawfooditemSkinGolden");
        int light = golden ? IconPaletteData.color("shared.paleGlow") : IconPaletteData.color("food.ItemFood.drawFoodItem.lightGolden");
        int dark = golden ? IconPaletteData.color("shared.honeyDark") : IconPaletteData.color("shared.drawfooditemDarkGolden");
        fillCircle(out, 8, 9, 5, skin);
        fillCircle(out, 6, 7, 2, light);
        fillPoly(out, new int[] {8, 4, 9, 1, 11, 2, 10, 5}, IconPaletteData.color("food.ItemFood.drawFoodItem.enchanted"));
        fillPoly(out, new int[] {10, 3, 13, 2, 12, 5, 9, 5}, IconPaletteData.color("shared.foliageGreen"));
        set(out, 5, 6, IconPaletteData.color("shared.white"));
        set(out, 10, 12, dark);
        if (golden) {
            set(out, 9, 6, IconPaletteData.color("shared.white"));
        }
        if (enchanted) {
            line(out, 4, 7, 9, 12, IconPaletteData.color("shared.drawflowerPurpleChorusFlower"));
            line(out, 5, 6, 12, 9, IconPaletteData.color("shared.paleLavender"));
            line(out, 3, 10, 8, 13, IconPaletteData.color("shared.amethyst"));
            for (int[] sparkle : new int[][] {{4, 5}, {12, 6}, {11, 12}, {6, 13}, {9, 4}}) {
                set(out, sparkle[0], sparkle[1], IconPaletteData.color("shared.white"));
                set(out, sparkle[0] - 1, sparkle[1], IconPaletteData.color("shared.paleLavender"));
                set(out, sparkle[0] + 1, sparkle[1], IconPaletteData.color("shared.paleLavender"));
                set(out, sparkle[0], sparkle[1] - 1, IconPaletteData.color("shared.paleLavender"));
                set(out, sparkle[0], sparkle[1] + 1, IconPaletteData.color("shared.paleLavender"));
            }
        }
        return out;
    }

    public static int[] drawBucketItem(String path, int[] raw) {
        int[] out = new int[SIZE * SIZE];
        int metal = IconPaletteData.color("shared.lightSteel");
        int light = IconPaletteData.color("food.ItemFood.drawBucketItem.light");
        int dark = IconPaletteData.color("shared.drawbucketitemDark");
        fillPoly(out, new int[] {3, 5, 13, 5, 11, 14, 5, 14}, metal);
        fillRect(out, 2, 4, 14, 6, light);
        strokeRect(out, 3, 5, 13, 14, dark);
        line(out, 4, 6, 5, 13, IconPaletteData.color("shared.white"));
        line(out, 12, 6, 11, 13, dark);
        // 手柄圆弧。
        for (int x = 3; x <= 13; x++) {
            int y = 2 + (int) Math.round(2.0 * Math.sin((x - 3) / 10.0 * Math.PI));
            set(out, x, y, dark);
        }
        int content = bucketContentColor(path);
        if (content >= 0) {
            fillEllipse(out, 8, 5, 4, 2, content);
            fillEllipse(out, 7, 4, 2, 1, lighten(content, 0.4f));
        } else {
            fillEllipse(out, 8, 5, 4, 2, bucketEmptyColor());
        }
        return out;
    }

    public static int[] drawBottleItem(String path, int[] raw) {
        int[] out = new int[SIZE * SIZE];
        boolean splash = path.contains("splash");
        boolean lingering = path.contains("lingering");
        int liquid = bottleLiquidColor(path);
        // 瓶子的轮廓。
        fillRect(out, 6, 4, 10, 14, IconPaletteData.color("food.ItemFood.drawBottleItem.lingering"));
        fillPoly(out, new int[] {6, 4, 8, 1, 10, 4}, IconPaletteData.color("food.ItemFood.drawBottleItem.lingering2"));
        fillRect(out, 6, 1, 10, 3, IconPaletteData.color("shared.barkBrown"));
        strokeRect(out, 6, 4, 10, 14, IconPaletteData.color("food.ItemFood.drawBottleItem.lingering3"));
        line(out, 7, 5, 7, 13, IconPaletteData.color("shared.white"));
        if (liquid >= 0) {
            fillRect(out, 7, 8, 10, 13, liquid);
            line(out, 7, 8, 9, 8, lighten(liquid, 0.4f));
            set(out, 8, 10, lighten(liquid, 0.6f));
        } else {
            fillRect(out, 7, 7, 10, 13, IconPaletteData.color("shared.drawpaneBaseColored"));
        }
        if (path.contains("ominous")) {
            fillRect(out, 7, 8, 10, 13, IconPaletteData.color("food.ItemFood.drawBottleItem.ominous"));
            fillRect(out, 7, 10, 9, 12, IconPaletteData.color("shared.limeGlow"));
            set(out, 8, 9, IconPaletteData.color("shared.drawplantSmall"));
            set(out, 6, 3, IconPaletteData.color("shared.limeGlow"));
            set(out, 10, 12, IconPaletteData.color("food.ItemFood.drawBottleItem.ominous2"));
        }
        if (splash) {
            fillRect(out, 2, 5, 5, 6, liquid >= 0 ? liquid : IconPaletteData.color("shared.bottleGlow"));
            fillRect(out, 11, 5, 14, 6, liquid >= 0 ? liquid : IconPaletteData.color("shared.bottleGlow"));
            set(out, 3, 4, lighten(liquid >= 0 ? liquid : IconPaletteData.color("shared.bottleGlow"), 0.4f));
            set(out, 12, 4, lighten(liquid >= 0 ? liquid : IconPaletteData.color("shared.bottleGlow"), 0.4f));
        }
        if (lingering) {
            int glow = liquid >= 0 ? lighten(liquid, 0.25f) : IconPaletteData.color("shared.bottleGlow");
            fillRect(out, 5, 5, 11, 6, glow);
            fillRect(out, 4, 6, 6, 7, glow);
            fillRect(out, 10, 6, 12, 7, glow);
            set(out, 7, 4, IconPaletteData.color("shared.white"));
            set(out, 9, 4, IconPaletteData.color("shared.white"));
            set(out, 8, 15, glow);
        }
        return out;
    }

    public static int[] drawSeedsItem(String path, int[] raw) {
        int[] out = new int[SIZE * SIZE];
        if (path.contains("cocoa")) {
            for (int[] bean : new int[][] {{5, 6}, {10, 5}, {8, 10}}) {
                fillEllipse(out, bean[0], bean[1], 2, 3, IconPaletteData.color("food.ItemFood.drawSeedsItem.cocoa"));
                line(out, bean[0], bean[1] - 2, bean[0], bean[1] + 2, IconPaletteData.color("food.ItemFood.drawSeedsItem.cocoa2"));
                set(out, bean[0] - 1, bean[1] - 1, IconPaletteData.color("food.ItemFood.drawSeedsItem.cocoa3"));
            }
            return out;
        }
        if (path.contains("pitcher_pod")) {
            fillPoly(out, new int[] {8, 1, 12, 5, 11, 12, 8, 15, 5, 12, 4, 5}, IconPaletteData.color("food.ItemFood.drawSeedsItem.pitcherPod"));
            fillPoly(out, new int[] {8, 2, 10, 6, 8, 10, 6, 6}, IconPaletteData.color("food.ItemFood.drawSeedsItem.pitcherPod2"));
            line(out, 8, 3, 8, 13, IconPaletteData.color("shared.seedLight"));
            set(out, 7, 4, IconPaletteData.color("shared.white"));
            return out;
        }
        int color = path.contains("beetroot") ? IconPaletteData.color("food.ItemFood.drawSeedsItem.colorBeetroot") : path.contains("melon") ? IconPaletteData.color("shared.drawconduitColor1")
                : path.contains("pumpkin") ? IconPaletteData.color("food.ItemFood.drawSeedsItem.pumpkin") : path.contains("wheat") ? IconPaletteData.color("shared.drawplantGreenDry")
                : path.contains("torchflower") ? IconPaletteData.color("food.ItemFood.drawSeedsItem.torchflower") : IconPaletteData.color("food.ItemFood.drawSeedsItem.torchflower2");
        int light = lighten(color, 0.35f);
        int dark = darken(color, 0.35f);
        int[][] dots = {{3, 6}, {7, 4}, {11, 6}, {5, 9}, {9, 9}, {12, 10}, {4, 12}, {8, 13}, {11, 13}};
        for (int i = 0; i < dots.length; i++) {
            int x = dots[i][0];
            int y = dots[i][1];
            set(out, x, y, color);
            set(out, x + 1, y, light);
            set(out, x, y + 1, dark);
            if (i % 2 == 0) {
                set(out, x + 1, y + 1, color);
            }
        }
        return out;
    }


    public static int[] drawBowlItem(String path, int[] raw) {
        int[] out = new int[SIZE * SIZE];
        int bowl = IconPaletteData.color("shared.timberBrown");
        fillPoly(out, new int[] {2, 8, 14, 8, 11, 14, 5, 14}, bowl);
        fillRect(out, 2, 7, 14, 9, lighten(bowl, 0.3f));
        line(out, 3, 9, 5, 13, lighten(bowl, 0.2f));
        if (path.equals("bowl")) {
            fillPoly(out, new int[] {3, 7, 4, 8, 12, 8, 13, 7}, IconPaletteData.color("shared.drawbowlitemBowl"));
            fillRect(out, 4, 8, 12, 9, IconPaletteData.color("food.ItemFood.drawBowlItem.bowl"));
            line(out, 3, 6, 12, 6, lighten(bowl, 0.45f));
            return out;
        }
        int soup = path.contains("beetroot") ? IconPaletteData.color("shared.bannerCrimson") : path.contains("mushroom") ? IconPaletteData.color("shared.drawfooditemCooked")
                : path.contains("rabbit") ? IconPaletteData.color("shared.breadCrust") : path.contains("suspicious") ? IconPaletteData.color("food.ItemFood.drawBowlItem.suspicious") : IconPaletteData.color("shared.pieCrust");
        fillEllipse(out, 8, 8, 5, 2, soup);
        set(out, 6, 7, lighten(soup, 0.4f));
        set(out, 10, 8, darken(soup, 0.3f));
        return out;
    }


    public static int[] drawHoneycombItem(String path, int[] raw) {
        int[] out = new int[SIZE * SIZE];
        int honey = IconPaletteData.color("shared.drawbulbColor1");
        int light = IconPaletteData.color("food.ItemFood.drawHoneycombItem.light");
        int dark = IconPaletteData.color("food.ItemFood.drawHoneycombItem.dark");
        int[][] cells = {{5, 4}, {9, 4}, {7, 7}, {11, 7}, {5, 8}, {9, 10}, {6, 12}, {10, 12}};
        for (int[] c : cells) {
            fillCircle(out, c[0], c[1], 2, honey);
            set(out, c[0] - 1, c[1] - 1, light);
            set(out, c[0] + 1, c[1] + 1, dark);
        }
        set(out, 7, 5, IconPaletteData.color("shared.white"));
        return out;
    }


}
