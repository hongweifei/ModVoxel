package dev.modvoxel.engine.block;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.BlockEntityType;
import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.gameplay.DamageKind;
import dev.modvoxel.api.gameplay.DamageSource;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.engine.alchemy.Potions;
import dev.modvoxel.engine.combat.Combat;
import dev.modvoxel.engine.entity.Entity;
import dev.modvoxel.engine.world.World;

import java.util.Locale;
import java.util.Objects;

/**
 * 通用炼药锅方块实体：持有空/水/熔岩/细雪/药水内容、液位、药水 id 与染色颜色。
 *
 * <p>内容存放在普通 {@link DataTag} 键中，因此随方块实体数据自动持久化。滴石会缓慢向炼药锅
 * 补充水或熔岩，熔岩锅会灼伤接触的实体；具体物品交互由 {@link StationInteractions} 处理。</p>
 */
public final class CauldronBlockEntity extends BlockEntity {

    public static final String KEY_KIND = "cauldron_kind";
    public static final String KEY_LEVEL = "cauldron_level";
    public static final String KEY_POTION = "cauldron_potion";
    public static final String KEY_COLOR = "cauldron_color";
    public static final int MAX_LEVEL = 3;

    public enum Kind {
        EMPTY,
        WATER,
        LAVA,
        POWDER_SNOW,
        POTION
    }

    public CauldronBlockEntity(BlockEntityType type, BlockPos position) {
        super(type, position);
        if (data(KEY_KIND).isEmpty()) {
            putString(KEY_KIND, Kind.EMPTY.name());
        }
        if (data(KEY_LEVEL).isEmpty()) {
            putInt(KEY_LEVEL, 0);
        }
    }

    public Kind kind() {
        String value = getString(KEY_KIND, Kind.EMPTY.name());
        try {
            return Kind.valueOf(value.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException invalid) {
            return Kind.EMPTY;
        }
    }

    public int level() {
        return Math.max(0, Math.min(MAX_LEVEL, getInt(KEY_LEVEL, 0)));
    }

    public int color() {
        return getInt(KEY_COLOR, 0x385DC6) & 0xFFFFFF;
    }

    /** 直接设置液位；归零时清空内容。 */
    public void setLevel(int level) {
        int clamped = Math.max(0, Math.min(MAX_LEVEL, level));
        if (clamped == 0) {
            clear();
        } else {
            putInt(KEY_LEVEL, clamped);
        }
    }

    public void setColor(int color) {
        if (kind() == Kind.WATER || kind() == Kind.POTION) {
            putInt(KEY_COLOR, color & 0xFFFFFF);
        }
    }

    public ResourceLocation potion() {
        return ResourceLocation.parse(getString(KEY_POTION, Potions.water().toString()));
    }

    public boolean isEmpty() {
        return kind() == Kind.EMPTY || level() <= 0;
    }

    public void clear() {
        putString(KEY_KIND, Kind.EMPTY.name());
        putInt(KEY_LEVEL, 0);
        removeData(KEY_POTION);
        removeData(KEY_COLOR);
    }

    public void fill(Kind kind, int level, ResourceLocation potion, int color) {
        Objects.requireNonNull(kind, "kind");
        if (kind == Kind.EMPTY) {
            clear();
            return;
        }
        putString(KEY_KIND, kind.name());
        putInt(KEY_LEVEL, Math.max(1, Math.min(MAX_LEVEL, level)));
        if (kind == Kind.POTION) {
            if (potion == null) {
                throw new IllegalArgumentException("Potion cauldron requires a potion id");
            }
            putString(KEY_POTION, potion.toString());
        } else {
            removeData(KEY_POTION);
        }
        if (color >= 0) {
            putInt(KEY_COLOR, color & 0xFFFFFF);
        }
        if (kind != Kind.WATER && kind != Kind.POTION) {
            removeData(KEY_COLOR);
        }
    }

    /** 增加一个液位，达到上限时保持满锅。返回是否有变化。 */
    public boolean addLevel() {
        Kind kind = kind();
        if (kind == Kind.EMPTY) {
            return false;
        }
        if (level() >= MAX_LEVEL) {
            return false;
        }
        putInt(KEY_LEVEL, level() + 1);
        return true;
    }

    /** 消耗一个液位，归零时清空。返回是否有变化。 */
    public boolean consumeLevel() {
        if (isEmpty()) {
            return false;
        }
        int next = level() - 1;
        if (next <= 0) {
            clear();
        } else {
            putInt(KEY_LEVEL, next);
        }
        return true;
    }

    @Override
    public void tick(World world, long currentTick) {
        Kind kind = kind();
        if (kind == Kind.LAVA && level() > 0) {
            Vec3 center = new Vec3(position().x() + 0.5, position().y() + 0.3, position().z() + 0.5);
            for (Entity entity : world.entities()) {
                if (!entity.isAlive()) {
                    continue;
                }
                if (entity.position().distanceTo(center) <= 0.8 && currentTick % 10 == 0) {
                    if (entity.getInt("fire_ticks", 0) <= 0) {
                        entity.putInt("fire_ticks", 200);
                        Combat.damage(world, entity,
                                DamageSource.of(DamageKind.FIRE), 1.0, Vec3.ZERO);
                    }
                }
            }
        }
        if (kind != Kind.WATER && kind != Kind.LAVA) {
            return;
        }
        if (level() >= MAX_LEVEL || currentTick % 20 != 0) {
            return;
        }
        BlockState above = world.getBlockState(position().above());
        if (!blockPath(world, above).contains("pointed_dripstone")) {
            return;
        }
        BlockState sourceState = world.getBlockState(position().offset(0, 2, 0));
        String sourcePath = blockPath(world, sourceState);
        if (sourcePath.equals("water") || sourcePath.contains("water_cauldron")) {
            if (kind == Kind.WATER) {
                addLevel();
            }
        } else if (sourcePath.equals("lava") || sourcePath.contains("lava_cauldron")) {
            if (kind == Kind.WATER) {
                fill(Kind.LAVA, 1, null, -1);
            } else {
                addLevel();
            }
        }
    }

    private static String blockPath(World world, BlockState state) {
        Registry<Block> blocks = world.registries().registry(Registries.BLOCK);
        return blocks.keyOf(state.block()).map(key -> key.location().path()).orElse("");
    }
}
