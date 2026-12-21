package dev.modvoxel.android.render;

import android.opengl.GLES20;

/** 解析和缓存地形-管线统一位置和不变的值。 */
final class GlesTerrainUniformCache {

    private final int viewProjectionLocation;
    private final int cameraPosLocation;
    private final int fogColorLocation;
    private final int fogStartLocation;
    private final int fogEndLocation;
    private final int daylightLocation;
    private final int atlasLocation;
    private final int timeLocation;
    private final int waterOriginULocation;
    private final int waterOriginVLocation;
    private final int waterTileULocation;
    private final int waterTileVLocation;
    private final int waterFramesLocation;
    private final int underwaterLocation;

    private final float[] lastViewProjection = new float[16];
    private boolean hasViewProjection;
    private boolean hasCamera;
    private float lastEyeX;
    private float lastEyeY;
    private float lastEyeZ;
    private boolean hasFog;
    private float lastFogRed;
    private float lastFogGreen;
    private float lastFogBlue;
    private float lastFogStart;
    private float lastFogEnd;
    private boolean hasDaylight;
    private float lastDaylight;
    private int lastAtlas = -1;
    private boolean hasTime;
    private float lastTime;
    private boolean hasWater;
    private float lastWaterOriginU;
    private float lastWaterOriginV;
    private float lastWaterTileU;
    private float lastWaterTileV;
    private int lastWaterFrames;
    private boolean hasUnderwater;
    private float lastUnderwater;

    GlesTerrainUniformCache(int program) {
        this.viewProjectionLocation = GLES20.glGetUniformLocation(program, "uViewProjection");
        this.cameraPosLocation = GLES20.glGetUniformLocation(program, "uCameraPos");
        this.fogColorLocation = GLES20.glGetUniformLocation(program, "uFogColor");
        this.fogStartLocation = GLES20.glGetUniformLocation(program, "uFogStart");
        this.fogEndLocation = GLES20.glGetUniformLocation(program, "uFogEnd");
        this.daylightLocation = GLES20.glGetUniformLocation(program, "uDaylight");
        this.atlasLocation = GLES20.glGetUniformLocation(program, "uAtlas");
        this.timeLocation = GLES20.glGetUniformLocation(program, "uTime");
        this.waterOriginULocation = GLES20.glGetUniformLocation(program, "uWaterOriginU");
        this.waterOriginVLocation = GLES20.glGetUniformLocation(program, "uWaterOriginV");
        this.waterTileULocation = GLES20.glGetUniformLocation(program, "uWaterTileU");
        this.waterTileVLocation = GLES20.glGetUniformLocation(program, "uWaterTileV");
        this.waterFramesLocation = GLES20.glGetUniformLocation(program, "uWaterFrames");
        this.underwaterLocation = GLES20.glGetUniformLocation(program, "uUnderwater");
    }

    void apply(
            float[] viewProjectionColumnMajor,
            float eyeX,
            float eyeY,
            float eyeZ,
            float fogStart,
            float fogEnd,
            float fogRed,
            float fogGreen,
            float fogBlue,
            float daylight,
            float timeSeconds,
            float originU,
            float originV,
            float tileU,
            float tileV,
            int frames,
            float underwater) {
        if (viewProjectionLocation >= 0
                && (!hasViewProjection || !sameArray(lastViewProjection, viewProjectionColumnMajor))) {
            GLES20.glUniformMatrix4fv(viewProjectionLocation, 1, false, viewProjectionColumnMajor, 0);
            System.arraycopy(viewProjectionColumnMajor, 0, lastViewProjection, 0, 16);
            hasViewProjection = true;
        }
        if (cameraPosLocation >= 0
                && (!hasCamera || eyeX != lastEyeX || eyeY != lastEyeY || eyeZ != lastEyeZ)) {
            GLES20.glUniform3f(cameraPosLocation, eyeX, eyeY, eyeZ);
            lastEyeX = eyeX;
            lastEyeY = eyeY;
            lastEyeZ = eyeZ;
            hasCamera = true;
        }
        if (fogColorLocation >= 0
                && (!hasFog || fogRed != lastFogRed || fogGreen != lastFogGreen
                        || fogBlue != lastFogBlue)) {
            GLES20.glUniform3f(fogColorLocation, fogRed, fogGreen, fogBlue);
            lastFogRed = fogRed;
            lastFogGreen = fogGreen;
            lastFogBlue = fogBlue;
            hasFog = true;
        }
        if (fogStartLocation >= 0 && (!hasFog || fogStart != lastFogStart)) {
            GLES20.glUniform1f(fogStartLocation, fogStart);
            lastFogStart = fogStart;
            hasFog = true;
        }
        if (fogEndLocation >= 0 && (!hasFog || fogEnd != lastFogEnd)) {
            GLES20.glUniform1f(fogEndLocation, fogEnd);
            lastFogEnd = fogEnd;
            hasFog = true;
        }
        if (daylightLocation >= 0 && (!hasDaylight || daylight != lastDaylight)) {
            GLES20.glUniform1f(daylightLocation, daylight);
            lastDaylight = daylight;
            hasDaylight = true;
        }
        if (atlasLocation >= 0 && lastAtlas != 0) {
            GLES20.glUniform1i(atlasLocation, 0);
            lastAtlas = 0;
        }
        if (timeLocation >= 0 && (!hasTime || timeSeconds != lastTime)) {
            GLES20.glUniform1f(timeLocation, timeSeconds);
            lastTime = timeSeconds;
            hasTime = true;
        }
        if (!hasWater || originU != lastWaterOriginU || originV != lastWaterOriginV
                || tileU != lastWaterTileU || tileV != lastWaterTileV
                || frames != lastWaterFrames) {
            if (waterOriginULocation >= 0) {
                GLES20.glUniform1f(waterOriginULocation, originU);
            }
            if (waterOriginVLocation >= 0) {
                GLES20.glUniform1f(waterOriginVLocation, originV);
            }
            if (waterTileULocation >= 0) {
                GLES20.glUniform1f(waterTileULocation, tileU);
            }
            if (waterTileVLocation >= 0) {
                GLES20.glUniform1f(waterTileVLocation, tileV);
            }
            if (waterFramesLocation >= 0) {
                GLES20.glUniform1f(waterFramesLocation, frames);
            }
            lastWaterOriginU = originU;
            lastWaterOriginV = originV;
            lastWaterTileU = tileU;
            lastWaterTileV = tileV;
            lastWaterFrames = frames;
            hasWater = true;
        }
        if (underwaterLocation >= 0 && (!hasUnderwater || underwater != lastUnderwater)) {
            GLES20.glUniform1f(underwaterLocation, underwater);
            lastUnderwater = underwater;
            hasUnderwater = true;
        }
    }

    private static boolean sameArray(float[] first, float[] second) {
        for (int index = 0; index < 16; index++) {
            if (Float.floatToIntBits(first[index]) != Float.floatToIntBits(second[index])) {
                return false;
            }
        }
        return true;
    }
}
