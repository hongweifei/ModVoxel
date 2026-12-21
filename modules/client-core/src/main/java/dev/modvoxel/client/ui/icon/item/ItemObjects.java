package dev.modvoxel.client.ui.icon.item;

import static dev.modvoxel.client.ui.icon.IconPixelOps.*;

/** 实用物品、运输、纸张、设备配件和后备产物。 */
public final class ItemObjects {
    private ItemObjects() {
    }

    public static int[] drawDiscItem(String path, int[] raw) {
        int[] out = new int[SIZE * SIZE];
        int hash = path.hashCode();
        int disc = 0x24262E;
        int rim = 0x4A4E5A;
        int label = discColor(path);
        fillCircle(out, 8, 8, 6, rim);
        fillCircle(out, 8, 8, 5, disc);
        fillCircle(out, 8, 8, 2, label);
        set(out, 8, 8, 0x1A1A1E);
        for (int x = 4; x <= 11; x++) {
            if ((x + 2) % 3 == 0) {
                set(out, x, 4, 0x8A8E9A);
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
        line(out, 5, 4, 10, 3, 0x9A9EAA);
        set(out, 6, 5, 0xFFFFFF);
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
            int cover = knowledge ? 0x3A6A4A : writable ? 0x8A5A3A : written ? 0x3A5A8A
                    : enchanted ? 0x6A3A9A : path.contains("red") ? 0xA83A3A : 0x7A4A2E;
            fillRect(out, 3, 2, 13, 14, cover);
            fillRect(out, 4, 3, 12, 13, lighten(cover, 0.15f));
            fillRect(out, 3, 3, 4, 14, darken(cover, 0.35f));
            fillRect(out, 5, 4, 11, 5, 0xF2EEE2);
            fillRect(out, 5, 12, 11, 13, 0xF2EEE2);
            fillRect(out, 7, 5, 9, 12, (knowledge || writable) ? 0xE8C24A : 0xF2C94C);
            if (knowledge) {
                fillCircle(out, 8, 8, 2, 0xF2D46A);
                set(out, 8, 8, 0x1A3A2A);
            } else if (writable) {
                line(out, 2, 13, 13, 3, 0xE8D8B0);
                fillPoly(out, new int[] {4, 12, 2, 15, 6, 14}, 0xF2EEE2);
            } else if (written) {
                fillRect(out, 10, 2, 13, 4, 0xC93B3B);
                line(out, 6, 7, 10, 7, 0x3A4A5A);
                line(out, 6, 9, 10, 9, 0x3A4A5A);
            } else if (enchanted) {
                set(out, 9, 6, 0xE8A8FF);
                set(out, 6, 9, 0xE8A8FF);
                set(out, 8, 10, 0xFFFFFF);
            }
            return out;
        }
        if (path.contains("map")) {
            int hash = path.hashCode();
            int paper = mix(0xD8C08A, hashColor(path), 0.24f);
            int land = mix(0x8AB86A, hashColor(path + "#land"), 0.34f);
            int water = mix(0x6AA8C8, hashColor(path + "#water"), 0.25f);
            fillPoly(out, new int[] {2, 3, 13, 2, 14, 12, 3, 14}, paper);
            fillPoly(out, new int[] {2, 3, 13, 2, 14, 12, 3, 14}, 0);
            fillPoly(out, new int[] {2, 3, 13, 2, 14, 12, 3, 14}, paper);
            int ox = Math.floorMod(hash >>> 4, 3);
            int oy = Math.floorMod(hash >>> 7, 2);
            fillPoly(out, new int[] {4 + ox, 5 + oy, 8, 4, 10 + ox, 8, 6, 9}, land);
            fillPoly(out, new int[] {5, 10, 9 + ox, 9, 11, 12 - oy, 6, 12}, water);
            line(out, 7, 8, 12, 10, 0x8A6A4A);
            for (int mark = 0; mark < 2; mark++) {
                int mx = 5 + Math.floorMod(hash >>> (mark * 5 + 8), 7);
                int my = 5 + Math.floorMod(hash >>> (mark * 5 + 11), 6);
                set(out, mx, my, mark == 0 ? 0xC93B3B : 0xE8C24A);
            }
            return out;
        }
        int paper = 0xF2EEE2;
        fillPoly(out, new int[] {3, 2, 12, 2, 14, 4, 14, 14, 3, 14}, paper);
        fillPoly(out, new int[] {12, 2, 12, 4, 14, 4}, 0xD8D0C0);
        for (int y = 5; y <= 12; y += 2) {
            line(out, 5, y, 11, y, 0x8A8E96);
        }
        return out;
    }

    public static int[] drawCompassItem(String path, int[] raw) {
        int[] out = new int[SIZE * SIZE];
        boolean clock = path.contains("clock");
        boolean recovery = path.contains("recovery");
        int metal = clock ? 0xD8B84A : recovery ? 0x4A6A6A : 0x9AA0A8;
        fillCircle(out, 8, 8, 6, darken(metal, 0.4f));
        fillCircle(out, 8, 8, 5, metal);
        fillCircle(out, 8, 8, 4, clock ? 0x2A2A30 : recovery ? 0x1A3A3A : 0x1E3A4A);
        if (clock) {
            line(out, 8, 8, 8, 5, 0xF2F2F2);
            line(out, 8, 8, 11, 9, 0xF2F2F2);
            set(out, 8, 8, 0xF2C94C);
        } else if (recovery) {
            fillPoly(out, new int[] {8, 4, 10, 8, 8, 11, 6, 8}, 0x4AD6C8);
            line(out, 8, 5, 8, 10, 0xD8FFFF);
            fillCircle(out, 8, 8, 1, 0xEAFFF8);
            set(out, 5, 4, 0xFFFFFF);
            set(out, 10, 10, 0x8AE8D8);
        } else {
            fillPoly(out, new int[] {8, 4, 10, 8, 8, 11, 6, 8}, 0xC93B3B);
            line(out, 8, 5, 8, 10, 0xF2F2F2);
            set(out, 8, 8, 0xF2C94C);
        }
        set(out, 5, 4, 0xFFFFFF);
        return out;
    }

    public static int[] drawBoatItem(String path, int[] raw) {
        int[] out = new int[SIZE * SIZE];
        int wood = path.contains("bamboo") ? 0xB6C46A : path.contains("cherry") ? 0xC98A8E
                : path.contains("acacia") ? 0xB56A3A : path.contains("birch") ? 0xD7C9A3
                : path.contains("dark_oak") ? 0x4A3524 : path.contains("jungle") ? 0xA57A4A
                : path.contains("mangrove") ? 0x8A3A2A : path.contains("pale_oak") ? 0xD8C8B0
                : path.contains("poplar") ? 0xB8A06A
                : path.contains("spruce") ? 0x6B4F32
                : path.contains("oak") ? 0x9C7A4B : 0x7A5A3A;
        fillPoly(out, new int[] {1, 7, 5, 11, 13, 11, 15, 7, 12, 9, 4, 9}, wood);
        fillPoly(out, new int[] {2, 7, 5, 6, 12, 6, 14, 7, 11, 8, 4, 8}, lighten(wood, 0.35f));
        fillPoly(out, new int[] {2, 8, 5, 12, 13, 12, 14, 8, 11, 10, 4, 10}, darken(wood, 0.3f));
        line(out, 4, 12, 2, 15, 0x7A5530);
        line(out, 12, 12, 14, 15, 0x7A5530);
        line(out, 7, 10, 8, 14, 0x7A5530);
        if (path.contains("chest")) {
            fillRect(out, 6, 5, 10, 8, 0x9A6A3A);
            fillRect(out, 7, 6, 9, 7, 0xE8C24A);
        }
        return out;
    }

    public static int[] drawMinecartItem(String path, int[] raw) {
        int[] out = new int[SIZE * SIZE];
        int metal = 0x8A9098;
        fillPoly(out, new int[] {2, 4, 14, 4, 12, 11, 4, 11}, metal);
        fillRect(out, 2, 3, 14, 5, lighten(metal, 0.35f));
        fillRect(out, 3, 5, 13, 6, darken(metal, 0.45f));
        strokeRect(out, 2, 4, 14, 11, darken(metal, 0.5f));
        fillCircle(out, 5, 12, 2, 0x3A3E46);
        fillCircle(out, 11, 12, 2, 0x3A3E46);
        set(out, 5, 12, 0xB8BEC6);
        set(out, 11, 12, 0xB8BEC6);
        if (path.contains("chest")) {
            fillRect(out, 5, 1, 11, 5, 0x9A6A3A);
            fillRect(out, 7, 2, 9, 4, 0xE8C24A);
        } else if (path.contains("hopper")) {
            fillPoly(out, new int[] {4, 1, 12, 1, 10, 4, 6, 4}, 0x5A5E66);
            fillRect(out, 5, 2, 11, 3, 0xB8BEC6);
            fillRect(out, 7, 3, 9, 5, 0x4A4E56);
        } else if (path.contains("furnace")) {
            fillRect(out, 5, 1, 11, 5, 0x6E737B);
            fillRect(out, 7, 2, 9, 4, 0xF27A2E);
        } else if (path.contains("command_block")) {
            fillRect(out, 5, 1, 11, 5, 0xD89A5A);
            fillRect(out, 6, 2, 10, 4, 0xFFF0D0);
            set(out, 7, 2, 0xC93B3B);
            set(out, 9, 3, 0x3A6AD8);
        } else if (path.contains("spawner")) {
            fillRect(out, 5, 1, 11, 5, 0x2A3038);
            set(out, 7, 2, 0x6AE8A0);
            set(out, 9, 3, 0xF2B84A);
            line(out, 5, 2, 11, 2, 0x5A6068);
        } else if (path.contains("tnt")) {
            fillRect(out, 5, 1, 11, 5, 0xC93B3B);
            fillRect(out, 7, 1, 9, 5, 0xF2EEE2);
        }
        return out;
    }


    public static int[] drawLeatherItem(String path, int[] raw) {
        int[] out = new int[SIZE * SIZE];
        if (path.contains("membrane")) {
            int color = 0x7A8A9A;
            fillPoly(out, new int[] {8, 1, 14, 6, 11, 14, 5, 12, 2, 6}, color);
            fillPoly(out, new int[] {8, 3, 11, 7, 9, 11, 6, 9, 4, 6}, lighten(color, 0.35f));
            line(out, 8, 2, 8, 12, 0xE8F2FF);
            line(out, 3, 7, 8, 9, 0x4A5A6A);
            line(out, 8, 9, 13, 7, 0x4A5A6A);
            set(out, 6, 5, 0xFFFFFF);
            return out;
        }
        if (path.contains("rabbit_hide")) {
            int color = 0xD8B89A;
            fillEllipse(out, 8, 8, 5, 4, color);
            fillEllipse(out, 8, 8, 3, 2, lighten(color, 0.3f));
            line(out, 4, 9, 12, 7, darken(color, 0.3f));
            set(out, 6, 6, 0xFFFFFF);
            return out;
        }
        int leather = 0xA86A3A;
        fillPoly(out, new int[] {3, 3, 8, 5, 13, 3, 14, 8, 11, 13, 6, 14, 2, 9}, leather);
        fillPoly(out, new int[] {5, 5, 8, 6, 11, 5, 12, 8, 10, 11, 6, 12, 4, 9}, lighten(leather, 0.28f));
        set(out, 6, 6, 0xFFFFFF);
        line(out, 9, 9, 12, 8, darken(leather, 0.3f));
        return out;
    }

    public static int[] drawFeatherItem(String path, int[] raw) {
        int[] out = new int[SIZE * SIZE];
        int feather = 0xE8EEF2;
        int light = 0xFFFFFF;
        int dark = 0x9AA8B8;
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
        int white = 0xE8E8E0;
        int shadow = 0xA8A8A0;
        line(out, 2, 12, 6, 4, white);
        line(out, 3, 13, 7, 5, shadow);
        line(out, 6, 4, 10, 12, white);
        line(out, 7, 5, 11, 13, shadow);
        line(out, 10, 12, 14, 5, white);
        line(out, 11, 13, 14, 7, shadow);
        line(out, 4, 8, 11, 8, white);
        set(out, 12, 4, 0xFFFFFF);
        return out;
    }

    public static int[] drawShellItem(String path, int[] raw) {
        int[] out = new int[SIZE * SIZE];
        boolean scute = path.contains("scute");
        int color = scute ? (path.contains("armadillo") ? 0xB88A5A : path.contains("turtle") ? 0x6E9A3A : 0x8AA05A)
                : path.contains("shulker") ? 0x8A4A9A : path.contains("nautilus") ? 0xE8DCC8 : 0xD8D0B8;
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
            set(out, 6, 5, 0xFFFFFF);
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
        int baseOuter = upgrade ? 0x4A3A4A : mix(0x6E737B, hashColor(path), 0.28f);
        int baseInner = mix(0x9AA0A8, hashColor(path + "#inner"), 0.25f);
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
            fillRect(out, 6, 12, 10, 13, 0xE8C24A);
        }
        set(out, 6, 4, 0xFFFFFF);
        return out;
    }

    public static int[] drawTagItem(String path, int[] raw) {
        int[] out = new int[SIZE * SIZE];
        line(out, 3, 3, 9, 9, 0xC8B08A);
        fillPoly(out, new int[] {7, 8, 14, 8, 14, 14, 8, 14}, 0xE8D8B0);
        fillRect(out, 9, 10, 13, 11, 0x6E4A2A);
        fillCircle(out, 9, 10, 1, 0x3A3E46);
        return out;
    }

    public static int[] drawLeadItem(String path, int[] raw) {
        int[] out = new int[SIZE * SIZE];
        int rope = 0xB88A5A;
        line(out, 2, 12, 6, 5, rope);
        line(out, 6, 5, 10, 12, rope);
        line(out, 10, 12, 14, 6, rope);
        line(out, 4, 13, 8, 7, darken(rope, 0.35f));
        line(out, 8, 7, 12, 13, darken(rope, 0.35f));
        fillCircle(out, 2, 12, 2, 0x8A8E96);
        fillCircle(out, 14, 6, 2, 0x8A8E96);
        return out;
    }

    public static int[] drawSaddleItem(String path, int[] raw) {
        int[] out = new int[SIZE * SIZE];
        int leather = 0x8A4A2A;
        fillPoly(out, new int[] {2, 6, 6, 3, 11, 4, 14, 8, 12, 12, 7, 10, 4, 12}, leather);
        fillPoly(out, new int[] {4, 6, 7, 4, 10, 5, 12, 8, 10, 10, 7, 8, 5, 9}, lighten(leather, 0.28f));
        fillRect(out, 8, 3, 10, 7, 0xE8C24A);
        line(out, 3, 9, 5, 12, darken(leather, 0.35f));
        line(out, 11, 10, 13, 8, darken(leather, 0.35f));
        return out;
    }


    public static int[] drawCushionItem(String path) {
        int[] out = new int[SIZE * SIZE];
        int color = colorForName(path);
        if (color < 0) color = 0xD8D0C0;
        int light = lighten(color, 0.32f);
        int dark = darken(color, 0.35f);
        fillPoly(out, new int[] {3, 6, 8, 4, 13, 6, 13, 11, 8, 13, 3, 11}, color);
        fillPoly(out, new int[] {4, 6, 8, 5, 12, 6, 12, 10, 8, 12, 4, 10}, lighten(color, 0.14f));
        strokeRect(out, 3, 6, 13, 11, dark);
        line(out, 5, 6, 11, 11, dark);
        line(out, 11, 6, 5, 11, dark);
        set(out, 8, 8, 0xF2D46A);
        set(out, 4, 7, 0xFFFFFF);
        set(out, 12, 10, dark);
        return out;
    }

    public static int[] drawHarnessItem(String path) {
        int[] out = new int[SIZE * SIZE];
        int color = colorForName(path);
        if (color < 0) color = 0x8A5A3A;
        int light = lighten(color, 0.3f);
        int dark = darken(color, 0.35f);
        fillEllipse(out, 8, 8, 6, 4, color);
        fillEllipse(out, 8, 8, 4, 2, 0x1A1E24);
        strokeRect(out, 2, 4, 14, 12, dark);
        line(out, 3, 5, 13, 5, light);
        fillRect(out, 6, 1, 10, 4, color);
        fillRect(out, 7, 2, 9, 3, 0xF2C94C);
        line(out, 8, 4, 8, 13, dark);
        fillRect(out, 7, 8, 9, 11, 0xF2C94C);
        set(out, 3, 6, 0xFFFFFF);
        return out;
    }

    public static int[] drawBundleItem(String path) {
        int[] out = new int[SIZE * SIZE];
        int color = colorForName(path);
        if (color < 0) color = 0xB88A5A;
        int light = lighten(color, 0.28f);
        int dark = darken(color, 0.36f);
        fillPoly(out, new int[] {4, 6, 12, 6, 14, 11, 12, 14, 4, 14, 2, 11}, color);
        fillEllipse(out, 8, 8, 5, 3, lighten(color, 0.14f));
        line(out, 3, 7, 13, 7, dark);
        fillPoly(out, new int[] {5, 5, 8, 3, 11, 5, 9, 7, 7, 7}, color);
        line(out, 7, 5, 5, 2, 0xD8C8A0);
        line(out, 9, 5, 11, 2, 0xD8C8A0);
        fillRect(out, 7, 7, 9, 9, 0xE8C24A);
        line(out, 4, 9, 4, 12, light);
        set(out, 5, 10, 0xFFFFFF);
        return out;
    }

    public static int[] drawSherdItem(String path) {
        int[] out = new int[SIZE * SIZE];
        int hash = path.hashCode();
        int clay = ((hash & 1) == 0) ? 0xC88A5A : 0xB87A4E;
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
            set(out, 8, 8, 0x1A1A1E);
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
        set(out, 6, 4, 0xFFFFFF);
        return out;
    }

    public static int[] drawGoatHornItem(String path) {
        int[] out = new int[SIZE * SIZE];
        int horn = 0x8A7A6A;
        int light = lighten(horn, 0.3f);
        int dark = darken(horn, 0.35f);
        fillPoly(out, new int[] {2, 11, 4, 6, 8, 3, 13, 2, 14, 5, 10, 7, 8, 10, 5, 14}, horn);
        fillPoly(out, new int[] {3, 11, 5, 7, 9, 4, 12, 3, 10, 6, 7, 9, 5, 13}, light);
        for (int i = 0; i < 4; i++) {
            line(out, 5 + i * 2, 11 - i * 2, 7 + i * 2, 12 - i * 2, dark);
        }
        fillCircle(out, 13, 3, 1, 0xE8C24A);
        set(out, 4, 9, 0xFFFFFF);
        return out;
    }

    public static int[] drawArmorStandItem(String path) {
        int[] out = new int[SIZE * SIZE];
        int wood = 0xA47A4B;
        int light = lighten(wood, 0.3f);
        int dark = darken(wood, 0.38f);
        fillRect(out, 7, 3, 9, 14, wood);
        fillRect(out, 4, 5, 12, 7, wood);
        line(out, 5, 5, 11, 5, light);
        fillRect(out, 3, 13, 13, 15, dark);
        fillRect(out, 6, 1, 10, 4, lighten(wood, 0.18f));
        line(out, 7, 2, 9, 2, 0xE8D8B8);
        line(out, 8, 3, 8, 13, light);
        set(out, 4, 6, 0xF2C94C);
        set(out, 12, 6, 0xF2C94C);
        return out;
    }


    public static int[] drawKeyItem(String path) {
        int[] out = new int[SIZE * SIZE];
        boolean ominous = path.contains("ominous");
        int metal = ominous ? 0x4A3A5A : 0xE8C24A;
        int light = lighten(metal, 0.38f);
        int dark = darken(metal, 0.38f);
        fillCircle(out, 5, 5, 3, metal);
        fillCircle(out, 5, 5, 1, 0x1A1E24);
        line(out, 7, 7, 13, 13, metal);
        line(out, 8, 7, 13, 12, light);
        fillRect(out, 10, 11, 12, 13, metal);
        fillRect(out, 12, 9, 14, 11, metal);
        set(out, 4, 4, 0xFFFFFF);
        if (ominous) {
            set(out, 11, 12, 0x8AE85A);
            set(out, 4, 5, 0x8AE85A);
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
        set(out, 7, 4, 0xFFFFFF);
        return out;
    }


}
