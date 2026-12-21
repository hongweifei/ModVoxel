package dev.modvoxel.client.ui.icon.item;

import static dev.modvoxel.client.ui.icon.IconPixelOps.*;

/** 食物、碗、种子、桶、瓶子和蜂窝消耗品。 */
public final class ItemFood {
    private ItemFood() {
    }

    public static int[] drawFoodItem(String path, int[] raw) {
        int[] out = new int[SIZE * SIZE];
        if (path.contains("bread")) {
            int crust = 0xB8763A;
            int light = 0xE8B66A;
            fillEllipse(out, 8, 8, 6, 4, crust);
            line(out, 3, 7, 12, 5, light);
            line(out, 3, 9, 12, 7, light);
            line(out, 4, 11, 12, 9, darken(crust, 0.25f));
            set(out, 5, 6, 0xFFE0A0);
            return out;
        }
        if (path.contains("pie")) {
            int crust = 0xD8A04A;
            int filling = path.contains("pumpkin") ? 0xE88A2E : 0xB83A3A;
            fillPoly(out, new int[] {2, 10, 8, 3, 14, 10, 11, 13, 5, 13}, crust);
            fillPoly(out, new int[] {4, 10, 8, 5, 12, 10, 10, 11, 6, 11}, filling);
            line(out, 3, 10, 8, 4, lighten(crust, 0.35f));
            return out;
        }
        if (path.contains("cookie")) {
            fillCircle(out, 8, 8, 5, 0xC88A4A);
            fillCircle(out, 7, 6, 2, 0xE8B06A);
            for (int[] c : new int[][] {{6, 8}, {10, 7}, {8, 11}, {11, 10}}) {
                fillRect(out, c[0], c[1], c[0] + 1, c[1] + 1, 0x5A3420);
            }
            return out;
        }
        if (path.contains("melon_slice")) {
            boolean golden = path.contains("glistering") || path.contains("golden");
            int rind = golden ? 0x3F8A6A : 0x4E9A3A;
            int flesh = golden ? 0xF2C94C : 0xE84A4A;
            fillPoly(out, new int[] {2, 13, 5, 4, 11, 2, 14, 5, 12, 11, 6, 14}, rind);
            fillPoly(out, new int[] {4, 12, 6, 5, 11, 4, 12, 7, 9, 12}, flesh);
            fillRect(out, 8, 6, 9, 7, golden ? 0xFFF2A8 : 0x2A2A2E);
            fillRect(out, 9, 9, 10, 10, golden ? 0xFFF2A8 : 0x2A2A2E);
            fillRect(out, 6, 10, 7, 11, golden ? 0xFFF2A8 : 0x2A2A2E);
            if (golden) {
                set(out, 4, 6, 0xFFFFFF);
                set(out, 12, 5, 0xFFFFFF);
                set(out, 6, 3, 0xFFF8D0);
            }
            return out;
        }
        if (path.contains("carrot")) {
            boolean golden = path.contains("golden");
            int body = golden ? 0xF2C94C : 0xE87A24;
            int light = golden ? 0xFFF0A0 : 0xF2A84A;
            int dark = golden ? 0xB8862A : 0xB85A14;
            fillPoly(out, new int[] {6, 4, 10, 4, 12, 8, 8, 15, 5, 12}, body);
            line(out, 7, 5, 7, 13, light);
            line(out, 9, 5, 8, 12, dark);
            fillRect(out, 6, 1, 7, 4, 0x4E9A3A);
            fillRect(out, 8, 1, 9, 4, 0x6EB84A);
            fillRect(out, 10, 2, 11, 4, 0x3F7A32);
            if (golden) {
                set(out, 6, 5, 0xFFFFFF);
                set(out, 8, 7, 0xFFF8D0);
                set(out, 9, 10, 0xFFFFFF);
            }
            return out;
        }
        if (path.contains("potato")) {
            boolean baked = path.contains("baked");
            boolean poison = path.contains("poison");
            boolean golden = path.contains("golden");
            int skin = golden ? 0xF2C94C : poison ? 0x8AA65A : baked ? 0xD8A04A : 0xC89A5A;
            fillEllipse(out, 8, 9, 5, 4, skin);
            fillEllipse(out, 6, 7, 2, 2, lighten(skin, 0.3f));
            set(out, 10, 9, darken(skin, 0.3f));
            set(out, 7, 11, darken(skin, 0.3f));
            if (baked) {
                line(out, 6, 8, 10, 7, 0xF2D46A);
            }
            if (poison) {
                set(out, 10, 7, 0x3F6A32);
                set(out, 8, 10, 0x3F6A32);
                set(out, 6, 9, 0x5A8A3A);
            }
            if (golden) {
                set(out, 6, 7, 0xFFFFFF);
                set(out, 9, 10, 0xFFF8D0);
            }
            return out;
        }
        if (path.contains("beetroot")) {
            fillCircle(out, 8, 10, 4, 0xB83A4A);
            fillCircle(out, 6, 8, 2, 0xE86A7A);
            fillRect(out, 7, 2, 8, 7, 0x4E9A3A);
            fillRect(out, 5, 3, 6, 7, 0x3F7A32);
            fillRect(out, 10, 4, 11, 7, 0x6EB84A);
            return out;
        }
        if (path.contains("berries")) {
            boolean glow = path.contains("glow");
            int berry = glow ? 0xF2A03A : 0xC93B3B;
            int dark = glow ? 0xC86A24 : 0xB82E32;
            int light = glow ? 0xFFE08A : 0xF29A9A;
            fillCircle(out, 6, 8, 3, berry);
            fillCircle(out, 10, 9, 3, dark);
            fillCircle(out, 8, 12, 3, lighten(berry, 0.14f));
            set(out, 5, 6, light);
            set(out, 9, 7, light);
            fillPoly(out, new int[] {8, 4, 10, 2, 12, 3, 10, 5}, glow ? 0x5AB8A0 : 0x4E9A3A);
            if (glow) {
                set(out, 11, 11, 0xFFFFC8);
                set(out, 7, 11, 0xFFFFC8);
            }
            return out;
        }
        if (path.contains("pufferfish")) {
            int body = 0xE8C84A;
            fillCircle(out, 8, 8, 5, body);
            fillCircle(out, 7, 7, 2, lighten(body, 0.35f));
            for (int[] spike : new int[][] {{8, 1}, {13, 4}, {14, 9}, {10, 14}, {5, 14}, {2, 10}, {2, 5}, {5, 2}}) {
                line(out, 8, 8, spike[0] + (spike[0] - 8) / 2, spike[1] + (spike[1] - 8) / 2, darken(body, 0.25f));
            }
            fillCircle(out, 6, 7, 1, 0x1A1E24);
            fillPoly(out, new int[] {8, 11, 10, 12, 9, 13}, 0xE87A4A);
            set(out, 6, 5, 0xFFFFFF);
            return out;
        }
        if (path.contains("tropical")) {
            int body = path.contains("blue") ? 0x4A9AE8 : path.contains("yellow") ? 0xF2D24A : 0xE87A4A;
            fillPoly(out, new int[] {2, 9, 6, 5, 11, 6, 13, 9, 11, 12, 6, 13}, body);
            fillPoly(out, new int[] {13, 9, 15, 6, 15, 12}, lighten(body, 0.25f));
            fillPoly(out, new int[] {7, 5, 9, 3, 10, 6}, 0xF2C94C);
            fillRect(out, 6, 7, 8, 11, 0xF2C94C);
            fillRect(out, 9, 8, 11, 11, 0x3A5BD0);
            fillCircle(out, 5, 8, 1, 0x1A1E24);
            set(out, 6, 6, 0xFFFFFF);
            return out;
        }
        if (path.contains("cod") || path.contains("salmon") || path.contains("fish")) {
            boolean salmon = path.contains("salmon");
            boolean cooked = path.contains("cooked");
            int body = salmon ? (cooked ? 0xD88A6A : 0xE87A6A)
                    : cooked ? 0xC8A06A : 0x9AA8B0;
            fillPoly(out, new int[] {2, 8, 6, 4, 11, 5, 13, 8, 11, 11, 6, 12}, body);
            fillPoly(out, new int[] {13, 8, 15, 5, 15, 11}, body);
            fillPoly(out, new int[] {6, 4, 9, 2, 10, 5}, darken(body, 0.2f));
            fillPoly(out, new int[] {6, 12, 9, 14, 10, 11}, darken(body, 0.2f));
            fillCircle(out, 5, 7, 1, 0x1A1E24);
            line(out, 4, 10, 10, 9, lighten(body, 0.3f));
            if (salmon) {
                line(out, 7, 5, 8, 11, 0xF2EEE2);
            }
            if (cooked) {
                set(out, 9, 6, 0xF2D8A0);
                set(out, 7, 9, 0xF2D8A0);
            }
            return out;
        }
        if (path.contains("chicken")) {
            boolean cooked = path.contains("cooked");
            int meat = cooked ? 0xB8763A : 0xE89A9A;
            fillCircle(out, 7, 7, 4, meat);
            fillPoly(out, new int[] {9, 9, 13, 13, 12, 15, 8, 11}, meat);
            fillRect(out, 11, 13, 14, 15, 0xF2EEE2);
            fillCircle(out, 6, 5, 2, lighten(meat, 0.3f));
            set(out, 6, 5, 0xFFFFFF);
            line(out, 9, 10, 11, 12, darken(meat, 0.25f));
            return out;
        }
        if (path.contains("rabbit")) {
            boolean cooked = path.contains("cooked");
            boolean hide = path.contains("hide");
            int meat = hide ? 0xB88A5A : cooked ? 0xA86A3A : 0xD87A7A;
            fillEllipse(out, 7, 8, 5, 4, meat);
            fillPoly(out, new int[] {10, 10, 14, 13, 12, 15, 8, 12}, meat);
            fillRect(out, 12, 13, 15, 15, 0xF2EEE2);
            fillEllipse(out, 6, 6, 2, 2, lighten(meat, 0.3f));
            set(out, 6, 6, 0xFFFFFF);
            return out;
        }
        if (path.contains("porkchop")) {
            boolean cooked = path.contains("cooked");
            int meat = cooked ? 0xC88A5A : 0xE89A9A;
            fillEllipse(out, 9, 9, 5, 4, meat);
            fillPoly(out, new int[] {2, 5, 6, 7, 8, 5, 4, 2}, meat);
            fillCircle(out, 4, 4, 2, 0xF2EEE2);
            fillEllipse(out, 8, 8, 3, 2, lighten(meat, 0.3f));
            line(out, 7, 11, 12, 10, darken(meat, 0.3f));
            set(out, 7, 6, 0xFFFFFF);
            return out;
        }
        if (path.contains("mutton")) {
            boolean cooked = path.contains("cooked");
            int meat = cooked ? 0x8A4A32 : 0xC85A6A;
            fillEllipse(out, 8, 9, 5, 4, meat);
            fillPoly(out, new int[] {8, 12, 12, 14, 11, 10}, meat);
            fillRect(out, 11, 13, 15, 15, 0xF2EEE2);
            fillEllipse(out, 6, 7, 2, 2, lighten(meat, 0.3f));
            line(out, 6, 10, 10, 11, darken(meat, 0.3f));
            set(out, 6, 6, 0xFFFFFF);
            return out;
        }
        if (path.contains("beef") || path.contains("meat")) {
            boolean cooked = path.contains("cooked");
            int meat = cooked ? 0x8A4A2E : 0xC85A5A;
            fillPoly(out, new int[] {2, 7, 5, 4, 11, 4, 14, 8, 12, 12, 6, 13, 3, 11}, meat);
            fillPoly(out, new int[] {4, 7, 6, 5, 10, 5, 8, 8}, lighten(meat, 0.3f));
            fillPoly(out, new int[] {8, 9, 12, 8, 11, 11, 7, 12}, darken(meat, 0.3f));
            line(out, 4, 10, 7, 8, 0xF2D8B8);
            line(out, 9, 11, 11, 8, 0xF2D8B8);
            set(out, 5, 6, 0xFFFFFF);
            return out;
        }
        if (path.contains("rotten") || path.contains("flesh")) {
            fillPoly(out, new int[] {3, 7, 6, 3, 12, 4, 14, 9, 10, 13, 5, 12}, 0x8A4A3A);
            set(out, 5, 6, 0x6A8A3A);
            set(out, 9, 8, 0x6A8A3A);
            set(out, 11, 10, 0x4E6A2A);
            return out;
        }
        if (path.contains("soup") || path.contains("stew")) {
            return drawBowlItem(path, raw);
        }
        if (path.contains("chorus")) {
            boolean popped = path.contains("popped");
            int skin = popped ? 0xA86AD8 : 0x7A4A9A;
            int light = popped ? 0xE0B0F2 : 0xB88AD0;
            if (popped) {
                fillCircle(out, 6, 9, 3, skin);
                fillCircle(out, 10, 8, 3, lighten(skin, 0.15f));
                fillCircle(out, 8, 12, 3, darken(skin, 0.12f));
                set(out, 5, 8, light);
                set(out, 9, 7, light);
                fillPoly(out, new int[] {8, 5, 10, 2, 11, 5}, 0x5A3A6A);
            } else {
                fillCircle(out, 8, 8, 5, skin);
                fillEllipse(out, 6, 6, 2, 2, light);
                fillRect(out, 7, 1, 9, 4, 0x5A3A6A);
                fillPoly(out, new int[] {9, 3, 13, 2, 11, 5, 9, 5}, 0x5A8A6A);
                set(out, 5, 5, 0xFFFFFF);
            }
            return out;
        }
        if (path.contains("dried_kelp")) {
            fillPoly(out, new int[] {3, 5, 7, 3, 10, 5, 13, 4, 12, 12, 8, 14, 4, 12}, 0x2F5A3A);
            fillPoly(out, new int[] {4, 6, 7, 5, 10, 7, 12, 6, 11, 10, 8, 12, 5, 10}, 0x4A7A4E);
            line(out, 5, 7, 10, 10, 0x8AB87A);
            set(out, 6, 6, 0xE8F2C8);
            return out;
        }
        if (path.contains("spider_eye")) {
            boolean fermented = path.contains("fermented");
            int body = fermented ? 0x7A3A6A : 0xB83A3A;
            int light = fermented ? 0xC86AA8 : 0xE86A6A;
            fillCircle(out, 8, 8, 6, body);
            fillEllipse(out, 8, 8, 3, 4, lighten(body, 0.22f));
            fillRect(out, 7, 5, 9, 11, 0x1A1E24);
            fillRect(out, 5, 7, 11, 9, 0x1A1E24);
            set(out, 6, 6, light);
            set(out, 10, 10, darken(body, 0.3f));
            if (fermented) {
                set(out, 11, 4, 0x8AE85A);
                set(out, 4, 11, 0x8AE85A);
                set(out, 8, 8, 0x8AE85A);
            } else {
                set(out, 8, 8, 0xF2D46A);
            }
            return out;
        }
        // 苹果/金苹果/普通水果。
        boolean golden = path.contains("golden");
        boolean enchanted = path.contains("enchanted");
        int skin = golden ? 0xF2C94C : 0xD83B3B;
        int light = golden ? 0xFFF0A0 : 0xF27A6A;
        int dark = golden ? 0xB8862A : 0x8A1E28;
        fillCircle(out, 8, 9, 5, skin);
        fillCircle(out, 6, 7, 2, light);
        fillPoly(out, new int[] {8, 4, 9, 1, 11, 2, 10, 5}, 0x5F4428);
        fillPoly(out, new int[] {10, 3, 13, 2, 12, 5, 9, 5}, 0x4E9A3A);
        set(out, 5, 6, 0xFFFFFF);
        set(out, 10, 12, dark);
        if (golden) {
            set(out, 9, 6, 0xFFFFFF);
        }
        if (enchanted) {
            line(out, 4, 7, 9, 12, 0xB88AE8);
            line(out, 5, 6, 12, 9, 0xE8D6FF);
            line(out, 3, 10, 8, 13, 0x9A6BE0);
            for (int[] sparkle : new int[][] {{4, 5}, {12, 6}, {11, 12}, {6, 13}, {9, 4}}) {
                set(out, sparkle[0], sparkle[1], 0xFFFFFF);
                set(out, sparkle[0] - 1, sparkle[1], 0xE8D6FF);
                set(out, sparkle[0] + 1, sparkle[1], 0xE8D6FF);
                set(out, sparkle[0], sparkle[1] - 1, 0xE8D6FF);
                set(out, sparkle[0], sparkle[1] + 1, 0xE8D6FF);
            }
        }
        return out;
    }

    public static int[] drawBucketItem(String path, int[] raw) {
        int[] out = new int[SIZE * SIZE];
        int metal = 0xB8BEC6;
        int light = 0xE8ECF0;
        int dark = 0x6E747C;
        fillPoly(out, new int[] {3, 5, 13, 5, 11, 14, 5, 14}, metal);
        fillRect(out, 2, 4, 14, 6, light);
        strokeRect(out, 3, 5, 13, 14, dark);
        line(out, 4, 6, 5, 13, 0xFFFFFF);
        line(out, 12, 6, 11, 13, dark);
        // 手柄圆弧。
        for (int x = 3; x <= 13; x++) {
            int y = 2 + (int) Math.round(2.0 * Math.sin((x - 3) / 10.0 * Math.PI));
            set(out, x, y, dark);
        }
        int content = -1;
        if (path.contains("water")) content = 0x3A9AD8;
        else if (path.contains("lava")) content = 0xF27A2E;
        else if (path.contains("milk")) content = 0xF2F2F2;
        else if (path.contains("powder_snow")) content = 0xD8F2FF;
        else if (path.contains("sulfur")) content = 0xE6D32E;
        else if (path.contains("pufferfish")) content = 0xE8C84A;
        else if (path.contains("tropical")) content = 0x4AB8D8;
        else if (path.contains("salmon")) content = 0xE87A6A;
        else if (path.contains("cod")) content = 0x9AA8B0;
        else if (path.contains("fish")) content = 0xE88A6A;
        else if (path.contains("axolotl")) content = 0xF29BB6;
        else if (path.contains("tadpole")) content = 0x8A9A5A;
        if (content >= 0) {
            fillEllipse(out, 8, 5, 4, 2, content);
            fillEllipse(out, 7, 4, 2, 1, lighten(content, 0.4f));
        } else {
            fillEllipse(out, 8, 5, 4, 2, 0x3A3E46);
        }
        return out;
    }

    public static int[] drawBottleItem(String path, int[] raw) {
        int[] out = new int[SIZE * SIZE];
        boolean splash = path.contains("splash");
        boolean lingering = path.contains("lingering");
        int liquid;
        if (path.contains("ominous")) liquid = 0x3A5A4A;
        else if (path.contains("water")) liquid = 0x3A9AD8;
        else if (path.contains("heal")) liquid = 0xE85A7A;
        else if (path.contains("poison")) liquid = 0x6EBA3A;
        else if (path.contains("regen")) liquid = 0xF29BB6;
        else if (path.contains("swift")) liquid = 0x5AD8E8;
        else if (path.contains("strength")) liquid = 0xC93B3B;
        else if (path.contains("night")) liquid = 0x3A3A8A;
        else if (path.contains("fire")) liquid = 0xF27A2E;
        else if (path.contains("honey")) liquid = 0xF2B83A;
        else if (path.contains("experience") || path.contains("enchant")) liquid = 0x8AE84A;
        else if (path.contains("dragon")) liquid = 0xD85AE8;
        else if (path.equals("glass_bottle")) liquid = -1;
        else liquid = 0xB85AE8;
        // 瓶子的轮廓。
        fillRect(out, 6, 4, 10, 14, 0xD8F0F8);
        fillPoly(out, new int[] {6, 4, 8, 1, 10, 4}, 0xE8F8FF);
        fillRect(out, 6, 1, 10, 3, 0x8A6A43);
        strokeRect(out, 6, 4, 10, 14, 0x6A8A9A);
        line(out, 7, 5, 7, 13, 0xFFFFFF);
        if (liquid >= 0) {
            fillRect(out, 7, 8, 10, 13, liquid);
            line(out, 7, 8, 9, 8, lighten(liquid, 0.4f));
            set(out, 8, 10, lighten(liquid, 0.6f));
        } else {
            fillRect(out, 7, 7, 10, 13, 0xBFE6F0);
        }
        if (path.contains("ominous")) {
            fillRect(out, 7, 8, 10, 13, 0x2E3A36);
            fillRect(out, 7, 10, 9, 12, 0x8AE85A);
            set(out, 8, 9, 0xE8FFB0);
            set(out, 6, 3, 0x8AE85A);
            set(out, 10, 12, 0x4A9A5A);
        }
        if (splash) {
            fillRect(out, 2, 5, 5, 6, liquid >= 0 ? liquid : 0x8AE84A);
            fillRect(out, 11, 5, 14, 6, liquid >= 0 ? liquid : 0x8AE84A);
            set(out, 3, 4, lighten(liquid >= 0 ? liquid : 0x8AE84A, 0.4f));
            set(out, 12, 4, lighten(liquid >= 0 ? liquid : 0x8AE84A, 0.4f));
        }
        if (lingering) {
            int glow = liquid >= 0 ? lighten(liquid, 0.25f) : 0x8AE84A;
            fillRect(out, 5, 5, 11, 6, glow);
            fillRect(out, 4, 6, 6, 7, glow);
            fillRect(out, 10, 6, 12, 7, glow);
            set(out, 7, 4, 0xFFFFFF);
            set(out, 9, 4, 0xFFFFFF);
            set(out, 8, 15, glow);
        }
        return out;
    }

    public static int[] drawSeedsItem(String path, int[] raw) {
        int[] out = new int[SIZE * SIZE];
        if (path.contains("cocoa")) {
            for (int[] bean : new int[][] {{5, 6}, {10, 5}, {8, 10}}) {
                fillEllipse(out, bean[0], bean[1], 2, 3, 0x6A4428);
                line(out, bean[0], bean[1] - 2, bean[0], bean[1] + 2, 0x9A6A42);
                set(out, bean[0] - 1, bean[1] - 1, 0xC89A6A);
            }
            return out;
        }
        if (path.contains("pitcher_pod")) {
            fillPoly(out, new int[] {8, 1, 12, 5, 11, 12, 8, 15, 5, 12, 4, 5}, 0x7A9A5A);
            fillPoly(out, new int[] {8, 2, 10, 6, 8, 10, 6, 6}, 0xB8D08A);
            line(out, 8, 3, 8, 13, 0xE8F2C8);
            set(out, 7, 4, 0xFFFFFF);
            return out;
        }
        int color = path.contains("beetroot") ? 0x8A3A3A : path.contains("melon") ? 0xE8D8A0
                : path.contains("pumpkin") ? 0xD8C88A : path.contains("wheat") ? 0xC8A85A
                : path.contains("torchflower") ? 0x5A4A3A : 0x8A9A4A;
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
        int bowl = 0x9A6A3A;
        fillPoly(out, new int[] {2, 8, 14, 8, 11, 14, 5, 14}, bowl);
        fillRect(out, 2, 7, 14, 9, lighten(bowl, 0.3f));
        line(out, 3, 9, 5, 13, lighten(bowl, 0.2f));
        if (path.equals("bowl")) {
            fillPoly(out, new int[] {3, 7, 4, 8, 12, 8, 13, 7}, 0x5A3A1E);
            fillRect(out, 4, 8, 12, 9, 0x3A2414);
            line(out, 3, 6, 12, 6, lighten(bowl, 0.45f));
            return out;
        }
        int soup = path.contains("beetroot") ? 0xA83A4A : path.contains("mushroom") ? 0xC8A06A
                : path.contains("rabbit") ? 0xB8763A : path.contains("suspicious") ? 0x7A9A4A : 0xD8A04A;
        fillEllipse(out, 8, 8, 5, 2, soup);
        set(out, 6, 7, lighten(soup, 0.4f));
        set(out, 10, 8, darken(soup, 0.3f));
        return out;
    }


    public static int[] drawHoneycombItem(String path, int[] raw) {
        int[] out = new int[SIZE * SIZE];
        int honey = 0xE8A93C;
        int light = 0xFFD86A;
        int dark = 0xA86A1A;
        int[][] cells = {{5, 4}, {9, 4}, {7, 7}, {11, 7}, {5, 8}, {9, 10}, {6, 12}, {10, 12}};
        for (int[] c : cells) {
            fillCircle(out, c[0], c[1], 2, honey);
            set(out, c[0] - 1, c[1] - 1, light);
            set(out, c[0] + 1, c[1] + 1, dark);
        }
        set(out, 7, 5, 0xFFFFFF);
        return out;
    }


}
