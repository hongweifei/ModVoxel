package dev.modvoxel.api.content;

import java.util.Objects;

/**
 * 已注册的 {@link Fluid} 的不可变模拟和表示属性。
 *
 * <p>流量计时和到达故意由数据驱动：{@code flowDistance} 限制方块中的水平到达，{@code tickDelay} 是流体更新之间的调度延迟，并且物理值按模拟刻表示。{@code swimSpeed} 是水平游泳速度乘数，{@code swimUpAcceleration}/{@code swimDownAcceleration} 是每刻垂直游泳加速度。每 {@code damageIntervalTicks} 就会造成伤害，而实体会与流体重叠。</p>
 */
public final class FluidSettings {

    private final int flowDistance;
    private final int tickDelay;
    private final int lightEmission;
    private final int fogColor;
    private final double fogDensity;
    private final int tint;
    private final boolean translucent;
    private final double density;
    private final double viscosity;
    private final double drag;
    private final double buoyancy;
    private final double gravityFactor;
    private final double swimSpeed;
    private final double swimUpAcceleration;
    private final double swimDownAcceleration;
    private final double damagePerSecond;
    private final int damageIntervalTicks;
    private final boolean drowns;
    private final int airDrainPerTick;
    private final boolean extinguishesFire;
    private final boolean ignites;
    private final boolean infiniteSource;
    private final boolean pushesEntities;
    private final String levelPropertyName;
    private final String fallingPropertyName;
    private final int sourceLevel;

    private FluidSettings(Builder builder) {
        this.flowDistance = builder.flowDistance;
        this.tickDelay = builder.tickDelay;
        this.lightEmission = builder.lightEmission;
        this.fogColor = builder.fogColor;
        this.fogDensity = builder.fogDensity;
        this.tint = builder.tint;
        this.translucent = builder.translucent;
        this.density = builder.density;
        this.viscosity = builder.viscosity;
        this.drag = builder.drag;
        this.buoyancy = builder.buoyancy;
        this.gravityFactor = builder.gravityFactor;
        this.swimSpeed = builder.swimSpeed;
        this.swimUpAcceleration = builder.swimUpAcceleration;
        this.swimDownAcceleration = builder.swimDownAcceleration;
        this.damagePerSecond = builder.damagePerSecond;
        this.damageIntervalTicks = builder.damageIntervalTicks;
        this.drowns = builder.drowns;
        this.airDrainPerTick = builder.airDrainPerTick;
        this.extinguishesFire = builder.extinguishesFire;
        this.ignites = builder.ignites;
        this.infiniteSource = builder.infiniteSource;
        this.pushesEntities = builder.pushesEntities;
        this.levelPropertyName = builder.levelPropertyName;
        this.fallingPropertyName = builder.fallingPropertyName;
        this.sourceLevel = builder.sourceLevel;
    }

    public static Builder builder() {
        return new Builder();
    }

    public int flowDistance() { return flowDistance; }
    public int tickDelay() { return tickDelay; }
    public int lightEmission() { return lightEmission; }
    public int fogColor() { return fogColor; }
    public double fogDensity() { return fogDensity; }
    public int tint() { return tint; }
    public boolean translucent() { return translucent; }
    public double density() { return density; }
    public double viscosity() { return viscosity; }
    public double drag() { return drag; }
    public double buoyancy() { return buoyancy; }
    public double gravityFactor() { return gravityFactor; }
    public double swimSpeed() { return swimSpeed; }
    public double swimUpAcceleration() { return swimUpAcceleration; }
    public double swimDownAcceleration() { return swimDownAcceleration; }
    public double damagePerSecond() { return damagePerSecond; }
    public int damageIntervalTicks() { return damageIntervalTicks; }
    public boolean drowns() { return drowns; }
    public int airDrainPerTick() { return airDrainPerTick; }
    public boolean extinguishesFire() { return extinguishesFire; }
    public boolean ignites() { return ignites; }
    public boolean infiniteSource() { return infiniteSource; }
    public boolean pushesEntities() { return pushesEntities; }
    public String levelPropertyName() { return levelPropertyName; }
    public String fallingPropertyName() { return fallingPropertyName; }
    public int sourceLevel() { return sourceLevel; }

    /** {@link FluidSettings} 的可变构建器。 */
    public static final class Builder {
        private int flowDistance = 7;
        private int tickDelay = 5;
        private int lightEmission;
        private int fogColor = 0x3F76E4;
        private double fogDensity = 0.2;
        private int tint = 0x3F76E4;
        private boolean translucent = true;
        private double density = 1.0;
        private double viscosity = 1.0;
        private double drag = 0.8;
        private double buoyancy = 0.01;
        private double gravityFactor = 0.25;
        private double swimSpeed = 0.55;
        private double swimUpAcceleration = 0.12;
        private double swimDownAcceleration = 0.08;
        private double damagePerSecond;
        private int damageIntervalTicks = 20;
        private boolean drowns;
        private int airDrainPerTick = 1;
        private boolean extinguishesFire;
        private boolean ignites;
        private boolean infiniteSource;
        private boolean pushesEntities;
        private String levelPropertyName = "level";
        private String fallingPropertyName = "falling";
        private int sourceLevel = 8;

        private Builder() {
        }

        public Builder flowDistance(int flowDistance) {
            if (flowDistance < 0) {
                throw new IllegalArgumentException("flowDistance must be non-negative");
            }
            this.flowDistance = flowDistance;
            return this;
        }

        public Builder tickDelay(int tickDelay) {
            if (tickDelay < 1) {
                throw new IllegalArgumentException("tickDelay must be positive");
            }
            this.tickDelay = tickDelay;
            return this;
        }

        public Builder lightEmission(int lightEmission) {
            this.lightEmission = ContentValidation.inRange(lightEmission, 0, 15, "lightEmission");
            return this;
        }

        public Builder fogColor(int fogColor) {
            this.fogColor = ContentValidation.rgb(fogColor, "fogColor");
            return this;
        }

        public Builder fogDensity(double fogDensity) {
            this.fogDensity = ContentValidation.finiteNonNegative(
                    fogDensity, "fogDensity must be finite and non-negative");
            return this;
        }

        public Builder tint(int tint) {
            this.tint = ContentValidation.rgb(tint, "tint");
            return this;
        }

        public Builder translucent(boolean translucent) {
            this.translucent = translucent;
            return this;
        }

        public Builder density(double density) {
            this.density = ContentValidation.positiveFinite(
                    density, "density must be finite and positive");
            return this;
        }

        public Builder viscosity(double viscosity) {
            this.viscosity = ContentValidation.positiveFinite(
                    viscosity, "viscosity must be finite and positive");
            return this;
        }

        public Builder drag(double drag) {
            this.drag = ContentValidation.finiteInRange(
                    drag, 0.0, 1.0, "drag must be finite and in [0, 1]");
            return this;
        }

        public Builder buoyancy(double buoyancy) {
            this.buoyancy = ContentValidation.finiteNonNegative(
                    buoyancy, "buoyancy must be finite and non-negative");
            return this;
        }

        public Builder gravityFactor(double gravityFactor) {
            this.gravityFactor = ContentValidation.finiteInRange(
                    gravityFactor, 0.0, 1.0, "gravityFactor must be finite and in [0, 1]");
            return this;
        }

        public Builder swimSpeed(double swimSpeed) {
            this.swimSpeed = ContentValidation.finiteNonNegative(
                    swimSpeed, "swimSpeed must be finite and non-negative");
            return this;
        }

        public Builder swimUpAcceleration(double swimUpAcceleration) {
            this.swimUpAcceleration = ContentValidation.finiteNonNegative(
                    swimUpAcceleration, "swimUpAcceleration must be finite and non-negative");
            return this;
        }

        public Builder swimDownAcceleration(double swimDownAcceleration) {
            this.swimDownAcceleration = ContentValidation.finiteNonNegative(
                    swimDownAcceleration, "swimDownAcceleration must be finite and non-negative");
            return this;
        }

        public Builder damagePerSecond(double damagePerSecond) {
            this.damagePerSecond = ContentValidation.finiteNonNegative(
                    damagePerSecond, "damagePerSecond must be finite and non-negative");
            return this;
        }

        public Builder damageIntervalTicks(int damageIntervalTicks) {
            if (damageIntervalTicks < 1) {
                throw new IllegalArgumentException("damageIntervalTicks must be positive");
            }
            this.damageIntervalTicks = damageIntervalTicks;
            return this;
        }

        public Builder drowns(boolean drowns) {
            this.drowns = drowns;
            return this;
        }

        public Builder airDrainPerTick(int airDrainPerTick) {
            if (airDrainPerTick < 0) {
                throw new IllegalArgumentException("airDrainPerTick must be non-negative");
            }
            this.airDrainPerTick = airDrainPerTick;
            return this;
        }

        public Builder extinguishesFire(boolean extinguishesFire) {
            this.extinguishesFire = extinguishesFire;
            return this;
        }

        public Builder ignites(boolean ignites) {
            this.ignites = ignites;
            return this;
        }

        public Builder infiniteSource(boolean infiniteSource) {
            this.infiniteSource = infiniteSource;
            return this;
        }

        public Builder pushesEntities(boolean pushesEntities) {
            this.pushesEntities = pushesEntities;
            return this;
        }

        public Builder levelPropertyName(String levelPropertyName) {
            this.levelPropertyName = requireName(levelPropertyName, "levelPropertyName");
            return this;
        }

        public Builder fallingPropertyName(String fallingPropertyName) {
            this.fallingPropertyName = requireName(fallingPropertyName, "fallingPropertyName");
            return this;
        }

        public Builder sourceLevel(int sourceLevel) {
            if (sourceLevel < 1) {
                throw new IllegalArgumentException("sourceLevel must be positive");
            }
            this.sourceLevel = sourceLevel;
            return this;
        }

        public FluidSettings build() {
            return new FluidSettings(this);
        }

        private static String requireName(String name, String label) {
            Objects.requireNonNull(name, label);
            if (name.isEmpty()) {
                throw new IllegalArgumentException(label + " must not be empty");
            }
            return name;
        }
    }
}
