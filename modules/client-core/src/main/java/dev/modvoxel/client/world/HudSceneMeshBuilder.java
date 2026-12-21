package dev.modvoxel.client.world;

import dev.modvoxel.client.scene.EnvironmentState;
import dev.modvoxel.client.scene.HotbarSlot;
import dev.modvoxel.client.scene.SceneState;
import dev.modvoxel.client.scene.UnderwaterState;
import dev.modvoxel.client.ui.BitmapFont;
import dev.modvoxel.render.math.Mat4;
import dev.modvoxel.render.scene.Camera;

/** 将水下色调、十字准线和热键几何形状构建到 HUD 水槽中。 */
final class HudSceneMeshBuilder {
    private static final int HOTBAR_SLOTS = SceneState.HOTBAR_SLOTS;

    private HudSceneMeshBuilder() {
    }

    static void buildInto(
            HudMeshSink sink,
            int width,
            int height,
            SceneState state,
            EnvironmentState environment,
            Camera camera,
            UnderwaterState underwater,
            Mat4 viewProjection) {
        UnderwaterState effectiveUnderwater = underwater == null ? UnderwaterState.NONE : underwater;
        if (environment != null && camera != null && viewProjection != null
                && skyVisible(effectiveUnderwater)) {
            int startVertex = sink.vertexCount;
            HudSkyMeshBuilder.drawSky(sink, width, height, environment, camera, viewProjection);
            if (effectiveUnderwater.hideSky()) {
                sink.scaleAlpha(startVertex, sink.vertexCount, skyAlpha(effectiveUnderwater));
            }
        }
        buildHudInto(sink, width, height, state, effectiveUnderwater);
    }

    /** 天空在完全浸入隐藏前随浸没强度平滑淡出，避免状态切换处跳变。 */
    static boolean skyVisible(UnderwaterState underwater) {
        return underwater == null || !underwater.hideSky() || underwater.strength() < 1.0f;
    }

    static float skyAlpha(UnderwaterState underwater) {
        if (underwater == null || !underwater.hideSky()) {
            return 1.0f;
        }
        return Math.max(0.0f, 1.0f - underwater.strength());
    }

    static void buildHudInto(
            HudMeshSink sink,
            int width,
            int height,
            SceneState state,
            UnderwaterState underwater) {
        int selectedSlot = state.selectedHotbarSlot();
        if (underwater != null && underwater.underwater()) {
            float alpha = underwater.tintAlpha();
            EnvironmentState.Color tint = underwater.hudTintColor();
            // 水下色调必须始终覆盖整个帧缓冲；在裁剪空间写入全屏矩形，
            // 不受逻辑 UI 尺寸、DPI 缩放或窗口分辨率影响，也不叠加硬边矩形。
            sink.fullScreen(tint.red(), tint.green(), tint.blue(), alpha);
        }

        // 带深色背景的十字准线，可在明亮地形上提高可视性。
        float cx = width * 0.5f;
        float cy = height * 0.5f;
        float arm = Math.max(7.0f, Math.min(width, height) * 0.016f);
        float thickness = Math.max(1.0f, height / 360.0f);
        sink.rectPixels(cx - arm - 1, cy - thickness - 1, cx + arm + 1, cy + thickness + 1, 0.02f, 0.02f, 0.02f, 0.55f);
        sink.rectPixels(cx - thickness - 1, cy - arm - 1, cx + thickness + 1, cy + arm + 1, 0.02f, 0.02f, 0.02f, 0.55f);
        sink.rectPixels(cx - arm, cy - thickness, cx + arm, cy + thickness, 0.95f, 0.95f, 0.95f, 0.95f);
        sink.rectPixels(cx - thickness, cy - arm, cx + thickness, cy + arm, 0.95f, 0.95f, 0.95f, 0.95f);

        // 热吧。
        float slot = Math.max(30.0f, Math.min(64.0f, height / 15.0f));
        float gap = Math.max(2.0f, slot * 0.08f);
        float totalWidth = HOTBAR_SLOTS * slot + (HOTBAR_SLOTS - 1) * gap;
        float startX = (width - totalWidth) * 0.5f;
        float y0 = height - slot - Math.max(10.0f, height * 0.04f);
        for (int index = 0; index < HOTBAR_SLOTS; index++) {
            float x0 = startX + index * (slot + gap);
            float x1 = x0 + slot;
            float y1 = y0 + slot;
            boolean selected = index == selectedSlot;
            if (selected) {
                sink.rectPixels(x0 - 3, y0 - 3, x1 + 3, y1 + 3, 1.0f, 0.84f, 0.32f, 0.96f);
            } else {
                sink.rectPixels(x0 - 2, y0 - 2, x1 + 2, y1 + 2, 0.16f, 0.18f, 0.22f, 0.82f);
            }
            sink.rectPixels(x0, y0, x1, y1, 0.06f, 0.07f, 0.10f, 0.68f);
            HotbarSlot hotbarSlot = state.hotbarSlot(index);
            if (hotbarSlot.occupied()) {
                int rgb = hotbarSlot.colorRgb();
                float r = ((rgb >>> 16) & 0xFF) / 255.0f;
                float g = ((rgb >>> 8) & 0xFF) / 255.0f;
                float b = (rgb & 0xFF) / 255.0f;
                float inset = slot * 0.2f;
                sink.rectPixels(x0 + inset, y0 + inset, x1 - inset, y1 - inset, r, g, b, 1.0f);
                float shine = slot * 0.08f;
                sink.rectPixels(
                        x0 + inset, y0 + inset, x1 - inset, y0 + inset + shine,
                        Math.min(1.0f, r * 1.25f + 0.08f),
                        Math.min(1.0f, g * 1.25f + 0.08f),
                        Math.min(1.0f, b * 1.25f + 0.08f),
                        0.9f);
                if (hotbarSlot.count() > 1) {
                    float fontScale = Math.max(1.0f, slot / 24.0f);
                    String countText = Integer.toString(hotbarSlot.count());
                    float textWidth = BitmapFont.measureWidth(countText, fontScale);
                    float textHeight = BitmapFont.measureHeight(fontScale);
                    float textX = x1 - 3.0f - textWidth;
                    float textY = y1 - 3.0f - textHeight;
                    drawBitmapText(sink, countText, textX + 1.0f, textY + 1.0f, fontScale,
                            0.01f, 0.01f, 0.02f, 0.8f);
                    drawBitmapText(sink, countText, textX, textY, fontScale,
                            0.97f, 0.98f, 1.0f, 0.96f);
                }
            }
            if (selected) {
                float bar = Math.max(3.0f, slot * 0.09f);
                sink.rectPixels(x0, y0 + slot + 2, x1, y0 + slot + 2 + bar, 1.0f, 0.9f, 0.45f, 0.95f);
            }
        }
    }

    private static void drawBitmapText(
            HudMeshSink sink,
            String text,
            float x,
            float y,
            float scale,
            float r,
            float g,
            float b,
            float a) {
        float cursorX = x;
        for (int index = 0; index < text.length(); index++) {
            int[] rows = BitmapFont.glyph(text.charAt(index));
            for (int row = 0; row < BitmapFont.GLYPH_HEIGHT; row++) {
                int mask = rows[row];
                int column = 0;
                while (column < BitmapFont.GLYPH_WIDTH) {
                    if ((mask & (1 << column)) == 0) {
                        column++;
                        continue;
                    }
                    int start = column;
                    while (column < BitmapFont.GLYPH_WIDTH && (mask & (1 << column)) != 0) {
                        column++;
                    }
                    sink.rectPixels(
                            cursorX + start * scale,
                            y + row * scale,
                            cursorX + column * scale,
                            y + (row + 1) * scale,
                            r, g, b, a);
                }
            }
            cursorX += BitmapFont.GLYPH_ADVANCE * scale;
        }
    }
}
