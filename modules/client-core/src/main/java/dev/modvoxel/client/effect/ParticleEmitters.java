package dev.modvoxel.client.effect;

import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.render.texture.AtlasSprite;

import java.util.Objects;

/**
 * 确定性突发/发射器预设为 {@link ParticleSystem}。预设消耗所属系统的种子 RNG 并通过其固定容量存储路由每个粒子。
 */
final class ParticleEmitters {

    private ParticleEmitters() {
    }

    /** 生成一个小的低速放置烟雾（类型烟雾后备）。 */
    static int spawnPlacePuff(ParticleSystem system, Vec3 center, int colorRgbValue) {
        Objects.requireNonNull(center, "center");
        validateColor(colorRgbValue);
        int spawned = 0;
        for (int index = 0; index < 8; index++) {
            double angle = system.nextDouble() * Math.PI * 2.0;
            double speed = 0.15 + system.nextDouble() * 0.35;
            double px = center.x() + (system.nextDouble() - 0.5) * 0.6;
            double py = center.y() + 0.15 + system.nextDouble() * 0.35;
            double pz = center.z() + (system.nextDouble() - 0.5) * 0.6;
            int shade = variation(colorRgbValue, index);
            float spinValue = (system.nextFloat() - 0.5f) * 2.4f;
            if (system.spawnInternal(
                    px, py, pz,
                    Math.cos(angle) * speed, 0.35 + system.nextDouble() * 0.45, Math.sin(angle) * speed,
                    0.32f + system.nextFloat() * 0.22f, 0.05f + system.nextFloat() * 0.04f, shade, 2.0f, 3.0f,
                    ParticleSystem.ParticleType.PLACE_PUFF, null, false, spinValue, 0.8f)) {
                spawned++;
            }
        }
        return spawned;
    }

    /** 生成步行或冲刺时玩家脚下有细小的地面灰尘。 */
    static int spawnFootstepDust(ParticleSystem system, Vec3 feet, int colorRgbValue, boolean sprinting) {
        Objects.requireNonNull(feet, "feet");
        validateColor(colorRgbValue);
        int amount = sprinting ? 5 : 3;
        int spawned = 0;
        for (int index = 0; index < amount; index++) {
            double px = feet.x() + (system.nextDouble() - 0.5) * 0.45;
            double py = feet.y() + 0.05 + system.nextDouble() * 0.08;
            double pz = feet.z() + (system.nextDouble() - 0.5) * 0.45;
            double vx = (system.nextDouble() - 0.5) * 0.35;
            double vz = (system.nextDouble() - 0.5) * 0.35;
            float spinValue = (system.nextFloat() - 0.5f) * 2.0f;
            if (system.spawnInternal(
                    px, py, pz, vx, 0.18 + system.nextDouble() * 0.2, vz,
                    0.28f + system.nextFloat() * 0.2f, 0.045f + system.nextFloat() * 0.035f,
                    variation(colorRgbValue, index), 1.2f, 2.8f,
                    ParticleSystem.ParticleType.DUST, null, true, spinValue, 0.7f)) {
                spawned++;
            }
        }
        return spawned;
    }

    /** 生成当玩家跌落落地时，灰尘会更宽。 */
    static int spawnLandDust(ParticleSystem system, Vec3 feet, float impact, int colorRgbValue) {
        Objects.requireNonNull(feet, "feet");
        validateColor(colorRgbValue);
        if (!Float.isFinite(impact) || impact < 0.0f) {
            throw new IllegalArgumentException("Landing impact must be finite and non-negative");
        }
        int amount = Math.min(24, 6 + Math.round(impact));
        int spawned = 0;
        for (int index = 0; index < amount; index++) {
            double angle = system.nextDouble() * Math.PI * 2.0;
            double speed = 0.4 + system.nextDouble() * Math.min(1.6, 0.4 + impact * 0.12);
            double px = feet.x() + (system.nextDouble() - 0.5) * 0.6;
            double py = feet.y() + 0.05 + system.nextDouble() * 0.1;
            double pz = feet.z() + (system.nextDouble() - 0.5) * 0.6;
            float spinValue = (system.nextFloat() - 0.5f) * 3.0f;
            if (system.spawnInternal(
                    px, py, pz,
                    Math.cos(angle) * speed, 0.2 + system.nextDouble() * 0.35, Math.sin(angle) * speed,
                    0.32f + system.nextFloat() * 0.3f, 0.05f + system.nextFloat() * 0.05f,
                    variation(colorRgbValue, index), 1.6f, 2.4f,
                    ParticleSystem.ParticleType.DUST, null, true, spinValue, 0.8f)) {
                spawned++;
            }
        }
        return spawned;
    }

    /** 生成向上闪烁，用于物品拾取。 */
    static int spawnPickupSparkle(ParticleSystem system, Vec3 position, int colorRgbValue) {
        Objects.requireNonNull(position, "position");
        validateColor(colorRgbValue);
        int spawned = 0;
        for (int index = 0; index < 10; index++) {
            double angle = system.nextDouble() * Math.PI * 2.0;
            double speed = 0.2 + system.nextDouble() * 0.45;
            double px = position.x() + (system.nextDouble() - 0.5) * 0.4;
            double py = position.y() + 0.15 + system.nextDouble() * 0.35;
            double pz = position.z() + (system.nextDouble() - 0.5) * 0.4;
            float spinValue = (system.nextFloat() - 0.5f) * 8.0f;
            if (system.spawnInternal(
                    px, py, pz,
                    Math.cos(angle) * speed, 0.55 + system.nextDouble() * 0.55, Math.sin(angle) * speed,
                    0.42f + system.nextFloat() * 0.25f, 0.04f + system.nextFloat() * 0.04f,
                    variation(colorRgbValue, index), -1.2f, 2.0f,
                    ParticleSystem.ParticleType.PICKUP, null, false, spinValue, 1.0f)) {
                spawned++;
            }
        }
        return spawned;
    }

    /** 发出小火焰并升起烟雾，点燃方块。 */
    static int spawnFlameSmoke(
            ParticleSystem system, Vec3 position, AtlasSprite flameSprite, AtlasSprite smokeSprite) {
        Objects.requireNonNull(position, "position");
        int spawned = 0;
        double px = position.x() + (system.nextDouble() - 0.5) * 0.25;
        double pz = position.z() + (system.nextDouble() - 0.5) * 0.25;
        float spinValue = (system.nextFloat() - 0.5f) * 2.5f;
        if (system.spawnInternal(
                px, position.y() + 0.05, pz,
                (system.nextDouble() - 0.5) * 0.12, 0.35 + system.nextDouble() * 0.25,
                (system.nextDouble() - 0.5) * 0.12,
                0.45f + system.nextFloat() * 0.3f, 0.07f + system.nextFloat() * 0.05f, 0xFFB24A,
                -1.4f, 1.2f, ParticleSystem.ParticleType.FLAME, flameSprite, false, spinValue, 1.0f)) {
            spawned++;
        }
        if ((system.nextFloat() < 0.65f) && system.spawnInternal(
                px + (system.nextDouble() - 0.5) * 0.2, position.y() + 0.12,
                pz + (system.nextDouble() - 0.5) * 0.2,
                (system.nextDouble() - 0.5) * 0.18, 0.4 + system.nextDouble() * 0.35,
                (system.nextDouble() - 0.5) * 0.18,
                0.9f + system.nextFloat() * 0.7f, 0.10f + system.nextFloat() * 0.08f, 0x8A8F96,
                -0.35f, 1.4f, ParticleSystem.ParticleType.SMOKE, smokeSprite, false,
                (system.nextFloat() - 0.5f) * 1.2f, 0.55f)) {
            spawned++;
        }
        return spawned;
    }

    /** 进入水中时会喷出水花。 */
    static int spawnWaterSplash(
            ParticleSystem system, Vec3 position, AtlasSprite splashSprite, AtlasSprite dropletSprite) {
        Objects.requireNonNull(position, "position");
        int spawned = 0;
        for (int index = 0; index < 6; index++) {
            double angle = system.nextDouble() * Math.PI * 2.0;
            double speed = 0.25 + system.nextDouble() * 0.7;
            AtlasSprite sprite = (index % 2 == 0) ? splashSprite : dropletSprite;
            if (system.spawnInternal(
                    position.x() + (system.nextDouble() - 0.5) * 0.35,
                    position.y() + 0.02 + system.nextDouble() * 0.12,
                    position.z() + (system.nextDouble() - 0.5) * 0.35,
                    Math.cos(angle) * speed, 0.7 + system.nextDouble() * 1.1, Math.sin(angle) * speed,
                    0.65f + system.nextFloat() * 0.55f, 0.055f + system.nextFloat() * 0.05f, 0xB8E4F7,
                    14.0f, 0.8f,
                    index % 2 == 0 ? ParticleSystem.ParticleType.SPLASH : ParticleSystem.ParticleType.DROPLET,
                    sprite, true, (system.nextFloat() - 0.5f) * 3.0f, 0.9f)) {
                spawned++;
            }
        }
        return spawned;
    }

    /** 在相机/播放器附近的水中发出气泡。 */
    static int spawnWaterBubble(ParticleSystem system, Vec3 position, AtlasSprite bubbleSprite) {
        Objects.requireNonNull(position, "position");
        float spinValue = (system.nextFloat() - 0.5f) * 1.5f;
        return system.spawnInternal(
                position.x() + (system.nextDouble() - 0.5) * 0.9,
                position.y() + 0.05 + (system.nextDouble() - 0.5) * 0.35,
                position.z() + (system.nextDouble() - 0.5) * 0.9,
                (system.nextDouble() - 0.5) * 0.08, 0.12 + system.nextDouble() * 0.12,
                (system.nextDouble() - 0.5) * 0.08,
                1.8f + system.nextFloat() * 1.2f, 0.085f + system.nextFloat() * 0.075f, 0xB8ECFA,
                -0.25f, 0.5f, ParticleSystem.ParticleType.BUBBLE, bubbleSprite, false, spinValue, 0.9f)
                ? 1 : 0;
    }

    /** 围绕中心点发射环境飘移雪花。 */
    static int spawnAmbientSnow(
            ParticleSystem system, Vec3 center, AtlasSprite snowSprite, int countValue) {
        Objects.requireNonNull(center, "center");
        if (countValue < 0) {
            throw new IllegalArgumentException("Particle count must not be negative");
        }
        int spawned = 0;
        for (int index = 0; index < countValue; index++) {
            double px = center.x() + (system.nextDouble() - 0.5) * 14.0;
            double py = center.y() + 2.0 + system.nextDouble() * 7.0;
            double pz = center.z() + (system.nextDouble() - 0.5) * 14.0;
            if (system.spawnInternal(
                    px, py, pz,
                    (system.nextDouble() - 0.5) * 0.35, -0.55 - system.nextDouble() * 0.35,
                    (system.nextDouble() - 0.5) * 0.35,
                    2.2f + system.nextFloat() * 1.8f, 0.06f + system.nextFloat() * 0.05f, 0xF4FAFF,
                    0.6f, 0.35f, ParticleSystem.ParticleType.SNOWFLAKE, snowSprite, true,
                    (system.nextFloat() - 0.5f) * 3.0f, 0.85f)) {
                spawned++;
            }
        }
        return spawned;
    }

    /** 使用方块精灵和硬度标度计数发出方块破碎碎片爆发。 */
    static int spawnBlockDebris(ParticleSystem system, Vec3 center, AtlasSprite blockSprite, float hardness) {
        Objects.requireNonNull(system, "system");
        Objects.requireNonNull(center, "center");
        if (!Float.isFinite(hardness) || hardness < 0.0f) {
            throw new IllegalArgumentException("Block hardness must be finite and non-negative");
        }
        int countValue = Math.max(5, Math.min(36, 8 + Math.round(hardness * 8.0f)));
        int spawned = 0;
        for (int index = 0; index < countValue; index++) {
            double angle = system.nextDouble() * Math.PI * 2.0;
            double horizontal = 0.7 + system.nextDouble() * 1.8 + hardness * 0.12;
            double vx = Math.cos(angle) * horizontal;
            double vz = Math.sin(angle) * horizontal;
            double vy = 1.2 + system.nextDouble() * 2.6;
            double px = center.x() + (system.nextDouble() - 0.5) * 0.7;
            double py = center.y() + (system.nextDouble() - 0.5) * 0.7;
            double pz = center.z() + (system.nextDouble() - 0.5) * 0.7;
            int shade = variation(0xFFFFFF, index);
            float lifeSeconds = 0.45f + system.nextFloat() * 0.45f;
            float sizeValue = 0.055f + system.nextFloat() * 0.06f;
            float spinValue = (system.nextFloat() - 0.5f) * 7.0f;
            if (system.spawnInternal(
                    px, py, pz, vx, vy, vz, lifeSeconds, sizeValue, shade, 14.0f, 1.8f,
                    ParticleSystem.ParticleType.BLOCK_DEBRIS, blockSprite, true, spinValue, 0.95f)) {
                spawned++;
            }
        }
        return spawned;
    }

    private static void validateColor(int colorRgbValue) {
        if ((colorRgbValue & ~0xFFFFFF) != 0) {
            throw new IllegalArgumentException(
                    "Particle colour must be 24-bit 0xRRGGBB, got 0x" + Integer.toHexString(colorRgbValue));
        }
    }

    private static int variation(int colorRgbValue, int index) {
        int delta = (index % 3) == 0 ? 22 : (index % 3) == 1 ? -18 : 8;
        int r = clamp(((colorRgbValue >>> 16) & 0xFF) + delta);
        int g = clamp(((colorRgbValue >>> 8) & 0xFF) + delta);
        int b = clamp((colorRgbValue & 0xFF) + delta);
        return (r << 16) | (g << 8) | b;
    }

    private static int clamp(int value) {
        return Math.max(0, Math.min(255, value));
    }
}
