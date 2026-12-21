package dev.modvoxel.client.world;

import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.client.scene.EnvironmentState;
import dev.modvoxel.client.scene.HotbarSlot;
import dev.modvoxel.client.scene.SceneState;
import dev.modvoxel.client.scene.UnderwaterState;
import dev.modvoxel.render.scene.Camera;

/** 缓存-可重复使用 HUD 和天空帧网格的调号。 */
final class HudSignatures {
    private static final int HOTBAR_SLOTS = SceneState.HOTBAR_SLOTS;

    private HudSignatures() {
    }

    static long computeHudSignature(
            int width,
            int height,
            SceneState state,
            UnderwaterState underwater) {
        long hash = 0xCBF29CE484222325L;
        hash = mix(hash, width);
        hash = mix(hash, height);
        hash = mix(hash, state.selectedHotbarSlot());
        for (int index = 0; index < HOTBAR_SLOTS; index++) {
            HotbarSlot slot = state.hotbarSlot(index);
            hash = mix(hash, slot.colorRgb());
            hash = mix(hash, slot.count());
            hash = mix(hash, slot.name().hashCode());
        }
        hash = mix(hash, underwater.underwater() ? 1 : 0);
        if (underwater.underwater()) {
            hash = mix(hash, Float.floatToIntBits(underwater.fogColor().red()));
            hash = mix(hash, Float.floatToIntBits(underwater.fogColor().green()));
            hash = mix(hash, Float.floatToIntBits(underwater.fogColor().blue()));
            hash = mix(hash, Float.floatToIntBits(underwater.fogStartFraction()));
            hash = mix(hash, Float.floatToIntBits(underwater.fogEndFraction()));
            hash = mix(hash, Float.floatToIntBits(underwater.tintAlpha()));
            hash = mix(hash, Float.floatToIntBits(underwater.ambientScale()));
            hash = mix(hash, Float.floatToIntBits(underwater.strength()));
        }
        return hash;
    }

    static long computeSkySignature(
            int width,
            int height,
            EnvironmentState environment,
            Camera camera,
            UnderwaterState underwater) {
        long hash = 0xCBF29CE484222325L;
        hash = mix(hash, width);
        hash = mix(hash, height);
        boolean hasSky = !underwater.hideSky() || underwater.strength() < 1.0f;
        hash = mix(hash, hasSky ? 1 : 0);
        if (hasSky) {
            hash = mix(hash, Float.floatToIntBits(environment.timeOfDay()));
            Vec3 position = camera.position();
            hash = mix(hash, Double.doubleToLongBits(position.x()));
            hash = mix(hash, Double.doubleToLongBits(position.y()));
            hash = mix(hash, Double.doubleToLongBits(position.z()));
            hash = mix(hash, Float.floatToIntBits(camera.yawDegrees()));
            hash = mix(hash, Float.floatToIntBits(camera.pitchDegrees()));
            hash = mix(hash, Float.floatToIntBits(camera.fovDegrees()));
            hash = mix(hash, Float.floatToIntBits(camera.near()));
            hash = mix(hash, Float.floatToIntBits(camera.far()));
            if (underwater.hideSky()) {
                hash = mix(hash, Float.floatToIntBits(underwater.strength()));
            }
        }
        return hash;
    }

    static long computeSignature(
            int width,
            int height,
            SceneState state,
            EnvironmentState environment,
            Camera camera,
            UnderwaterState underwater) {
        long hash = 0xCBF29CE484222325L;
        hash = mix(hash, width);
        hash = mix(hash, height);
        hash = mix(hash, state.selectedHotbarSlot());
        for (int index = 0; index < HOTBAR_SLOTS; index++) {
            HotbarSlot slot = state.hotbarSlot(index);
            hash = mix(hash, slot.colorRgb());
            hash = mix(hash, slot.count());
            hash = mix(hash, slot.name().hashCode());
        }
        boolean hasSky = environment != null && camera != null
                && (!underwater.hideSky() || underwater.strength() < 1.0f);
        hash = mix(hash, hasSky ? 1 : 0);
        if (hasSky) {
            hash = mix(hash, Float.floatToIntBits(environment.timeOfDay()));
            Vec3 position = camera.position();
            hash = mix(hash, Double.doubleToLongBits(position.x()));
            hash = mix(hash, Double.doubleToLongBits(position.y()));
            hash = mix(hash, Double.doubleToLongBits(position.z()));
            hash = mix(hash, Float.floatToIntBits(camera.yawDegrees()));
            hash = mix(hash, Float.floatToIntBits(camera.pitchDegrees()));
            hash = mix(hash, Float.floatToIntBits(camera.fovDegrees()));
            hash = mix(hash, Float.floatToIntBits(camera.near()));
            hash = mix(hash, Float.floatToIntBits(camera.far()));
            if (underwater.hideSky()) {
                hash = mix(hash, Float.floatToIntBits(underwater.strength()));
            }
        }
        hash = mix(hash, underwater.underwater() ? 1 : 0);
        if (underwater.underwater()) {
            hash = mix(hash, Float.floatToIntBits(underwater.fogColor().red()));
            hash = mix(hash, Float.floatToIntBits(underwater.fogColor().green()));
            hash = mix(hash, Float.floatToIntBits(underwater.fogColor().blue()));
            hash = mix(hash, Float.floatToIntBits(underwater.fogStartFraction()));
            hash = mix(hash, Float.floatToIntBits(underwater.fogEndFraction()));
            hash = mix(hash, Float.floatToIntBits(underwater.tintAlpha()));
            hash = mix(hash, Float.floatToIntBits(underwater.ambientScale()));
            hash = mix(hash, Float.floatToIntBits(underwater.strength()));
        }
        return hash;
    }

    static long mix(long hash, long value) {
        return (hash ^ value) * 0x100000001B3L;
    }
}
