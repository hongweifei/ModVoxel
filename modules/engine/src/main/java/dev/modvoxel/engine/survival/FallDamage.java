package dev.modvoxel.engine.survival;

import dev.modvoxel.api.gameplay.DamageKind;
import dev.modvoxel.api.gameplay.DamageSource;
import dev.modvoxel.engine.combat.Combat;
import dev.modvoxel.engine.entity.DamageResult;
import dev.modvoxel.engine.entity.Entity;
import dev.modvoxel.engine.world.World;

import java.util.Objects;

/**
 * 共享的坠落距离累计与落地伤害规则。实体离地后取最高脚部高度与当前脚部高度之差作为
 * 坠落距离；落地时超过 {@value #SAFE_FALL_DISTANCE} 格的部分每格造成 1 点（半颗心）
 * 伤害。液体、攀爬、脚手架、细雪、飞行或缓降会重置累计距离。
 */
public final class FallDamage {

    /** 不造成伤害的最大坠落距离（格）。 */
    public static final double SAFE_FALL_DISTANCE = 3.0;

    private FallDamage() {
    }

    /**
     * 将累计坠落距离换算为伤害点数（1 点 = 半颗心）。
     */
    public static double damageFor(double fallDistance) {
        if (!Double.isFinite(fallDistance) || fallDistance < 0.0) {
            throw new IllegalArgumentException(
                    "Fall distance must be finite and non-negative, got " + fallDistance);
        }
        double excess = fallDistance - SAFE_FALL_DISTANCE;
        if (excess <= 0.0) {
            return 0.0;
        }
        return Math.ceil(excess);
    }

    /**
     * 使用 {@link Combat} 对实体施加落地伤害。伤害类别为 {@link DamageKind#FALL}，
     * 忽略护甲并遵守 {@code EntityDamageEvent} 取消与无敌窗口规则。
     */
    public static DamageResult apply(World world, Entity entity, double fallDistance) {
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(entity, "entity");
        double damage = damageFor(fallDistance);
        if (damage <= 0.0 || entity.isDead()) {
            return DamageResult.ignored(entity.health());
        }
        return Combat.damage(
                world,
                entity,
                DamageSource.of(DamageKind.FALL).bypassingArmor(),
                damage);
    }

    /**
     * 实体或服务端玩家共用的确定性坠落跟踪器。
     */
    public static final class Tracker {

        private boolean initialized;
        private boolean airborne;
        private double highestY;
        private double fallDistance;

        public Tracker() {
        }

        public Tracker(double startY) {
            reset(startY);
        }

        /**
         * 观察一帧/一次移动后的脚部高度与落地状态。
         *
         * @param y 当前脚部世界 Y
         * @param onGround 当前是否落地
         * @param immune 当前是否处于液体、攀爬、飞行、缓降等坠落保护状态
         * @return 本次落地产生的坠落距离，不落地或未超过安全距离时为 0
         */
        public double observe(double y, boolean onGround, boolean immune) {
            if (!Double.isFinite(y)) {
                throw new IllegalArgumentException("Y must be finite, got " + y);
            }
            if (immune) {
                reset(y);
                return 0.0;
            }
            if (!initialized) {
                initialized = true;
                highestY = y;
                fallDistance = 0.0;
                airborne = !onGround;
                return 0.0;
            }
            if (onGround) {
                double landedDistance = airborne
                        ? Math.max(fallDistance, highestY - y) : 0.0;
                airborne = false;
                highestY = y;
                fallDistance = 0.0;
                return landedDistance;
            }
            if (!airborne) {
                airborne = true;
                highestY = y;
                fallDistance = 0.0;
            } else if (y > highestY) {
                highestY = y;
            }
            double drop = highestY - y;
            if (drop > fallDistance) {
                fallDistance = drop;
            }
            return 0.0;
        }

        public void reset() {
            initialized = false;
            airborne = false;
            highestY = 0.0;
            fallDistance = 0.0;
        }

        public void reset(double y) {
            if (!Double.isFinite(y)) {
                throw new IllegalArgumentException("Y must be finite, got " + y);
            }
            initialized = true;
            airborne = false;
            highestY = y;
            fallDistance = 0.0;
        }

        public boolean initialized() {
            return initialized;
        }

        public boolean airborne() {
            return airborne;
        }

        public double fallDistance() {
            return fallDistance;
        }

        public double highestY() {
            return highestY;
        }
    }
}
