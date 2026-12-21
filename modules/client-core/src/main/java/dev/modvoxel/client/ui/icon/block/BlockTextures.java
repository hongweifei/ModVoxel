package dev.modvoxel.client.ui.icon.block;

import dev.modvoxel.client.ui.icon.IconPaletteData;

import java.util.Set;

import static dev.modvoxel.client.ui.icon.IconPixelOps.*;
import static dev.modvoxel.client.ui.icon.block.BlockObjectTextures.*;
import static dev.modvoxel.client.ui.icon.block.BlockAux.*;

/** 材料表面纹理（木材、石头、矿石、羊毛、玻璃、铜……）。 */
public final class BlockTextures {
    private BlockTextures() {
    }

    public static int[] sideTexture(BlockStyle st) {
        return faceTexture(st, st.sideRaw, false);
    }

    public static int[] topTexture(BlockStyle st) {
        return faceTexture(st, st.topRaw != null ? st.topRaw : st.sideRaw, true);
    }

    public static int[] faceTexture(BlockStyle st, int[] raw, boolean top) {
        int[] tex = new int[SIZE * SIZE];
        int base = st.base;
        float blend = st.colored ? 0.78f : 0.42f;
        for (int i = 0; i < tex.length; i++) {
            int rawColor = raw != null && (raw[i] >>> 24) != 0 ? raw[i] : base;
            int color = mix(rawColor & RGB_MASK, base, blend);
            if (raw == null) {
                float n = noise(st.seed, i & 15, i >> 4);
                color = mix(color, n > 0.5f ? lighten(base, 0.18f) : darken(base, 0.18f), Math.abs(n - 0.5f) * 0.8f);
            }
            tex[i] = OPAQUE_ALPHA | color;
        }
        String p = st.path;
        Set<String> t = st.tokens;
        if (isLogPath(p)) {
            if (top) {
                drawLogRings(tex, st.wood >= 0 ? st.wood : woodLogDefault());
            } else {
                drawBark(tex, st.wood >= 0 ? st.wood : woodLogDefault(), st.seed);
            }
        } else if (isLeavesPath(p)) {
            drawLeaves(tex, st.leaves, st.seed);
        } else if (p.contains("grass_block") || p.contains("mycelium") || p.contains("podzol")) {
            int tint = grassTint(p.contains("mycelium") ? "mycelium"
                    : p.contains("podzol") ? "podzol" : "grass");
            if (top) {
                drawGrassTop(tex, tint, st.seed);
            } else {
                drawGrassSide(tex, tint, st.seed);
            }
        } else if (p.contains("planks") || p.contains("mosaic") || p.contains("shelf")) {
            drawPlanks(tex, st.wood >= 0 ? st.wood : woodPlanksDefault(), st.seed, p.contains("mosaic"));
        } else if (p.contains("brick") || p.contains("bricks")) {
            drawBricks(tex, base, st.seed, p.contains("nether"));
        } else if (t.contains("tiles") || p.contains("tile")) {
            drawTiles(tex, base, 4);
        } else if (p.contains("pillar")) {
            drawPillar(tex, base, top);
        } else if (p.contains("chiseled")) {
            drawChiseled(tex, base);
        } else if (t.contains("polished") || t.contains("smooth")) {
            addPolish(tex);
        } else if (p.contains("glass") && !p.contains("glass_pane")) {
            drawGlass(tex, base, st.colored);
        } else if (isWoolPath(p)) {
            drawWool(tex, base, st.seed);
        } else if (p.contains("concrete")) {
            drawConcrete(tex, base, st.seed);
        } else if (p.contains("terracotta")) {
            drawTerracotta(tex, base, p.contains("glazed"));
        } else if (t.contains("ore")) {
            drawOre(tex, st);
        } else if (p.contains("raw_") && p.contains("block")) {
            drawRawBlock(tex, st);
        } else if (isMineralBlock(p)) {
            drawMineral(tex, base, st, top);
        } else if (p.contains("copper")) {
            drawCopper(tex, base, st);
        } else if (p.contains("pumpkin")) {
            drawPumpkin(tex, p.contains("jack") ? lighten(base, 0.18f)
                    : p.contains("carved") ? lighten(base, 0.10f) : base, top,
                    p.contains("carved") || p.contains("jack"), p.contains("jack"));
        } else if (p.contains("melon")) {
            drawMelon(tex, base, top);
        } else if (p.contains("cactus")) {
            drawCactusTex(tex, base, top);
        } else if (p.contains("bookshelf")) {
            if (top) {
                drawPlanks(tex, st.wood >= 0 ? st.wood : woodPlanksDefault(), st.seed, false);
            } else {
                drawBookshelf(tex, base, st.wood >= 0 ? st.wood : woodPlanksDefault());
            }
        } else if (p.contains("crafting_table")) {
            if (top) {
                drawCraftingTop(tex, st.wood >= 0 ? st.wood : woodPlanksDefault());
            } else {
                drawCraftingSide(tex, st);
            }
        } else if (p.contains("furnace") || p.contains("smoker")) {
            if (top) {
                drawStoneNoise(tex, base, st.seed);
            }
        } else if (p.contains("sculk")) {
            drawSculk(tex, base, st, top);
        } else if (p.contains("target")) {
            drawTarget(tex, base, top);
        } else if (p.contains("spawner")) {
            drawSpawner(tex, base, st.seed, p.contains("trial"));
        } else if (p.contains("beacon")) {
            drawBeacon(tex, base, top);
        } else if (p.contains("daylight_detector")) {
            drawDaylight(tex, base, top);
        } else if (p.contains("beehive") || p.contains("bee_nest")) {
            drawBeehive(tex, base, top);
        } else if (p.contains("barrel")) {
            drawBarrel(tex, base, top);
        } else if (p.contains("composter")) {
            drawComposter(tex, base);
        } else if (p.contains("note_block") || p.contains("jukebox")) {
            drawJukebox(tex, base, top, p.contains("jukebox"));
        } else if (p.contains("piston")) {
            drawPiston(tex, base, top);
        } else if (p.contains("observer")) {
            drawObserver(tex, base, top);
        } else if (p.contains("dispenser") || p.contains("dropper")) {
            drawDispenser(tex, base, top);
        } else if (p.contains("enchanting_table")) {
            drawEnchanting(tex, base, top);
        } else if (p.contains("end_portal_frame")) {
            drawPortalFrame(tex, base, top);
        } else if (p.contains("respawn_anchor")) {
            drawRespawnAnchor(tex, base, top);
        } else if (p.contains("sea_lantern")) {
            drawSeaLantern(tex, base);
        } else if (p.contains("glowstone")) {
            drawGlowstone(tex, base, st.seed);
        } else if (p.contains("hay")) {
            drawHay(tex, base, top);
        } else if (p.contains("sponge")) {
            drawSponge(tex, base, st.seed);
        }
        return tex;
    }


    public static void drawLogRings(int[] tex, int wood) {
        int light = lighten(wood, 0.3f);
        int dark = darken(wood, 0.35f);
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                float dx = (x - 7.5f) / 7.0f;
                float dy = (y - 7.5f) / 7.0f;
                float r = (float) Math.sqrt(dx * dx + dy * dy);
                int color = r > 0.88f ? dark : r > 0.64f ? wood : r > 0.4f ? light : wood;
                if (r < 0.16f) {
                    color = dark;
                }
                tex[y * SIZE + x] = OPAQUE_ALPHA | color;
            }
        }
    }

    public static void drawBark(int[] tex, int wood, long seed) {
        int light = lighten(wood, 0.26f);
        int dark = darken(wood, 0.38f);
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                float n = noise(seed, x / 2, y);
                int color = (x % 3 == 0) ? dark : (x % 3 == 1 ? wood : light);
                if (n > 0.72f) {
                    color = dark;
                }
                tex[y * SIZE + x] = OPAQUE_ALPHA | color;
            }
        }
    }

    public static void drawLeaves(int[] tex, int[] palette, long seed) {
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                float n = noise(seed, x, y);
                int color = n > 0.66f ? palette[2] : n < 0.3f ? palette[1] : palette[0];
                if ((x * 3 + y * 5 + (int) (seed & 7)) % 11 == 0) {
                    color = palette[1];
                }
                tex[y * SIZE + x] = OPAQUE_ALPHA | color;
            }
        }
    }

    public static void drawGrassTop(int[] tex, int green, long seed) {
        int light = lighten(green, 0.25f);
        int dark = darken(green, 0.3f);
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                float n = noise(seed, x, y);
                tex[y * SIZE + x] = OPAQUE_ALPHA | (n > 0.62f ? light : n < 0.34f ? dark : green);
            }
        }
    }

    public static void drawGrassSide(int[] tex, int green, long seed) {
        int dirt = grassTint("dirt");
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                float n = noise(seed, x, y);
                int c = n > 0.55f ? lighten(dirt, 0.2f) : n < 0.35f ? darken(dirt, 0.2f) : dirt;
                if (y < 3 || (y == 3 && ((x * 5 + (int) seed) % 3 != 0))) {
                    c = (x + y) % 3 == 0 ? lighten(green, 0.2f) : green;
                }
                tex[y * SIZE + x] = OPAQUE_ALPHA | c;
            }
        }
    }

    public static void drawPlanks(int[] tex, int wood, long seed, boolean mosaic) {
        int light = lighten(wood, 0.22f);
        int dark = darken(wood, 0.36f);
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                int color = wood;
                if (mosaic) {
                    color = ((x / 4 + y / 4) % 2 == 0) ? wood : lighten(wood, 0.18f);
                } else {
                    if (y % 4 == 0) {
                        color = dark;
                    } else if (y % 4 == 1) {
                        color = light;
                    }
                    if ((x + (y / 4) * 5) % 8 == 0) {
                        color = dark;
                    }
                }
                float n = noise(seed, x, y);
                if (n > 0.82f) {
                    color = darken(color, 0.15f);
                }
                tex[y * SIZE + x] = OPAQUE_ALPHA | color;
            }
        }
    }

    public static void drawBricks(int[] tex, int base, long seed, boolean nether) {
        int light = lighten(base, 0.2f);
        int dark = darken(base, 0.4f);
        int mortar = darken(base, 0.55f);
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                boolean row = y % 4 == 0;
                boolean joint = (y / 4 % 2 == 0) ? (x % 8 == 0) : (x % 8 == 4);
                int color = row || joint ? mortar : (y % 4 == 1 ? light : base);
                if (noise(seed, x, y) > 0.8f) {
                    color = darken(color, 0.15f);
                }
                tex[y * SIZE + x] = OPAQUE_ALPHA | color;
            }
        }
    }

    public static void drawTiles(int[] tex, int base, int step) {
        int dark = darken(base, 0.42f);
        int light = lighten(base, 0.22f);
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                int color = base;
                if (x % step == 0 || y % step == 0) {
                    color = dark;
                } else if (x % step == 1 || y % step == 1) {
                    color = light;
                }
                tex[y * SIZE + x] = OPAQUE_ALPHA | color;
            }
        }
    }

    public static void drawPillar(int[] tex, int base, boolean top) {
        int dark = darken(base, 0.38f);
        int light = lighten(base, 0.24f);
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                if (top) {
                    float dx = (x - 7.5f) / 7.5f;
                    float dy = (y - 7.5f) / 7.5f;
                    float r = (float) Math.sqrt(dx * dx + dy * dy);
                    tex[y * SIZE + x] = OPAQUE_ALPHA | (r > 0.75f ? dark : r < 0.35f ? light : base);
                } else {
                    int color = (x % 4 == 0) ? dark : (x % 4 == 1 ? light : base);
                    tex[y * SIZE + x] = OPAQUE_ALPHA | color;
                }
            }
        }
    }

    public static void drawChiseled(int[] tex, int base) {
        int dark = darken(base, 0.42f);
        int light = lighten(base, 0.28f);
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                int color = base;
                if (x == 3 || x == 12 || y == 3 || y == 12) {
                    color = dark;
                } else if (x == 4 || x == 11 || y == 4 || y == 11) {
                    color = light;
                } else if ((x == 7 || x == 8) && y >= 6 && y <= 9 || (y == 7 || y == 8) && x >= 6 && x <= 9) {
                    color = lighten(base, 0.34f);
                }
                tex[y * SIZE + x] = OPAQUE_ALPHA | color;
            }
        }
    }

    public static void addPolish(int[] tex) {
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                if ((x + y) % 7 == 0) {
                    int c = tex[y * SIZE + x] & RGB_MASK;
                    tex[y * SIZE + x] = OPAQUE_ALPHA | lighten(c, 0.28f);
                } else if ((x - y + 16) % 9 == 0) {
                    int c = tex[y * SIZE + x] & RGB_MASK;
                    tex[y * SIZE + x] = OPAQUE_ALPHA | darken(c, 0.18f);
                }
            }
        }
    }

    public static void drawGlass(int[] tex, int base, boolean colored) {
        int frame = colored ? lighten(base, 0.35f) : IconPaletteData.color("block.BlockTextures.drawGlass.frameColored");
        int dark = darken(base, 0.3f);
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                int color = colored ? base : IconPaletteData.color("block.BlockTextures.drawGlass.colorColored");
                if (x == 0 || y == 0 || x == SIZE - 1 || y == SIZE - 1) {
                    color = frame;
                } else if (x == 1 || y == 1) {
                    color = lighten(base, 0.32f);
                } else if (x - y == 2 || x - y == 3 || x - y == -7) {
                    color = IconPaletteData.color("shared.white");
                } else if (x - y == -3) {
                    color = dark;
                }
                tex[y * SIZE + x] = OPAQUE_ALPHA | color;
            }
        }
    }

    public static void drawWool(int[] tex, int base, long seed) {
        int light = lighten(base, 0.26f);
        int dark = darken(base, 0.26f);
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                float n = noise(seed, x, y);
                int color = n > 0.62f ? light : n < 0.36f ? dark : base;
                if ((x + y * 2) % 4 == 0) {
                    color = darken(color, 0.1f);
                }
                tex[y * SIZE + x] = OPAQUE_ALPHA | color;
            }
        }
    }

    public static void drawConcrete(int[] tex, int base, long seed) {
        int light = lighten(base, 0.12f);
        int dark = darken(base, 0.16f);
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                float n = noise(seed, x, y);
                tex[y * SIZE + x] = OPAQUE_ALPHA | (n > 0.7f ? light : n < 0.28f ? dark : base);
            }
        }
    }

    public static void drawTerracotta(int[] tex, int base, boolean glazed) {
        int light = lighten(base, 0.22f);
        int dark = darken(base, 0.28f);
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                int color = base;
                if (glazed) {
                    color = ((x / 4 + y / 4) % 2 == 0) ? lighten(base, 0.18f) : darken(base, 0.18f);
                    if ((x + y) % 5 == 0) {
                        color = lighten(base, 0.45f);
                    }
                } else {
                    if (y % 5 == 0) color = light;
                    else if (y % 5 == 2) color = dark;
                    if ((x * 3 + y * 5) % 13 == 0) color = darken(color, 0.2f);
                }
                tex[y * SIZE + x] = OPAQUE_ALPHA | color;
            }
        }
    }

    public static void drawOre(int[] tex, BlockStyle st) {
        String p = st.path;
        int stone = p.contains("deepslate") ? IconPaletteData.color("shared.draworeStoneDeepslate") : p.contains("nether") ? IconPaletteData.color("block.BlockTextures.drawOre.stoneNether") : IconPaletteData.color("shared.draworeStoneNether");
        int light = lighten(stone, 0.22f);
        int dark = darken(stone, 0.3f);
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                float n = noise(st.seed, x, y);
                tex[y * SIZE + x] = OPAQUE_ALPHA | (n > 0.62f ? light : n < 0.36f ? dark : stone);
            }
        }
        int ore = oreColor(p);
        int oreLight = lighten(ore, 0.45f);
        int oreDark = darken(ore, 0.35f);
        int[][] blobs = {{4, 4}, {10, 3}, {7, 7}, {12, 9}, {4, 11}, {9, 12}};
        for (int i = 0; i < blobs.length; i++) {
            int bx = blobs[i][0];
            int by = blobs[i][1];
            fillRect(tex, bx, by, bx + 2, by + 2, ore);
            set(tex, bx, by, oreLight);
            set(tex, bx + 1, by + 1, oreDark);
            if (i % 2 == 0) {
                set(tex, bx + 2, by, ore);
            }
        }
    }

    public static void drawRawBlock(int[] tex, BlockStyle st) {
        int metal = st.path.contains("copper") ? IconPaletteData.color("shared.drawrawblockMetalCopper") : st.path.contains("gold") ? IconPaletteData.color("shared.lanternGold") : IconPaletteData.color("block.BlockTextures.drawRawBlock.metalGold");
        int base = IconPaletteData.color("block.BlockTextures.drawRawBlock.baseGold");
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                float n = noise(st.seed, x, y);
                tex[y * SIZE + x] = OPAQUE_ALPHA | (n > 0.55f ? lighten(base, 0.18f) : darken(base, 0.18f));
            }
        }
        for (int[] p : new int[][] {{4, 4}, {10, 3}, {7, 8}, {12, 10}, {4, 11}}) {
            fillCircle(tex, p[0], p[1], 2, metal);
            set(tex, p[0] - 1, p[1] - 1, lighten(metal, 0.45f));
            set(tex, p[0] + 1, p[1] + 1, darken(metal, 0.35f));
        }
    }

    public static void drawMineral(int[] tex, int base, BlockStyle st, boolean top) {
        int light = lighten(base, 0.36f);
        int dark = darken(base, 0.38f);
        String p = st.path;
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                int color = base;
                if (x == 0 || y == 0 || x == SIZE - 1 || y == SIZE - 1) {
                    color = dark;
                } else if (x == 1 || y == 1) {
                    color = light;
                }
                if (p.contains("diamond") || p.contains("emerald") || p.contains("amethyst")
                        || p.contains("quartz")) {
                    if ((x + y) % 4 == 0) color = lighten(base, 0.45f);
                    if ((x - y + 16) % 5 == 0) color = dark;
                } else if (p.contains("redstone") || p.contains("coal") || p.contains("lapis_")) {
                    if ((x * 3 + y * 5) % 7 == 0) color = lighten(base, 0.28f);
                    if ((x + y * 2) % 6 == 0) color = darken(base, 0.25f);
                } else {
                    if (x % 4 == 0 || y % 4 == 0) color = darken(base, 0.25f);
                    if (x % 4 == 1 || y % 4 == 1) color = lighten(base, 0.2f);
                }
                tex[y * SIZE + x] = OPAQUE_ALPHA | color;
            }
        }
    }

    public static void drawCopper(int[] tex, int base, BlockStyle st) {
        int light = lighten(base, 0.28f);
        int dark = darken(base, 0.35f);
        int patina = st.path.contains("oxidized") ? IconPaletteData.color("block.BlockTextures.drawCopper.patinaOxidized") : st.path.contains("weathered")
                || st.path.contains("exposed") ? IconPaletteData.color("block.BlockTextures.drawCopper.exposed") : 0;
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                int color = base;
                if (x == 0 || y == 0 || x == SIZE - 1 || y == SIZE - 1) color = dark;
                else if (x == 1 || y == 1) color = light;
                if (patina != 0 && noise(st.seed, x, y) > 0.68f) {
                    color = mix(color, patina, 0.55f);
                }
                if (st.path.contains("waxed") && y == 2) color = lighten(base, 0.4f);
                tex[y * SIZE + x] = OPAQUE_ALPHA | color;
            }
        }
        if (st.path.contains("grate")) {
            for (int y = 0; y < SIZE; y++) {
                for (int x = 0; x < SIZE; x++) {
                    if (x % 4 == 0 || y % 4 == 0) tex[y * SIZE + x] = OPAQUE_ALPHA | dark;
                }
            }
        } else if (st.path.contains("bulb")) {
            fillCircle(tex, 8, 8, 4, lighten(base, 0.35f));
            fillCircle(tex, 7, 7, 2, IconPaletteData.color("block.BlockTextures.drawCopper.bulb"));
        }
    }


}
