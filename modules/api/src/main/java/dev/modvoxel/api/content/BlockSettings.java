package dev.modvoxel.api.content;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.collision.BlockShapeProvider;
import dev.modvoxel.api.collision.VoxelShape;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * {@link Block} 的不可变的面向模拟的设置。
 *
 * <p>设置描述碰撞、遮挡、破坏、光线和方块的状态属性。渲染和客户端行为故意位于此契约之外。</p>
 */
public final class BlockSettings {

    private final boolean solid;
    private final boolean fullCube;
    private final boolean opaque;
    private final boolean replaceable;
    private final boolean liquid;
    private final boolean randomTickable;
    private final boolean breakable;
    private final float hardness;
    private final int lightEmission;
    private final ToolClass requiredTool;
    private final ResourceLocation lootTable;
    private final ResourceLocation blockEntityType;
    private final BlockShapeProvider collisionShapeProvider;
    private final BlockShapeProvider outlineShapeProvider;
    private final double slipperiness;
    private final boolean climbable;
    private final double bounce;
    private final double speedFactor;
    private final boolean sinking;
    private final boolean scaffolding;
    private final boolean sticky;
    private final int experience;
    private final List<BlockProperty<?>> properties;

    private BlockSettings(Builder builder) {
        this.solid = builder.solid;
        this.fullCube = builder.fullCube;
        this.opaque = builder.opaque;
        this.replaceable = builder.replaceable;
        this.liquid = builder.liquid;
        this.randomTickable = builder.randomTickable;
        this.breakable = builder.breakable;
        this.hardness = builder.hardness;
        this.lightEmission = builder.lightEmission;
        this.requiredTool = builder.requiredTool;
        this.lootTable = builder.lootTable;
        this.blockEntityType = builder.blockEntityType;
        this.collisionShapeProvider = builder.collisionShapeProvider;
        this.outlineShapeProvider = builder.outlineShapeProvider;
        this.slipperiness = builder.slipperiness;
        this.climbable = builder.climbable;
        this.bounce = builder.bounce;
        this.speedFactor = builder.speedFactor;
        this.sinking = builder.sinking;
        this.scaffolding = builder.scaffolding;
        this.sticky = builder.sticky;
        this.experience = builder.experience;
        this.properties = List.copyOf(builder.properties);
    }

    public static Builder builder() {
        return new Builder();
    }

    public boolean solid() {
        return solid;
    }

    public boolean fullCube() {
        return fullCube;
    }

    public boolean opaque() {
        return opaque;
    }

    public boolean replaceable() {
        return replaceable;
    }

    public boolean liquid() {
        return liquid;
    }

    /**
     * 随机世界刻是否可以选择这个方块状态作为 {@code BlockRandomTickEvent}。没有任何随机可勾选状态的部分将被跳过，不合格的采样单元不会调度事件。默认为 {@code false}；方块随着增长或随机-刻行为选择加入。
     */
    public boolean randomTickable() {
        return randomTickable;
    }

    public boolean breakable() {
        return breakable;
    }

    public float hardness() {
        return hardness;
    }

    public int lightEmission() {
        return lightEmission;
    }

    public Optional<ToolClass> requiredTool() {
        return Optional.ofNullable(requiredTool);
    }

    public Optional<ResourceLocation> lootTable() {
        return Optional.ofNullable(lootTable);
    }

    /**
     * 当方块通过 {@code BlockActions.tryPlace} 放置时，在该方块的位置创建方块实体类型；方块为空，没有方块实体。
     */
    public Optional<ResourceLocation> blockEntityType() {
        return Optional.ofNullable(blockEntityType);
    }

    /** 按状态生成顺序进行属性声明。 */
    public List<BlockProperty<?>> properties() {
        return properties;
    }

    /** 自定义碰撞形状提供程序，或者对于默认的实心全立方体规则为空。 */
    public Optional<BlockShapeProvider> collisionShapeProvider() {
        return Optional.ofNullable(collisionShapeProvider);
    }

    /** 自定义轮廓/光线投射形状提供程序，或为空以回退到碰撞形状。 */
    public Optional<BlockShapeProvider> outlineShapeProvider() {
        return Optional.ofNullable(outlineShapeProvider);
    }

    /**
     * 地面湿滑程度为 {@code [0, 1]}。默认 {@code 0.6} 为法向摩擦力；冰使用接近 {@code 1} 的值来保持水平动量。
     */
    public double slipperiness() {
        return slipperiness;
    }

    /** 实体是否可以爬上这个方块（梯子、藤蔓）。 */
    public boolean climbable() {
        return climbable;
    }

    /** 当实体落在该方块上时，应用 {@code [0, 1]} 中的垂直恢复。 */
    public double bounce() {
        return bounce;
    }

    /**
     * 站在方块上或内部时应用水平移动速度倍增。低于 {@code 1} 的值会降低灵魂沙、蜂蜜和蜘蛛网的速度。
     */
    public double speedFactor() {
        return speedFactor;
    }

    /** 方块是否呈粉雪状：实体在其内部下沉且运动减慢。 */
    public boolean sinking() {
        return sinking;
    }

    /** 方块是否是脚手架：跳跃上升、潜行下降、顶板碰撞。 */
    public boolean scaffolding() {
        return scaffolding;
    }

    /** 方块是否像蜂蜜：触摸实体有水平运动阻尼。 */
    public boolean sticky() {
        return sticky;
    }

    /** 破坏方块时掉落的经验点数（0 表示没有经验掉落）。 */
    public int experience() {
        return experience;
    }

    @Override
    public String toString() {
        return "BlockSettings[solid=" + solid + ", fullCube=" + fullCube + ", opaque=" + opaque
                + ", replaceable=" + replaceable + ", liquid=" + liquid
                + ", randomTickable=" + randomTickable + ", breakable=" + breakable
                + ", hardness=" + hardness + ", light=" + lightEmission
                + ", slipperiness=" + slipperiness + ", climbable=" + climbable
                + ", bounce=" + bounce + ", speedFactor=" + speedFactor
                + ", sinking=" + sinking + ", scaffolding=" + scaffolding
                + ", sticky=" + sticky + ", properties=" + properties + "]";
    }

    /** {@link BlockSettings} 的可变构建器。 */
    public static final class Builder {

        private boolean solid = true;
        private boolean fullCube = true;
        private boolean opaque = true;
        private boolean replaceable;
        private boolean liquid;
        private boolean randomTickable;
        private boolean breakable = true;
        private float hardness = 1.0f;
        private int lightEmission;
        private ToolClass requiredTool;
        private ResourceLocation lootTable;
        private ResourceLocation blockEntityType;
        private BlockShapeProvider collisionShapeProvider;
        private BlockShapeProvider outlineShapeProvider;
        private double slipperiness = 0.6;
        private boolean climbable;
        private double bounce;
        private double speedFactor = 1.0;
        private boolean sinking;
        private boolean scaffolding;
        private boolean sticky;
        private int experience;
        private final List<BlockProperty<?>> properties = new ArrayList<>();

        private Builder() {
        }

        public Builder solid(boolean solid) {
            this.solid = solid;
            return this;
        }

        public Builder fullCube(boolean fullCube) {
            this.fullCube = fullCube;
            return this;
        }

        public Builder opaque(boolean opaque) {
            this.opaque = opaque;
            return this;
        }

        public Builder replaceable(boolean replaceable) {
            this.replaceable = replaceable;
            return this;
        }

        public Builder liquid(boolean liquid) {
            this.liquid = liquid;
            return this;
        }

        /**
         * 选择此方块为确定性随机方块刻。只有随机可勾选状态通过 {@code BlockRandomTickEvent} 调度；没有的部分将被跳过。
         */
        public Builder randomTickable(boolean randomTickable) {
            this.randomTickable = randomTickable;
            return this;
        }

        public Builder breakable(boolean breakable) {
            this.breakable = breakable;
            return this;
        }

        public Builder hardness(float hardness) {
            this.hardness = ContentValidation.finiteNonNegative(
                    hardness, "Block hardness must be finite and non-negative");
            return this;
        }

        public Builder lightEmission(int lightEmission) {
            this.lightEmission = ContentValidation.inRange(
                    lightEmission, 0, 15, "Block light emission");
            return this;
        }

        public Builder requiredTool(ToolClass requiredTool) {
            Objects.requireNonNull(requiredTool, "requiredTool");
            this.requiredTool = requiredTool;
            return this;
        }

        public Builder lootTable(ResourceLocation lootTable) {
            this.lootTable = Objects.requireNonNull(lootTable, "lootTable");
            return this;
        }

        /** 将注册的方块实体类型与方块关联。 */
        public Builder blockEntityType(ResourceLocation blockEntityType) {
            this.blockEntityType = Objects.requireNonNull(blockEntityType, "blockEntityType");
            return this;
        }

        /** 为该方块的每个状态设置一个恒定碰撞形状。 */
        public Builder collisionShape(VoxelShape shape) {
            Objects.requireNonNull(shape, "shape");
            this.collisionShapeProvider = state -> shape;
            return this;
        }

        /** 设置每状态碰撞形状提供程序。 */
        public Builder collisionShape(BlockShapeProvider provider) {
            this.collisionShapeProvider = Objects.requireNonNull(provider, "provider");
            return this;
        }

        /** 为该方块的每个状态设置一个恒定轮廓/光线投射形状。 */
        public Builder outlineShape(VoxelShape shape) {
            Objects.requireNonNull(shape, "shape");
            this.outlineShapeProvider = state -> shape;
            return this;
        }

        /** 设置每状态轮廓/光线投射形状提供者。 */
        public Builder outlineShape(BlockShapeProvider provider) {
            this.outlineShapeProvider = Objects.requireNonNull(provider, "provider");
            return this;
        }

        /** 将地面光滑度设置为 {@code [0, 1]}。 */
        public Builder slipperiness(double slipperiness) {
            this.slipperiness = ContentValidation.finiteInRange(
                    slipperiness, 0.0, 1.0, "Block slipperiness must be in [0, 1]");
            return this;
        }

        /** 将方块标记为可攀爬（梯子、藤蔓）。 */
        public Builder climbable(boolean climbable) {
            this.climbable = climbable;
            return this;
        }

        /** 将弹跳方块的垂直恢复设置为 {@code [0, 1]}。 */
        public Builder bounce(double bounce) {
            this.bounce = ContentValidation.finiteInRange(
                    bounce, 0.0, 1.0, "Block bounce must be in [0, 1]");
            return this;
        }

        /** 设置应用于此方块上或内部的水平移动速度倍增。 */
        public Builder speedFactor(double speedFactor) {
            this.speedFactor = ContentValidation.positiveFinite(
                    speedFactor, "Block speed factor must be finite and positive");
            return this;
        }

        /** 将方块标记为下沉（粉雪）。 */
        public Builder sinking(boolean sinking) {
            this.sinking = sinking;
            return this;
        }

        /** 将方块标记为类似于脚手架。 */
        public Builder scaffolding(boolean scaffolding) {
            this.scaffolding = scaffolding;
            return this;
        }

        /** 将方块标记为粘性（亲爱的）。 */
        public Builder sticky(boolean sticky) {
            this.sticky = sticky;
            return this;
        }

        /** 方块被破坏时掉落的经验点数，范围 {@code [0, 32767]}。 */
        public Builder experience(int experience) {
            if (experience < 0 || experience > 32_767) {
                throw new IllegalArgumentException(
                        "Block experience must be in [0, 32767], got " + experience);
            }
            this.experience = experience;
            return this;
        }

        /** 声明一个状态属性。属性名称在方块内必须是唯一的。 */
        public Builder property(BlockProperty<?> property) {
            Objects.requireNonNull(property, "property");
            for (BlockProperty<?> existing : properties) {
                if (existing.name().equals(property.name())) {
                    throw new IllegalArgumentException("Duplicate block property name '" + property.name() + "'");
                }
            }
            properties.add(property);
            return this;
        }

        /**
         * 构建经过验证的设置。
         *
         * @throws IllegalStateException 如果属性的笛卡尔积超过 4096 个状态
         */
        public BlockSettings build() {
            if (properties.size() > 16) {
                throw new IllegalStateException("A block may declare at most 16 state properties");
            }
            long stateCount = 1L;
            for (BlockProperty<?> property : properties) {
                stateCount *= property.values().size();
                if (stateCount > Block.MAX_STATES) {
                    throw new IllegalStateException(
                            "Block property combination produces more than " + Block.MAX_STATES + " states");
                }
            }
            return new BlockSettings(this);
        }
    }
}
