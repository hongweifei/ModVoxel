package dev.modvoxel.client.ui;

/**
 * 仅使用剪切的实体图元（无字体字形或表情符号依赖项）在具有活动主题颜色的虚拟矩形内绘制 {@link UiGlyph} 矢量图标。
 */
public final class UiGlyphs {

    private UiGlyphs() {
    }

    public static void draw(UiPainter painter, UiGlyph glyph, UiRect rect, int color, float alpha) {
        if (painter == null || glyph == null || rect.isEmpty() || alpha <= 0.0f) {
            return;
        }
        Box b = new Box(painter, rect, color, alpha);
        switch (glyph) {
            case PLAY -> b.poly(22, 12, 88, 12, 12, 88);
            case PAUSE -> {
                b.rect(20, 12, 36, 88);
                b.rect(64, 12, 88, 88);
            }
            case WORLDS, LANGUAGE -> {
                b.ring(50, 50, 38, 7);
                b.line(12, 50, 88, 50, 6);
                b.line(50, 12, 50, 88, 6);
                b.line(24, 30, 76, 30, 5);
                b.line(24, 70, 76, 70, 5);
            }
            case MULTIPLAYER -> {
                b.circle(36, 32, 14);
                b.circle(68, 38, 11);
                b.rect(14, 52, 56, 86);
                b.rect(60, 58, 88, 84);
            }
            case SETTINGS -> {
                b.ring(50, 50, 24, 10);
                b.circle(50, 50, 9);
                for (int i = 0; i < 8; i++) {
                    double angle = Math.PI * 2.0 * i / 8.0;
                    float cx = 50 + (float) Math.cos(angle) * 40;
                    float cy = 50 + (float) Math.sin(angle) * 40;
                    b.rect(cx - 9, cy - 9, cx + 9, cy + 9);
                }
            }
            case QUIT -> {
                b.ring(50, 52, 32, 9, 35.0, 325.0);
                b.rect(44, 8, 56, 48);
            }
            case RESUME, FLY -> {
                b.poly(18, 10, 88, 50, 18, 90);
                if (glyph == UiGlyph.RESUME) {
                    b.rect(10, 14, 24, 86);
                } else {
                    b.line(18, 50, 74, 50, 6);
                }
            }
            case SCREENSHOT -> {
                b.outline(10, 28, 90, 80, 7);
                b.line(30, 18, 60, 18, 7);
                b.line(30, 18, 26, 30, 7);
                b.line(60, 18, 64, 30, 7);
                b.ring(50, 54, 18, 7);
                b.circle(50, 54, 7);
                b.circle(79, 39, 5);
            }
            case SAVE -> {
                b.outline(12, 12, 88, 88, 7);
                b.line(78, 12, 88, 22, 7);
                b.outline(28, 14, 68, 36, 6);
                b.outline(28, 58, 72, 86, 6);
                b.rect(38, 66, 62, 74);
            }
            case SEARCH -> {
                b.ring(42, 42, 26, 10);
                b.line(62, 62, 88, 88, 12);
            }
            case SORT -> {
                b.line(28, 16, 28, 84, 10);
                b.line(72, 16, 72, 84, 10);
                b.poly(28, 88, 10, 66, 46, 66);
                b.poly(72, 12, 54, 34, 90, 34);
            }
            case BACK -> {
                b.line(84, 50, 24, 50, 11);
                b.poly(12, 50, 42, 20, 42, 80);
            }
            case CLOSE -> {
                b.line(20, 20, 80, 80, 11);
                b.line(80, 20, 20, 80, 11);
            }
            case TRASH -> {
                b.rect(18, 28, 82, 40);
                b.rect(38, 14, 62, 26);
                b.poly(26, 42, 74, 42, 68, 88, 32, 88);
                b.line(42, 52, 42, 78, 6);
                b.line(58, 52, 58, 78, 6);
            }
            case COPY, DUPLICATE -> {
                b.rect(16, 24, 62, 84);
                b.rect(34, 12, 84, 68);
                if (glyph == UiGlyph.DUPLICATE) {
                    b.rect(52, 26, 66, 54);
                    b.rect(40, 34, 78, 46);
                }
            }
            case EDIT, RENAME -> {
                b.poly(18, 76, 68, 14, 86, 28, 36, 90);
                b.poly(14, 82, 32, 88, 12, 94);
                b.line(18, 88, 84, 88, 5);
            }
            case MODS -> {
                b.rect(14, 14, 44, 44);
                b.rect(56, 14, 86, 44);
                b.rect(14, 56, 44, 86);
                b.rect(56, 56, 86, 86);
                b.rect(25, 25, 33, 33);
            }
            case ACCESSIBILITY -> {
                b.circle(50, 20, 12);
                b.line(18, 38, 82, 38, 10);
                b.line(50, 38, 50, 62, 10);
                b.line(50, 62, 30, 88, 9);
                b.line(50, 62, 70, 88, 9);
            }
            case VIDEO -> {
                b.rect(12, 18, 88, 70);
                b.rect(42, 76, 58, 88);
                b.rect(28, 84, 72, 92);
                b.rect(24, 30, 48, 36);
            }
            case CONTROLS -> {
                b.outline(10, 26, 90, 76, 7);
                for (int row = 0; row < 2; row++) {
                    for (int col = 0; col < 5; col++) {
                        b.rect(20 + col * 13, 36 + row * 14, 27 + col * 13, 42 + row * 14);
                    }
                }
                b.rect(32, 64, 68, 69);
            }
            case AUDIO -> {
                b.poly(12, 38, 34, 38, 58, 16, 58, 84, 34, 62, 12, 62);
                b.ring(58, 50, 26, 7, -50.0, 50.0);
                b.ring(58, 50, 40, 7, -45.0, 45.0);
            }
            case INFO -> {
                b.ring(50, 50, 40, 8);
                b.circle(50, 30, 7);
                b.rect(44, 42, 56, 74);
            }
            case REFRESH -> {
                b.ring(50, 50, 34, 10, 30.0, 330.0);
                b.poly(76, 6, 94, 38, 60, 32);
            }
            case PLUS -> {
                b.rect(42, 14, 58, 86);
                b.rect(14, 42, 86, 58);
            }
            case CHECK -> {
                b.line(14, 54, 38, 78, 12);
                b.line(38, 78, 88, 20, 12);
            }
            case WARNING -> {
                b.poly(50, 8, 94, 88, 6, 88);
                b.rect(44, 32, 56, 62);
                b.circle(50, 76, 7);
            }
            case INVENTORY, CHEST -> {
                b.outline(12, 26, 88, 84, 7);
                b.line(12, 43, 88, 43, 7);
                b.rect(43, 43, 57, 60);
                if (glyph == UiGlyph.INVENTORY) {
                    b.line(24, 32, 36, 32, 6);
                }
            }
            case CRAFTING -> {
                b.rect(12, 12, 44, 44);
                b.rect(56, 12, 88, 44);
                b.rect(12, 56, 44, 88);
                b.rect(56, 56, 88, 88);
                b.rect(62, 69, 82, 75);
            }
            case EQUIPMENT, ARMOR -> {
                b.line(50, 10, 84, 22, 7);
                b.line(84, 22, 80, 60, 7);
                b.line(80, 60, 50, 88, 7);
                b.line(50, 88, 20, 60, 7);
                b.line(20, 60, 16, 22, 7);
                b.line(16, 22, 50, 10, 7);
                b.line(50, 24, 50, 72, 7);
            }
            case FURNACE -> {
                b.rect(14, 12, 86, 88);
                b.rect(22, 34, 78, 66);
                b.rect(34, 54, 66, 78);
                b.rect(20, 20, 80, 28);
            }
            case STAR, XP -> b.poly(50, 6, 62, 38, 94, 50, 62, 62, 50, 94, 38, 62, 6, 50, 38, 38);
            case CLOCK -> {
                b.ring(50, 50, 38, 9);
                b.line(50, 50, 50, 24, 8);
                b.line(50, 50, 70, 60, 8);
            }
            case SEED -> {
                b.poly(50, 86, 22, 56, 30, 24, 50, 42, 70, 24, 78, 56);
                b.line(50, 82, 50, 40, 7);
            }
            case HEART -> {
                b.circle(32, 38, 20);
                b.circle(68, 38, 20);
                b.poly(14, 46, 86, 46, 50, 90);
            }
            case HUNGER -> {
                b.poly(12, 48, 88, 48, 74, 86, 26, 86);
                b.line(20, 36, 80, 36, 8);
                b.line(32, 24, 68, 24, 6);
            }
            case AIR -> {
                b.ring(50, 50, 36, 9);
                b.circle(34, 34, 8);
            }
            default -> b.rect(22, 22, 78, 78);
        }
    }

    private static final class Box {
        private final UiPainter painter;
        private final float x;
        private final float y;
        private final float w;
        private final float h;
        private final int color;
        private final float alpha;

        Box(UiPainter painter, UiRect rect, int color, float alpha) {
            this.painter = painter;
            this.x = rect.x();
            this.y = rect.y();
            this.w = rect.width();
            this.h = rect.height();
            this.color = color;
            this.alpha = alpha;
        }

        private float px(float value) {
            return x + w * value / 100.0f;
        }

        private float py(float value) {
            return y + h * value / 100.0f;
        }

        void rect(float x0, float y0, float x1, float y1) {
            painter.fill(new UiRect(px(x0), py(y0), px(x1) - px(x0), py(y1) - py(y0)), color, alpha);
        }

        void outline(float x0, float y0, float x1, float y1, float thicknessPercent) {
            line(x0, y0, x1, y0, thicknessPercent);
            line(x0, y1, x1, y1, thicknessPercent);
            line(x0, y0, x0, y1, thicknessPercent);
            line(x1, y0, x1, y1, thicknessPercent);
        }

        void circle(float cx, float cy, float radiusPercent) {
            float radius = Math.min(w, h) * radiusPercent / 100.0f;
            painter.circle(px(cx), py(cy), radius, color, alpha, 18);
        }

        void ring(float cx, float cy, float radiusPercent, float thicknessPercent) {
            ring(cx, cy, radiusPercent, thicknessPercent, 0.0, 360.0);
        }

        void ring(float cx, float cy, float radiusPercent, float thicknessPercent, double fromDeg, double toDeg) {
            float radius = Math.min(w, h) * radiusPercent / 100.0f;
            float thickness = Math.max(1.0f, Math.min(w, h) * thicknessPercent / 100.0f);
            int segments = 20;
            double from = Math.toRadians(fromDeg);
            double to = Math.toRadians(toDeg);
            for (int index = 0; index < segments; index++) {
                double angle = from + (to - from) * index / segments;
                float sx = px(cx) + (float) Math.cos(angle) * radius;
                float sy = py(cy) + (float) Math.sin(angle) * radius;
                painter.fill(new UiRect(sx - thickness * 0.5f, sy - thickness * 0.5f, thickness, thickness), color, alpha);
            }
        }

        void line(float x0, float y0, float x1, float y1, float thicknessPercent) {
            float px0 = px(x0);
            float py0 = py(y0);
            float px1 = px(x1);
            float py1 = py(y1);
            float dx = px1 - px0;
            float dy = py1 - py0;
            float length = (float) Math.sqrt(dx * dx + dy * dy);
            if (length <= 0.0001f) {
                return;
            }
            float half = Math.max(0.6f, Math.min(w, h) * thicknessPercent / 200.0f);
            float nx = -dy / length * half;
            float ny = dx / length * half;
            painter.fillQuad(px0 + nx, py0 + ny, px1 + nx, py1 + ny, px1 - nx, py1 - ny, px0 - nx, py0 - ny,
                    color, alpha);
        }

        void poly(float... coords) {
            float[] points = new float[coords.length];
            for (int index = 0; index + 1 < coords.length; index += 2) {
                points[index] = px(coords[index]);
                points[index + 1] = py(coords[index + 1]);
            }
            painter.fillPolygon(points, color, alpha);
        }
    }
}
