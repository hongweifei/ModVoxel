package dev.modvoxel.client.world;

import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.client.scene.EnvironmentState;
import dev.modvoxel.render.math.Mat4;
import dev.modvoxel.render.scene.Camera;

/** 将天上的星星、太阳和月亮界面-空间网格构建到 HUD 水槽中。 */
final class HudSkyMeshBuilder {
    private HudSkyMeshBuilder() {
    }

    static void drawSky(
            HudMeshSink sink,
            int width,
            int height,
            EnvironmentState environment,
            Camera camera,
            Mat4 viewProjection) {
        float starVisibility = environment.starVisibility();
        if (starVisibility > 0.02f) {
            long starSeed = 0x57A4C0DEL;
            for (int index = 0; index < 44; index++) {
                float sx = hash01(starSeed, index, 0) * width;
                float sy = hash01(starSeed, index, 1) * height * 0.56f;
                float size = 1.0f + hash01(starSeed, index, 2) * 1.5f;
                float alpha = (0.35f + hash01(starSeed, index, 3) * 0.4f) * starVisibility;
                sink.rectPixels(sx, sy, sx + size, sy + size, 0.88f, 0.93f, 1.0f, alpha);
            }
        }
        float minDimension = Math.min(width, height);
        Vec3 sunDirection = environment.sunDirection();
        if (sunDirection.y() > -0.08) {
            float alpha = Math.max(0.0f, Math.min(1.0f, ((float) sunDirection.y() + 0.08f) / 0.20f));
            EnvironmentState.Color color = environment.sunColor();
            float[] ndc = projectDirection(viewProjection, camera.position(), sunDirection, camera.far() * 0.8f);
            if (ndc != null) {
                drawDiscAtNdc(
                        sink, width, height, ndc[0], ndc[1], minDimension * 0.045f,
                        color.red(), color.green(), color.blue(), 0.95f * alpha, 18);
            }
        }
        Vec3 moonDirection = environment.moonDirection();
        if (moonDirection.y() > -0.08) {
            float alpha = Math.max(0.0f, Math.min(1.0f, ((float) moonDirection.y() + 0.08f) / 0.22f));
            EnvironmentState.Color color = environment.moonColor();
            float[] ndc = projectDirection(viewProjection, camera.position(), moonDirection, camera.far() * 0.8f);
            if (ndc != null) {
                drawDiscAtNdc(
                        sink, width, height, ndc[0], ndc[1], minDimension * 0.034f,
                        color.red(), color.green(), color.blue(), 0.85f * alpha, 16);
                // 简单的新月形阴影。
                Vec3 shadowDir = new Vec3(
                        moonDirection.x() + 0.035,
                        moonDirection.y() - 0.01,
                        moonDirection.z());
                float[] shadow = projectDirection(viewProjection, camera.position(), shadowDir, camera.far() * 0.8f);
                if (shadow != null) {
                    EnvironmentState.Color sky = environment.skyColor();
                    drawDiscAtNdc(
                            sink, width, height, shadow[0], shadow[1], minDimension * 0.026f,
                            sky.red(), sky.green(), sky.blue(), 0.85f * alpha, 14);
                }
            }
        }
    }

    private static float[] projectDirection(
            Mat4 viewProjection, Vec3 cameraPosition, Vec3 direction, float distance) {
        float x = (float) (cameraPosition.x() + direction.x() * distance);
        float y = (float) (cameraPosition.y() + direction.y() * distance);
        float z = (float) (cameraPosition.z() + direction.z() * distance);
        float cx = viewProjection.get(0, 0) * x + viewProjection.get(0, 1) * y
                + viewProjection.get(0, 2) * z + viewProjection.get(0, 3);
        float cy = viewProjection.get(1, 0) * x + viewProjection.get(1, 1) * y
                + viewProjection.get(1, 2) * z + viewProjection.get(1, 3);
        float cw = viewProjection.get(3, 0) * x + viewProjection.get(3, 1) * y
                + viewProjection.get(3, 2) * z + viewProjection.get(3, 3);
        if (cw <= 1.0e-4f) {
            return null;
        }
        float ndcX = cx / cw;
        float ndcY = cy / cw;
        if (ndcX < -1.35f || ndcX > 1.35f || ndcY < -1.35f || ndcY > 1.35f) {
            return null;
        }
        return new float[] {ndcX, ndcY};
    }

    private static void drawDiscAtNdc(
            HudMeshSink sink, int width, int height, float ndcX, float ndcY, float radiusPixels,
            float red, float green, float blue, float alpha, int segments) {
        float centerX = (ndcX * 0.5f + 0.5f) * width;
        float centerY = (1.0f - (ndcY * 0.5f + 0.5f)) * height;
        sink.discPixels(centerX, centerY, radiusPixels, red, green, blue, alpha, segments);
    }

    private static float hash01(long seed, int x, int y) {
        long z = seed ^ ((long) x * 0x9E3779B97F4A7C15L) ^ ((long) y * 0xC2B2AE3D27D4EB4FL);
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        z = z ^ (z >>> 31);
        return ((z >>> 40) & 0xFFFFFFL) / (float) 0xFFFFFFL;
    }
}
