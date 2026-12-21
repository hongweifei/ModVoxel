package dev.modvoxel.api.content;

import dev.modvoxel.api.ResourceLocation;

import java.util.Objects;
import java.util.Optional;

/**
 * 不可变的物品定义设置。
 */
public final class ItemSettings {

    /** 引擎接受的最大堆栈大小。 */
    public static final int MAX_STACK_SIZE = 99;
    public static final int MAX_ARMOR_POINTS = 30;
    public static final double MAX_ARMOR_TOUGHNESS = 20.0;
    public static final int MAX_NUTRITION = 20;
    public static final int MAX_FOOD_SATURATION = 20;
    public static final int MAX_USE_DURATION_TICKS = 72_000;
    public static final int MAX_FUEL_TICKS = 1_000_000;

    private final int maxStackSize;
    private final int maxDamage;
    private final ToolSpec tool;
    private final ResourceLocation placeableBlock;
    private final ResourceLocation spawnEntity;
    private final EquipmentSlot equipmentSlot;
    private final int armorPoints;
    private final double armorToughness;
    private final int nutrition;
    private final float saturation;
    private final int useDurationTicks;
    private final int fuelTicks;

    private ItemSettings(Builder builder) {
        this.maxStackSize = builder.maxStackSize;
        this.maxDamage = builder.maxDamage;
        this.tool = builder.tool;
        this.placeableBlock = builder.placeableBlock;
        this.spawnEntity = builder.spawnEntity;
        this.equipmentSlot = builder.equipmentSlot;
        this.armorPoints = builder.armorPoints;
        this.armorToughness = builder.armorToughness;
        this.nutrition = builder.nutrition;
        this.saturation = builder.saturation;
        this.useDurationTicks = builder.useDurationTicks;
        this.fuelTicks = builder.fuelTicks;
    }

    public static Builder builder() {
        return new Builder();
    }

    public int maxStackSize() {
        return maxStackSize;
    }

    /** 物品断裂前的最大伤害；零表示物品不可损坏。 */
    public int maxDamage() {
        return maxDamage;
    }

    public Optional<ToolSpec> tool() {
        return Optional.ofNullable(tool);
    }

    /** 当此物品用于可替换的方块时，放置方块；如果不是方块物品，则为空。 */
    public Optional<ResourceLocation> placeableBlock() {
        return Optional.ofNullable(placeableBlock);
    }

    /** 当这个物品用作生成蛋时，实体类型生成；普通物品为空。 */
    public Optional<ResourceLocation> spawnEntity() {
        return Optional.ofNullable(spawnEntity);
    }

    /** 此物品的主要设备槽位，或物品为空，未声明槽位。 */
    public Optional<EquipmentSlot> equipmentSlot() {
        return Optional.ofNullable(equipmentSlot);
    }

    /** 装备盔甲槽位时可获得护甲点。 */
    public int armorPoints() {
        return armorPoints;
    }

    /** 伤害减轻公式使用的装甲韧性。 */
    public double armorToughness() {
        return armorToughness;
    }

    /** 以半心单位（0..20）恢复食物。 */
    public int nutrition() {
        return nutrition;
    }

    /** 一份恢复饱和度。 */
    public float saturation() {
        return saturation;
    }

    /** 食用一份需要刻；非消耗品为零。 */
    public int useDurationTicks() {
        return useDurationTicks;
    }

    /** 刻的炉子燃烧持续时间由 1 个物品授予；零意味着不是燃料。 */
    public int fuelTicks() {
        return fuelTicks;
    }

    public boolean isArmor() {
        return armorPoints > 0;
    }

    public boolean isConsumable() {
        return nutrition > 0 && useDurationTicks > 0;
    }

    public boolean isFuel() {
        return fuelTicks > 0;
    }

    public boolean hasEquipmentSlot() {
        return equipmentSlot != null;
    }

    @Override
    public String toString() {
        return "ItemSettings[maxStack=" + maxStackSize + ", maxDamage=" + maxDamage
                + ", slot=" + equipmentSlot + ", armor=" + armorPoints + ", fuel=" + fuelTicks + "]";
    }

    /** {@link ItemSettings} 的可变构建器。 */
    public static final class Builder {

        private int maxStackSize = 64;
        private int maxDamage;
        private ToolSpec tool;
        private ResourceLocation placeableBlock;
        private ResourceLocation spawnEntity;
        private EquipmentSlot equipmentSlot;
        private int armorPoints;
        private double armorToughness;
        private int nutrition;
        private float saturation;
        private int useDurationTicks;
        private int fuelTicks;

        private Builder() {
        }

        public Builder maxStackSize(int maxStackSize) {
            if (maxStackSize < 1 || maxStackSize > MAX_STACK_SIZE) {
                throw new IllegalArgumentException(
                        "Item max stack size must be in [1, " + MAX_STACK_SIZE + "], got " + maxStackSize);
            }
            this.maxStackSize = maxStackSize;
            return this;
        }

        public Builder maxDamage(int maxDamage) {
            if (maxDamage < 0) {
                throw new IllegalArgumentException("Item max damage must be non-negative");
            }
            this.maxDamage = maxDamage;
            return this;
        }

        public Builder tool(ToolSpec tool) {
            this.tool = Objects.requireNonNull(tool, "tool");
            return this;
        }

        public Builder placeableBlock(ResourceLocation placeableBlock) {
            this.placeableBlock = Objects.requireNonNull(placeableBlock, "placeableBlock");
            return this;
        }

        /** 将此物品标记为给定实体类型的生成蛋。 */
        public Builder spawnEntity(ResourceLocation spawnEntity) {
            this.spawnEntity = Objects.requireNonNull(spawnEntity, "spawnEntity");
            return this;
        }

        /** 声明主要设备槽位接受此物品。 */
        public Builder equipmentSlot(EquipmentSlot equipmentSlot) {
            this.equipmentSlot = Objects.requireNonNull(equipmentSlot, "equipmentSlot");
            return this;
        }

        public Builder armorPoints(int armorPoints) {
            if (armorPoints < 0 || armorPoints > MAX_ARMOR_POINTS) {
                throw new IllegalArgumentException(
                        "Item armor points must be in [0, " + MAX_ARMOR_POINTS + "], got " + armorPoints);
            }
            this.armorPoints = armorPoints;
            return this;
        }

        public Builder armorToughness(double armorToughness) {
            if (!Double.isFinite(armorToughness) || armorToughness < 0.0 || armorToughness > MAX_ARMOR_TOUGHNESS) {
                throw new IllegalArgumentException(
                        "Item armor toughness must be finite and in [0, " + MAX_ARMOR_TOUGHNESS + "]");
            }
            this.armorToughness = armorToughness;
            return this;
        }

        /**
         * 将此物品标记为消耗超过 {@code useDurationTicks} 刻的食物。
         *
         * @param nutrition 食物以半心单位恢复，在 {@code [0, 20]}
         * @param saturation 饱和恢复，有限且在 {@code [0, 20]}
         * @param useDurationTicks 刻需要吃，在 {@code [1, 72000]} 时营养> 0
         */
        public Builder food(int nutrition, float saturation, int useDurationTicks) {
            if (nutrition < 0 || nutrition > MAX_NUTRITION) {
                throw new IllegalArgumentException(
                        "Food nutrition must be in [0, " + MAX_NUTRITION + "], got " + nutrition);
            }
            if (!Float.isFinite(saturation) || saturation < 0.0f || saturation > MAX_FOOD_SATURATION) {
                throw new IllegalArgumentException(
                        "Food saturation must be finite and in [0, " + MAX_FOOD_SATURATION + "]");
            }
            if (useDurationTicks < 0 || useDurationTicks > MAX_USE_DURATION_TICKS) {
                throw new IllegalArgumentException(
                        "Food use duration must be in [0, " + MAX_USE_DURATION_TICKS + "], got " + useDurationTicks);
            }
            if (nutrition > 0 && useDurationTicks < 1) {
                throw new IllegalArgumentException("Food with positive nutrition requires a use duration of at least 1 tick");
            }
            if (nutrition == 0 && saturation > 0.0f) {
                throw new IllegalArgumentException("Food saturation requires positive nutrition");
            }
            this.nutrition = nutrition;
            this.saturation = saturation;
            this.useDurationTicks = useDurationTicks;
            return this;
        }

        /** 在熔炉中燃烧时，燃料持续时间增加 1 物品。 */
        public Builder fuelTicks(int fuelTicks) {
            if (fuelTicks < 0 || fuelTicks > MAX_FUEL_TICKS) {
                throw new IllegalArgumentException(
                        "Item fuelTicks must be in [0, " + MAX_FUEL_TICKS + "], got " + fuelTicks);
            }
            this.fuelTicks = fuelTicks;
            return this;
        }

        /**
         * 构建设置，强制可损坏的物品不可堆叠，并且装甲与装甲槽位不可堆叠。
         *
         * @throws IllegalStateException 如果可损坏或装甲设置违反堆栈规则
         */
        public ItemSettings build() {
            if (maxDamage > 0 && maxStackSize != 1) {
                throw new IllegalStateException("Damageable items must have maxStackSize 1");
            }
            if (armorPoints > 0) {
                if (equipmentSlot == null || !equipmentSlot.isArmorSlot()) {
                    throw new IllegalStateException("Armour items require an armour equipment slot");
                }
                if (maxStackSize != 1) {
                    throw new IllegalStateException("Armour items must have maxStackSize 1");
                }
            }
            if (equipmentSlot != null && equipmentSlot.isArmorSlot() && maxStackSize != 1) {
                throw new IllegalStateException("Items with an armour equipment slot must have maxStackSize 1");
            }
            return new ItemSettings(this);
        }
    }
}
