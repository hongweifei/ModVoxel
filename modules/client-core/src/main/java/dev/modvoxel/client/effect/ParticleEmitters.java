package dev.modvoxel.client.effect;

import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.render.texture.AtlasSprite;

import java.util.Objects;

/**
 * 确定性突发/发射器预设为 {@link ParticleSystem}。预设消耗所属系统的种子 RNG 并通过其固定容量存储路由每个粒子。
 *
 * <p>所有发射器参数来自 {@link ParticleConfig}；本类只保留随机序列顺序和粒子创建算法。</p>
 */
final class ParticleEmitters {

    private static final ParticleConfig CONFIG = ParticleConfig.get();

    private ParticleEmitters() {
    }

    /** 生成一个小的低速放置烟雾（类型烟雾后备）。 */
    static int spawnPlacePuff(ParticleSystem system, Vec3 center, int colorRgbValue) {
        Objects.requireNonNull(center, "center");
        validateColor(colorRgbValue);
        ParticleConfig.PlacePuff config = CONFIG.emitters().placePuff();
        int spawned = 0;
        for (int index = 0; index < config.count(); index++) {
            double angle = system.nextDouble() * Math.PI * 2.0;
            double speed = config.speedMin() + system.nextDouble() * config.speedRange();
            double px = center.x() + (system.nextDouble() - 0.5) * config.xSpread();
            double py = center.y() + config.yOffset() + system.nextDouble() * config.ySpread();
            double pz = center.z() + (system.nextDouble() - 0.5) * config.zSpread();
            int shade = variation(colorRgbValue, index);
            float spinValue = (system.nextFloat() - 0.5f) * config.spinRange();
            if (system.spawnInternal(
                    px, py, pz,
                    Math.cos(angle) * speed,
                    config.velocityYMin() + system.nextDouble() * config.velocityYRange(),
                    Math.sin(angle) * speed,
                    config.lifeMin() + system.nextFloat() * config.lifeRange(),
                    config.sizeMin() + system.nextFloat() * config.sizeRange(),
                    shade, config.gravity(), config.drag(), config.type(), null,
                    config.collide(), spinValue, config.alpha())) {
                spawned++;
            }
        }
        return spawned;
    }

    /** 生成步行或冲刺时玩家脚下有细小的地面灰尘。 */
    static int spawnFootstepDust(ParticleSystem system, Vec3 feet, int colorRgbValue, boolean sprinting) {
        Objects.requireNonNull(feet, "feet");
        validateColor(colorRgbValue);
        ParticleConfig.FootstepDust config = CONFIG.emitters().footstepDust();
        int amount = sprinting ? config.countSprint() : config.countWalk();
        int spawned = 0;
        for (int index = 0; index < amount; index++) {
            double px = feet.x() + (system.nextDouble() - 0.5) * config.xSpread();
            double py = feet.y() + config.yOffset() + system.nextDouble() * config.ySpread();
            double pz = feet.z() + (system.nextDouble() - 0.5) * config.zSpread();
            double vx = (system.nextDouble() - 0.5) * config.velocityXRange();
            double vz = (system.nextDouble() - 0.5) * config.velocityZRange();
            float spinValue = (system.nextFloat() - 0.5f) * config.spinRange();
            if (system.spawnInternal(
                    px, py, pz, vx,
                    config.velocityYMin() + system.nextDouble() * config.velocityYRange(),
                    vz,
                    config.lifeMin() + system.nextFloat() * config.lifeRange(),
                    config.sizeMin() + system.nextFloat() * config.sizeRange(),
                    variation(colorRgbValue, index), config.gravity(), config.drag(),
                    config.type(), null, config.collide(), spinValue, config.alpha())) {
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
        ParticleConfig.LandDust config = CONFIG.emitters().landDust();
        int amount = Math.min(config.countMax(),
                config.countBase() + Math.round(impact * config.countImpactMultiplier()));
        int spawned = 0;
        for (int index = 0; index < amount; index++) {
            double angle = system.nextDouble() * Math.PI * 2.0;
            double speed = config.speedBase() + system.nextDouble() * Math.min(
                    config.speedCap(), config.impactSpeedBase() + impact * config.impactSpeedFactor());
            double px = feet.x() + (system.nextDouble() - 0.5) * config.xSpread();
            double py = feet.y() + config.yOffset() + system.nextDouble() * config.ySpread();
            double pz = feet.z() + (system.nextDouble() - 0.5) * config.zSpread();
            float spinValue = (system.nextFloat() - 0.5f) * config.spinRange();
            if (system.spawnInternal(
                    px, py, pz,
                    Math.cos(angle) * speed,
                    config.velocityYMin() + system.nextDouble() * config.velocityYRange(),
                    Math.sin(angle) * speed,
                    config.lifeMin() + system.nextFloat() * config.lifeRange(),
                    config.sizeMin() + system.nextFloat() * config.sizeRange(),
                    variation(colorRgbValue, index), config.gravity(), config.drag(),
                    config.type(), null, config.collide(), spinValue, config.alpha())) {
                spawned++;
            }
        }
        return spawned;
    }

    /** 生成向上闪烁，用于物品拾取。 */
    static int spawnPickupSparkle(ParticleSystem system, Vec3 position, int colorRgbValue) {
        Objects.requireNonNull(position, "position");
        validateColor(colorRgbValue);
        ParticleConfig.PickupSparkle config = CONFIG.emitters().pickupSparkle();
        int spawned = 0;
        for (int index = 0; index < config.count(); index++) {
            double angle = system.nextDouble() * Math.PI * 2.0;
            double speed = config.speedMin() + system.nextDouble() * config.speedRange();
            double px = position.x() + (system.nextDouble() - 0.5) * config.xSpread();
            double py = position.y() + config.yOffset() + system.nextDouble() * config.ySpread();
            double pz = position.z() + (system.nextDouble() - 0.5) * config.zSpread();
            float spinValue = (system.nextFloat() - 0.5f) * config.spinRange();
            if (system.spawnInternal(
                    px, py, pz,
                    Math.cos(angle) * speed,
                    config.velocityYMin() + system.nextDouble() * config.velocityYRange(),
                    Math.sin(angle) * speed,
                    config.lifeMin() + system.nextFloat() * config.lifeRange(),
                    config.sizeMin() + system.nextFloat() * config.sizeRange(),
                    variation(colorRgbValue, index), config.gravity(), config.drag(),
                    config.type(), null, config.collide(), spinValue, config.alpha())) {
                spawned++;
            }
        }
        return spawned;
    }

    /** 发出小火焰并升起烟雾，点燃方块。 */
    static int spawnFlameSmoke(
            ParticleSystem system, Vec3 position, AtlasSprite flameSprite, AtlasSprite smokeSprite) {
        Objects.requireNonNull(position, "position");
        ParticleConfig.Flame fuel = CONFIG.emitters().flameSmoke().flame();
        ParticleConfig.Smoke smoke = CONFIG.emitters().flameSmoke().smoke();
        int spawned = 0;
        double px = position.x() + (system.nextDouble() - 0.5) * fuel.xSpread();
        double pz = position.z() + (system.nextDouble() - 0.5) * fuel.zSpread();
        float spinValue = (system.nextFloat() - 0.5f) * fuel.spinRange();
        if (system.spawnInternal(
                px, position.y() + fuel.yOffset(), pz,
                (system.nextDouble() - 0.5) * fuel.velocityXRange(),
                fuel.velocityYMin() + system.nextDouble() * fuel.velocityYRange(),
                (system.nextDouble() - 0.5) * fuel.velocityZRange(),
                fuel.lifeMin() + system.nextFloat() * fuel.lifeRange(),
                fuel.sizeMin() + system.nextFloat() * fuel.sizeRange(),
                fuel.color(), fuel.gravity(), fuel.drag(), fuel.type(), flameSprite,
                fuel.collide(), spinValue, fuel.alpha())) {
            spawned++;
        }
        if ((system.nextFloat() < smoke.probability()) && system.spawnInternal(
                px + (system.nextDouble() - 0.5) * smoke.spreadOffset(),
                position.y() + smoke.yOffset(),
                pz + (system.nextDouble() - 0.5) * smoke.spreadOffset(),
                (system.nextDouble() - 0.5) * smoke.velocityXRange(),
                smoke.velocityYMin() + system.nextDouble() * smoke.velocityYRange(),
                (system.nextDouble() - 0.5) * smoke.velocityZRange(),
                smoke.lifeMin() + system.nextFloat() * smoke.lifeRange(),
                smoke.sizeMin() + system.nextFloat() * smoke.sizeRange(),
                smoke.color(), smoke.gravity(), smoke.drag(), smoke.type(), smokeSprite,
                smoke.collide(), (system.nextFloat() - 0.5f) * smoke.spinRange(),
                smoke.alpha())) {
            spawned++;
        }
        return spawned;
    }

    /** 进入水中时会喷出水花。 */
    static int spawnWaterSplash(
            ParticleSystem system, Vec3 position, AtlasSprite splashSprite, AtlasSprite dropletSprite) {
        Objects.requireNonNull(position, "position");
        ParticleConfig.WaterSplash config = CONFIG.emitters().waterSplash();
        int spawned = 0;
        for (int index = 0; index < config.count(); index++) {
            double angle = system.nextDouble() * Math.PI * 2.0;
            double speed = config.speedMin() + system.nextDouble() * config.speedRange();
            boolean even = (index % 2 == 0);
            AtlasSprite sprite = even ? splashSprite : dropletSprite;
            if (system.spawnInternal(
                    position.x() + (system.nextDouble() - 0.5) * config.xSpread(),
                    position.y() + config.yOffset() + system.nextDouble() * config.ySpread(),
                    position.z() + (system.nextDouble() - 0.5) * config.zSpread(),
                    Math.cos(angle) * speed,
                    config.velocityYMin() + system.nextDouble() * config.velocityYRange(),
                    Math.sin(angle) * speed,
                    config.lifeMin() + system.nextFloat() * config.lifeRange(),
                    config.sizeMin() + system.nextFloat() * config.sizeRange(),
                    config.color(), config.gravity(), config.drag(),
                    even ? config.typeEven() : config.typeOdd(), sprite, config.collide(),
                    (system.nextFloat() - 0.5f) * config.spinRange(), config.alpha())) {
                spawned++;
            }
        }
        return spawned;
    }

    /** 在相机/播放器附近的水中发出气泡。 */
    static int spawnWaterBubble(ParticleSystem system, Vec3 position, AtlasSprite bubbleSprite) {
        Objects.requireNonNull(position, "position");
        ParticleConfig.WaterBubble config = CONFIG.emitters().waterBubble();
        int spawned = 0;
        for (int index = 0; index < config.count(); index++) {
            float spinValue = (system.nextFloat() - 0.5f) * config.spinRange();
            if (system.spawnInternal(
                    position.x() + (system.nextDouble() - 0.5) * config.xSpread(),
                    position.y() + config.yOffset() + (system.nextDouble() - 0.5) * config.ySpread(),
                    position.z() + (system.nextDouble() - 0.5) * config.zSpread(),
                    (system.nextDouble() - 0.5) * config.velocityXRange(),
                    config.velocityYMin() + system.nextDouble() * config.velocityYRange(),
                    (system.nextDouble() - 0.5) * config.velocityZRange(),
                    config.lifeMin() + system.nextFloat() * config.lifeRange(),
                    config.sizeMin() + system.nextFloat() * config.sizeRange(),
                    config.color(), config.gravity(), config.drag(), config.type(), bubbleSprite,
                    config.collide(), spinValue, config.alpha())) {
                spawned++;
            }
        }
        return spawned;
    }

    /** 围绕中心点发射环境飘移雪花。 */
    static int spawnAmbientSnow(
            ParticleSystem system, Vec3 center, AtlasSprite snowSprite, int countValue) {
        Objects.requireNonNull(center, "center");
        if (countValue < 0) {
            throw new IllegalArgumentException("Particle count must not be negative");
        }
        ParticleConfig.AmbientSnow config = CONFIG.emitters().ambientSnow();
        int spawned = 0;
        for (int index = 0; index < countValue; index++) {
            double px = center.x() + (system.nextDouble() - 0.5) * config.xSpread();
            double py = center.y() + config.yOffset() + system.nextDouble() * config.ySpread();
            double pz = center.z() + (system.nextDouble() - 0.5) * config.zSpread();
            if (system.spawnInternal(
                    px, py, pz,
                    (system.nextDouble() - 0.5) * config.velocityXRange(),
                    -config.velocityYBase() - system.nextDouble() * config.velocityYRange(),
                    (system.nextDouble() - 0.5) * config.velocityZRange(),
                    config.lifeMin() + system.nextFloat() * config.lifeRange(),
                    config.sizeMin() + system.nextFloat() * config.sizeRange(),
                    config.color(), config.gravity(), config.drag(), config.type(), snowSprite,
                    config.collide(), (system.nextFloat() - 0.5f) * config.spinRange(),
                    config.alpha())) {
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
        ParticleConfig.BlockDebris config = CONFIG.emitters().blockDebris();
        int countValue = Math.max(config.countMin(), Math.min(config.countMax(),
                config.countBase() + Math.round(hardness * config.countHardnessFactor())));
        int spawned = 0;
        for (int index = 0; index < countValue; index++) {
            double angle = system.nextDouble() * Math.PI * 2.0;
            double horizontal = config.horizontalBase() + system.nextDouble() * config.horizontalRandom()
                    + hardness * config.hardnessHorizontalFactor();
            double vx = Math.cos(angle) * horizontal;
            double vz = Math.sin(angle) * horizontal;
            double vy = config.velocityYMin() + system.nextDouble() * config.velocityYRange();
            double px = center.x() + (system.nextDouble() - 0.5) * config.xSpread();
            double py = center.y() + (system.nextDouble() - 0.5) * config.ySpread();
            double pz = center.z() + (system.nextDouble() - 0.5) * config.zSpread();
            int shade = variation(config.shadeColor(), index);
            float lifeSeconds = config.lifeMin() + system.nextFloat() * config.lifeRange();
            float sizeValue = config.sizeMin() + system.nextFloat() * config.sizeRange();
            float spinValue = (system.nextFloat() - 0.5f) * config.spinRange();
            if (system.spawnInternal(
                    px, py, pz, vx, vy, vz, lifeSeconds, sizeValue, shade,
                    config.gravity(), config.drag(), config.type(), blockSprite,
                    config.collide(), spinValue, config.alpha())) {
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
        int delta = CONFIG.variation().delta(index);
        int r = clamp(((colorRgbValue >>> 16) & 0xFF) + delta);
        int g = clamp(((colorRgbValue >>> 8) & 0xFF) + delta);
        int b = clamp((colorRgbValue & 0xFF) + delta);
        return (r << 16) | (g << 8) | b;
    }

    private static int clamp(int value) {
        return Math.max(0, Math.min(255, value));
    }
}
