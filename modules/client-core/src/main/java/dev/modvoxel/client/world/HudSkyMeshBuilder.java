package dev.modvoxel.client.world;

import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.client.scene.EnvironmentConfig;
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
        EnvironmentConfig.SkyHud config = EnvironmentConfig.get().skyHud();
        float starVisibility = environment.starVisibility();
        if (starVisibility > config.starVisibilityThreshold()) {
            long starSeed = config.starSeed();
            EnvironmentConfig.Rgb star = config.starColor();
            for (int index = 0; index < config.starCount(); index++) {
                float sx = hash01(starSeed, index, 0) * width;
                float sy = hash01(starSeed, index, 1) * height * config.starHeightFraction();
                float size = config.starSizeMin() + hash01(starSeed, index, 2) * config.starSizeRange();
                float alpha = (config.starAlphaMin()
                        + hash01(starSeed, index, 3) * config.starAlphaRange()) * starVisibility;
                sink.rectPixels(sx, sy, sx + size, sy + size, star.red(), star.green(), star.blue(), alpha);
            }
        }
        float minDimension = Math.min(width, height);
        float distance = camera.far() * config.celestialDistanceFraction();
        Vec3 sunDirection = environment.sunDirection();
        if (sunDirection.y() > config.celestialCutoffY()) {
            float alpha = Math.max(0.0f, Math.min(1.0f,
                    ((float) sunDirection.y() - config.celestialCutoffY()) / config.sunVisibilityRange()));
            EnvironmentState.Color color = environment.sunColor();
            float[] ndc = projectDirection(viewProjection, camera.position(), sunDirection, distance, config);
            if (ndc != null) {
                drawDiscAtNdc(
                        sink, width, height, ndc[0], ndc[1], minDimension * config.sunRadiusFraction(),
                        color.red(), color.green(), color.blue(), config.sunAlpha() * alpha,
                        config.sunSegments());
            }
        }
        Vec3 moonDirection = environment.moonDirection();
        if (moonDirection.y() > config.celestialCutoffY()) {
            float alpha = Math.max(0.0f, Math.min(1.0f,
                    ((float) moonDirection.y() - config.celestialCutoffY()) / config.moonVisibilityRange()));
            EnvironmentState.Color color = environment.moonColor();
            float[] ndc = projectDirection(viewProjection, camera.position(), moonDirection, distance, config);
            if (ndc != null) {
                drawDiscAtNdc(
                        sink, width, height, ndc[0], ndc[1], minDimension * config.moonRadiusFraction(),
                        color.red(), color.green(), color.blue(), config.moonAlpha() * alpha,
                        config.moonSegments());
                // 简单的新月形阴影。
                Vec3 shadowDir = new Vec3(
                        moonDirection.x() + config.shadowOffsetX(),
                        moonDirection.y() + config.shadowOffsetY(),
                        moonDirection.z() + config.shadowOffsetZ());
                float[] shadow = projectDirection(viewProjection, camera.position(), shadowDir, distance, config);
                if (shadow != null) {
                    EnvironmentState.Color sky = environment.skyColor();
                    drawDiscAtNdc(
                            sink, width, height, shadow[0], shadow[1],
                            minDimension * config.moonShadowRadiusFraction(),
                            sky.red(), sky.green(), sky.blue(), config.moonShadowAlpha() * alpha,
                            config.moonShadowSegments());
                }
            }
        }
    }

    private static float[] projectDirection(
            Mat4 viewProjection,
            Vec3 cameraPosition,
            Vec3 direction,
            float distance,
            EnvironmentConfig.SkyHud config) {
        float x = (float) (cameraPosition.x() + direction.x() * distance);
        float y = (float) (cameraPosition.y() + direction.y() * distance);
        float z = (float) (cameraPosition.z() + direction.z() * distance);
        float cx = viewProjection.get(0, 0) * x + viewProjection.get(0, 1) * y
                + viewProjection.get(0, 2) * z + viewProjection.get(0, 3);
        float cy = viewProjection.get(1, 0) * x + viewProjection.get(1, 1) * y
                + viewProjection.get(1, 2) * z + viewProjection.get(1, 3);
        float cw = viewProjection.get(3, 0) * x + viewProjection.get(3, 1) * y
                + viewProjection.get(3, 2) * z + viewProjection.get(3, 3);
        if (cw <= config.projectionMinW()) {
            return null;
        }
        float ndcX = cx / cw;
        float ndcY = cy / cw;
        float limit = config.projectionNdcLimit();
        if (ndcX < -limit || ndcX > limit || ndcY < -limit || ndcY > limit) {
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
