package dev.modvoxel.client.world;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Block;
import dev.modvoxel.client.world.SemanticTiles.Variant;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static dev.modvoxel.client.world.SemanticTileCanvas.SIZE;

/** 红石与自动化方块及其开关/功率/伸缩状态变体的确定性程序贴图。 */
final class SemanticRedstonePainters {

    private SemanticRedstonePainters() {
    }

    static boolean isRedstonePath(String path) {
        String p = path.toLowerCase(Locale.ROOT);
        if (p.endsWith("_ore")) {
            return false;
        }
        return switch (p) {
            case "redstone_wire", "redstone_torch", "redstone_wall_torch", "redstone_lamp",
                    "redstone_block", "lever", "repeater", "comparator", "dispenser", "dropper",
                    "hopper", "observer", "piston", "sticky_piston", "piston_head", "moving_piston",
                    "daylight_detector", "tripwire", "tripwire_hook", "tnt", "rail", "powered_rail",
                    "detector_rail", "activator_rail" -> true;
            default -> p.endsWith("_pressure_plate") || p.endsWith("_button");
        };
    }

    static void drawMain(SemanticTileCanvas canvas, ResourceLocation id, Block block) {
        String path = id.path().toLowerCase(Locale.ROOT);
        switch (path) {
            case "redstone_wire" -> drawWire(canvas, 0);
            case "redstone_torch", "redstone_wall_torch" -> drawTorch(canvas, true);
            case "redstone_lamp" -> drawLamp(canvas, false);
            case "redstone_block" -> drawRedstoneBlock(canvas);
            case "lever" -> drawBaseAndTerminal(canvas, 0x8A8F96, 0x6C7178, true);
            case "repeater", "comparator" -> drawDiodePlate(canvas);
            case "dispenser", "dropper" -> drawMachine(canvas, 0x777C84, 0x4E535A);
            case "hopper" -> drawMachine(canvas, 0x6B7078, 0x3F4349);
            case "observer" -> drawMachine(canvas, 0x8B8F96, 0x4A4D52);
            case "piston", "sticky_piston", "piston_head", "moving_piston" -> drawPiston(canvas, path.startsWith("sticky"));
            case "daylight_detector" -> drawDaylight(canvas, 0);
            case "tripwire" -> drawTripwire(canvas, false);
            case "tripwire_hook" -> drawBaseAndTerminal(canvas, 0x8A8F96, 0x6C7178, false);
            case "rail", "powered_rail", "detector_rail", "activator_rail" -> drawRail(canvas, false, path);
            case "tnt" -> drawTnt(canvas);
            default -> {
                if (path.endsWith("_pressure_plate")) {
                    boolean gold = path.contains("light");
                    boolean iron = path.contains("heavy");
                    drawBaseAndTerminal(canvas, gold ? 0xD9B45A : (iron ? 0xB8BCC2 : 0x8A8F96), 0x5E6268, false);
                } else {
                    drawMachine(canvas, 0x8A8F96, 0x5E6268);
                }
            }
        }
    }

    static List<Variant> variants(ResourceLocation id, Block block, byte[] basePixels) {
        if (block == null || !isRedstonePath(id.path())) {
            return List.of();
        }
        List<Variant> variants = new ArrayList<>();
        if (block.hasProperty("power")) {
            variants.add(new Variant("off", variant(id, block, basePixels, "off")));
            for (int power = 1; power <= 15; power++) {
                variants.add(new Variant("power" + power, variant(id, block, basePixels, "power" + power)));
            }
        } else if (block.hasProperty("lit")) {
            variants.add(new Variant("on", variant(id, block, basePixels, "on")));
            variants.add(new Variant("off", variant(id, block, basePixels, "off")));
        } else if (block.hasProperty("powered")) {
            variants.add(new Variant("on", variant(id, block, basePixels, "on")));
            variants.add(new Variant("off", variant(id, block, basePixels, "off")));
        } else if (block.hasProperty("triggered")) {
            variants.add(new Variant("triggered", variant(id, block, basePixels, "triggered")));
            variants.add(new Variant("idle", variant(id, block, basePixels, "idle")));
        } else if (block.hasProperty("extended")) {
            variants.add(new Variant("extended", variant(id, block, basePixels, "extended")));
            variants.add(new Variant("retracted", variant(id, block, basePixels, "retracted")));
        }
        return variants;
    }

    private static byte[] variant(ResourceLocation id, Block block, byte[] basePixels, String suffix) {
        SemanticTileCanvas canvas = new SemanticTileCanvas();
        System.arraycopy(basePixels, 0, canvas.pixels, 0, canvas.pixels.length);
        String path = id.path().toLowerCase(Locale.ROOT);
        boolean on = suffix.equals("on") || suffix.equals("triggered") || suffix.equals("extended");
        int power = powerOf(suffix, on);
        switch (path) {
            case "redstone_wire" -> drawWire(canvas, power);
            case "redstone_torch", "redstone_wall_torch" -> drawTorch(canvas, on);
            case "redstone_lamp" -> drawLamp(canvas, on);
            case "daylight_detector" -> drawDaylight(canvas, power);
            case "tripwire" -> drawTripwire(canvas, on);
            case "rail", "powered_rail", "detector_rail", "activator_rail" -> drawRail(canvas, on, path);
            case "piston", "sticky_piston", "piston_head", "moving_piston" -> drawPiston(canvas, path.startsWith("sticky"));
            default -> {
                if (isRedstonePath(path)) {
                    overlayGlow(canvas, power, on);
                }
            }
        }
        return canvas.pixels;
    }

    private static int powerOf(String suffix, boolean on) {
        if (suffix.startsWith("power")) {
            try {
                return Integer.parseInt(suffix.substring("power".length()));
            } catch (NumberFormatException ignored) {
                return 0;
            }
        }
        return on ? 15 : 0;
    }

    private static void drawWire(SemanticTileCanvas canvas, int power) {
        canvas.fill(0, 0, 0, 0);
        int core = powerColor(power);
        int shade = darker(core, 0.55f);
        for (int y = 5; y <= 10; y++) {
            for (int x = 0; x < SIZE; x++) {
                canvas.set(x, y, y == 5 || y == 10 ? shade : core);
            }
        }
        for (int x = 5; x <= 10; x++) {
            for (int y = 0; y < SIZE; y++) {
                canvas.set(x, y, x == 5 || x == 10 ? shade : core);
            }
        }
        for (int y = 2; y <= 13; y++) {
            for (int x = 2; x <= 13; x++) {
                if ((x == 2 || x == 13) && (y == 2 || y == 13)) {
                    canvas.set(x, y, shade);
                }
            }
        }
        canvas.set(7, 7, power > 0 ? 0xFFE6D8 : core);
        canvas.set(8, 8, power > 0 ? 0xFFE6D8 : core);
    }

    private static void drawTorch(SemanticTileCanvas canvas, boolean lit) {
        canvas.fill(0, 0, 0, 0);
        for (int y = 8; y < 15; y++) {
            canvas.set(7, y, 0x7A5A32);
            canvas.set(8, y, 0x5E4326);
        }
        int head = lit ? 0xFF3B30 : 0x5C1B18;
        int hot = lit ? 0xFFE0A0 : 0x3B1210;
        for (int y = 4; y <= 8; y++) {
            for (int x = 6; x <= 9; x++) {
                if (x == 6 || x == 9 || y == 4 || y == 8) {
                    canvas.set(x, y, darker(head, 0.7f));
                } else {
                    canvas.set(x, y, (x == 7 || x == 8) && (y == 5 || y == 6) ? hot : head);
                }
            }
        }
    }

    private static void drawLamp(SemanticTileCanvas canvas, boolean lit) {
        int frame = 0x5A4030;
        int body = lit ? 0xFFC45A : 0x4A3A2E;
        int bright = lit ? 0xFFF2B0 : 0x5F4A3A;
        canvas.fill(0, 0, 0, 0);
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                boolean border = x == 0 || y == 0 || x == 15 || y == 15
                        || (x == 2 || x == 13) && (y == 2 || y == 13);
                boolean cross = (x >= 7 && x <= 8) || (y >= 7 && y <= 8);
                canvas.set(x, y, border ? frame : (cross ? bright : body));
            }
        }
    }

    private static void drawRedstoneBlock(SemanticTileCanvas canvas) {
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                boolean border = x == 0 || y == 0 || x == 15 || y == 15;
                boolean glint = (x + y) % 7 == 0;
                int color = border ? 0x6B0F0F : (glint ? 0xD93030 : 0xA51C1C);
                canvas.set(x, y, color);
            }
        }
    }

    private static void drawBaseAndTerminal(SemanticTileCanvas canvas, int base, int shade, boolean lever) {
        canvas.fill(0, 0, 0, 0);
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                boolean edge = (x + y) % 4 == 0;
                canvas.set(x, y, edge ? shade : base);
            }
        }
        if (lever) {
            for (int y = 3; y <= 12; y++) {
                canvas.set(7, y, 0x8B6B45);
                canvas.set(8, y, 0x6E5334);
            }
            canvas.set(7, 3, 0x3A3A3A);
            canvas.set(8, 3, 0x2A2A2A);
        } else {
            for (int y = 5; y <= 10; y++) {
                for (int x = 5; x <= 10; x++) {
                    canvas.set(x, y, (x == 5 || x == 10 || y == 5 || y == 10) ? shade : 0x4A4D52);
                }
            }
        }
    }

    private static void drawDiodePlate(SemanticTileCanvas canvas) {
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                boolean rim = x == 0 || y == 0 || x == 15 || y == 15;
                canvas.set(x, y, rim ? 0x555A61 : ((x + y) % 5 == 0 ? 0x8F959C : 0x7C828A));
            }
        }
        for (int y = 6; y <= 9; y++) {
            for (int x = 1; x <= 4; x++) {
                canvas.set(x, y, 0x4A1A18);
                canvas.set(15 - x, y, 0x4A1A18);
            }
        }
    }

    private static void drawMachine(SemanticTileCanvas canvas, int base, int shade) {
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                boolean rim = x == 0 || y == 0 || x == 15 || y == 15;
                boolean panel = x >= 3 && x <= 12 && y >= 3 && y <= 12;
                canvas.set(x, y, rim ? shade : (panel ? darker(base, 0.82f) : base));
            }
        }
        for (int y = 6; y <= 9; y++) {
            for (int x = 6; x <= 9; x++) {
                canvas.set(x, y, 0x2F3338);
            }
        }
    }

    private static void drawPiston(SemanticTileCanvas canvas, boolean sticky) {
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                boolean rim = x == 0 || y == 0 || x == 15 || y == 15;
                boolean planks = x % 4 == 0;
                canvas.set(x, y, rim ? 0x4E3824 : (planks ? 0x9B7A50 : 0x87683F));
            }
        }
        int face = sticky ? 0x4E9C7A : 0x8A8F96;
        for (int y = 3; y <= 12; y++) {
            for (int x = 3; x <= 12; x++) {
                canvas.set(x, y, (x == 3 || x == 12 || y == 3 || y == 12) ? darker(face, 0.7f) : face);
            }
        }
    }

    private static void drawDaylight(SemanticTileCanvas canvas, int power) {
        int glass = 0x3B6C9E;
        int bright = power > 0 ? mixColor(0x3B6C9E, 0xFFE27A, power / 15.0f) : glass;
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                boolean rim = x == 0 || y == 0 || x == 15 || y == 15;
                boolean cell = x % 5 == 0 || y % 5 == 0;
                canvas.set(x, y, rim ? 0x8A8F96 : (cell ? 0x6F8FB0 : bright));
            }
        }
    }

    private static void drawTripwire(SemanticTileCanvas canvas, boolean powered) {
        canvas.fill(0, 0, 0, 0);
        int color = powered ? 0xFF3B30 : 0x6C6F73;
        for (int x = 0; x < SIZE; x++) {
            canvas.set(x, 7, color);
            canvas.set(x, 8, darker(color, 0.65f));
        }
    }

    private static void drawRail(SemanticTileCanvas canvas, boolean powered, String path) {
        canvas.fill(0, 0, 0, 0);
        int metal = powered && path.equals("powered_rail") ? 0xFF5A3A : 0x9AA0A8;
        int red = path.equals("detector_rail") ? 0x9E2A2A : 0x5E6268;
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                boolean rail = x >= 4 && x <= 5 || x >= 10 && x <= 11;
                boolean sleeper = y % 5 == 0 || y % 5 == 1;
                if (rail) {
                    canvas.set(x, y, metal);
                } else if (sleeper) {
                    canvas.set(x, y, red);
                }
            }
        }
    }

    private static void drawTnt(SemanticTileCanvas canvas) {
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                boolean band = y >= 5 && y <= 10;
                canvas.set(x, y, band ? (x % 3 == 0 ? 0x2B2B2B : 0xF1EEE6) : ((x + y) % 5 == 0 ? 0x8E1A1A : 0xC72B2B));
            }
        }
    }

    private static void overlayGlow(SemanticTileCanvas canvas, int power, boolean on) {
        if (!on && power <= 0) {
            return;
        }
        int glow = powerColor(power);
        for (int y = 4; y <= 11; y++) {
            for (int x = 4; x <= 11; x++) {
                if ((x == 4 || x == 11) && (y == 4 || y == 11)) {
                    continue;
                }
                int existing = canvas.get(x, y);
                canvas.set(x, y, mixColor(existing, glow, Math.min(0.85f, Math.max(0.25f, power / 15.0f))));
            }
        }
    }

    private static int powerColor(int power) {
        int clamped = Math.max(0, Math.min(15, power));
        float ratio = clamped / 15.0f;
        return mixColor(0x5A0C0C, 0xFF4535, ratio);
    }

    private static int darker(int color, float factor) {
        int r = (int) (((color >>> 16) & 0xFF) * factor);
        int g = (int) (((color >>> 8) & 0xFF) * factor);
        int b = (int) ((color & 0xFF) * factor);
        return (Math.min(255, r) << 16) | (Math.min(255, g) << 8) | Math.min(255, b);
    }

    private static int mixColor(int left, int right, float amount) {
        float clamped = Math.max(0.0f, Math.min(1.0f, amount));
        int lr = (left >>> 16) & 0xFF;
        int lg = (left >>> 8) & 0xFF;
        int lb = left & 0xFF;
        int rr = (right >>> 16) & 0xFF;
        int rg = (right >>> 8) & 0xFF;
        int rb = right & 0xFF;
        int r = Math.round(lr + (rr - lr) * clamped);
        int g = Math.round(lg + (rg - lg) * clamped);
        int b = Math.round(lb + (rb - lb) * clamped);
        return (r << 16) | (g << 8) | b;
    }
}
