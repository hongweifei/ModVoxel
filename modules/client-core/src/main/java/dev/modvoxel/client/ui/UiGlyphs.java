package dev.modvoxel.client.ui;

/**
 * 仅使用剪切的实体图元（无字体字形或表情符号依赖项）在具有活动主题颜色的虚拟矩形内绘制 {@link UiGlyph} 矢量图标。
 *
 * <p>字形几何来自 {@link UiGlyphCatalog} 缓存的声明式命令；本类保留公开绘制入口与坐标缩放、
 * 描边和扫描线解释算法。</p>
 */
public final class UiGlyphs {

    private UiGlyphs() {
    }

    public static void draw(UiPainter painter, UiGlyph glyph, UiRect rect, int color, float alpha) {
        if (painter == null || glyph == null || rect.isEmpty() || alpha <= 0.0f) {
            return;
        }
        UiGlyphCatalog catalog = UiGlyphCatalog.data();
        Box box = new Box(painter, rect, color, alpha, catalog.coordinateSize());
        UiGlyphCatalog.Definition definition = catalog.definition(glyph);
        for (int index = 0; index < definition.commandCount(); index++) {
            UiGlyphCatalog.Command command = definition.command(index);
            float[] args = command.args();
            switch (command.op()) {
                case RECT -> box.rect(args[0], args[1], args[2], args[3]);
                case OUTLINE -> box.outline(args[0], args[1], args[2], args[3], args[4]);
                case CIRCLE -> box.circle(args[0], args[1], args[2]);
                case RING -> {
                    if (args.length == 4) {
                        box.ring(args[0], args[1], args[2], args[3]);
                    } else {
                        box.ring(args[0], args[1], args[2], args[3], args[4], args[5]);
                    }
                }
                case LINE -> box.line(args[0], args[1], args[2], args[3], args[4]);
                case POLYGON -> box.poly(args);
            }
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
        private final float coordinateSize;

        Box(UiPainter painter, UiRect rect, int color, float alpha, float coordinateSize) {
            this.painter = painter;
            this.x = rect.x();
            this.y = rect.y();
            this.w = rect.width();
            this.h = rect.height();
            this.color = color;
            this.alpha = alpha;
            this.coordinateSize = coordinateSize;
        }

        private float px(float value) {
            return x + w * value / coordinateSize;
        }

        private float py(float value) {
            return y + h * value / coordinateSize;
        }

        void rect(float x0, float y0, float x1, float y1) {
            painter.fill(new UiRect(px(x0), py(y0), px(x1) - px(x0), py(y1) - py(y0)), color, alpha);
        }

        void outline(float x0, float y0, float x1, float y1, float thickness) {
            line(x0, y0, x1, y0, thickness);
            line(x0, y1, x1, y1, thickness);
            line(x0, y0, x0, y1, thickness);
            line(x1, y0, x1, y1, thickness);
        }

        void circle(float cx, float cy, float radius) {
            float scaled = Math.min(w, h) * radius / coordinateSize;
            painter.circle(px(cx), py(cy), scaled, color, alpha, 18);
        }

        void ring(float cx, float cy, float radius, float thickness) {
            ring(cx, cy, radius, thickness, 0.0, 360.0);
        }

        void ring(float cx, float cy, float radius, float thickness, double fromDeg, double toDeg) {
            float scaledRadius = Math.min(w, h) * radius / coordinateSize;
            float scaledThickness = Math.max(1.0f, Math.min(w, h) * thickness / coordinateSize);
            int segments = 20;
            double from = Math.toRadians(fromDeg);
            double to = Math.toRadians(toDeg);
            for (int index = 0; index < segments; index++) {
                double angle = from + (to - from) * index / segments;
                float sx = px(cx) + (float) Math.cos(angle) * scaledRadius;
                float sy = py(cy) + (float) Math.sin(angle) * scaledRadius;
                painter.fill(new UiRect(sx - scaledThickness * 0.5f, sy - scaledThickness * 0.5f,
                        scaledThickness, scaledThickness), color, alpha);
            }
        }

        void line(float x0, float y0, float x1, float y1, float thickness) {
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
            float half = Math.max(0.6f, Math.min(w, h) * thickness / (coordinateSize * 2.0f));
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
