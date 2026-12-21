package dev.modvoxel.engine.entity;

/**
 * 经验证的可变健康状况、生存和空气供应状态由 {@link Entity} 拥有。
 *
 * <p>发动机内部和世界螺纹限制。所有设置器都保留 {@link Entity} 的精确公共验证范围；死亡/效果/目标协调仍处于 {@link Entity}。</p>
 */
final class EntityVitals {

    private final double maxHealth;
    private double health;
    private boolean dead;
    private int invulnerabilityTicks;
    private int foodLevel = Entity.MAX_FOOD_LEVEL;
    private float saturation = Entity.DEFAULT_SATURATION;
    private float exhaustion;
    private int airSupply = Entity.MAX_AIR_SUPPLY;

    EntityVitals(double maxHealth) {
        this.maxHealth = maxHealth;
        this.health = maxHealth;
    }

    double maxHealth() {
        return maxHealth;
    }

    double health() {
        return health;
    }

    void setHealth(double health) {
        if (!Double.isFinite(health) || health < 0.0 || health > maxHealth) {
            throw new IllegalArgumentException(
                    "Health " + health + " must be finite and in [0, " + maxHealth + "]");
        }
        this.health = health;
    }

    boolean isDead() {
        return dead;
    }

    void markDead() {
        this.dead = true;
        this.health = 0.0;
    }

    void revive(double health) {
        if (!Double.isFinite(health) || health < 0.0 || health > maxHealth) {
            throw new IllegalArgumentException(
                    "Health " + health + " must be finite and in [0, " + maxHealth + "]");
        }
        this.dead = false;
        this.health = health;
        this.invulnerabilityTicks = 0;
    }

    int invulnerabilityTicks() {
        return invulnerabilityTicks;
    }

    void setInvulnerabilityTicks(int ticks) {
        if (ticks < 0) {
            throw new IllegalArgumentException("Invulnerability ticks must be non-negative");
        }
        this.invulnerabilityTicks = ticks;
    }

    void decrementInvulnerability() {
        if (invulnerabilityTicks > 0) {
            invulnerabilityTicks--;
        }
    }

    int foodLevel() {
        return foodLevel;
    }

    void setFoodLevel(int foodLevel) {
        if (foodLevel < 0 || foodLevel > Entity.MAX_FOOD_LEVEL) {
            throw new IllegalArgumentException(
                    "foodLevel must be in [0, " + Entity.MAX_FOOD_LEVEL + "], got " + foodLevel);
        }
        this.foodLevel = foodLevel;
    }

    float saturation() {
        return saturation;
    }

    void setSaturation(float saturation) {
        if (!Float.isFinite(saturation) || saturation < 0.0f || saturation > Entity.MAX_SATURATION) {
            throw new IllegalArgumentException(
                    "saturation must be finite and in [0, " + Entity.MAX_SATURATION + "], got " + saturation);
        }
        this.saturation = saturation;
    }

    float exhaustion() {
        return exhaustion;
    }

    void setExhaustion(float exhaustion) {
        if (!Float.isFinite(exhaustion) || exhaustion < 0.0f) {
            throw new IllegalArgumentException("exhaustion must be finite and non-negative");
        }
        this.exhaustion = exhaustion;
    }

    void addExhaustion(float amount) {
        if (!Float.isFinite(amount) || amount < 0.0f) {
            throw new IllegalArgumentException("exhaustion amount must be finite and non-negative");
        }
        float next = exhaustion + amount;
        if (!Float.isFinite(next)) {
            throw new IllegalArgumentException("exhaustion overflow");
        }
        this.exhaustion = next;
    }

    int airSupply() {
        return airSupply;
    }

    void setAirSupply(int airSupply) {
        if (airSupply < 0 || airSupply > Entity.MAX_AIR_SUPPLY) {
            throw new IllegalArgumentException(
                    "airSupply must be in [0, " + Entity.MAX_AIR_SUPPLY + "], got " + airSupply);
        }
        this.airSupply = airSupply;
    }
}
