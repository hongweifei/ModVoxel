package dev.modvoxel.engine.entity.animal;

import dev.modvoxel.api.content.EntityType;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.engine.entity.Entity;
import dev.modvoxel.engine.world.World;

import java.util.Objects;

/**
 * 可驯服生物运行时：驯服状态、主人、坐下/跟随开关均保存在实体数据键中，因此存档与网络同步使用
 * 同一份权威状态。具体食物、生成路径和 AI 由内容模组配置，引擎只提供稳定契约。
 */
public class TameableEntity extends Entity {

    public static final String KEY_TAMED = "tamed";
    public static final String KEY_OWNER = "tame_owner";
    public static final String KEY_SITTING = "sitting";
    public static final String KEY_COLLAR_COLOR = "collar_color";
    public static final String KEY_VARIANT = "variant";

    public TameableEntity(int id, EntityType type, Vec3 position) {
        super(id, type, position);
        if (data(KEY_TAMED).isEmpty()) {
            putBoolean(KEY_TAMED, false);
        }
        if (data(KEY_SITTING).isEmpty()) {
            putBoolean(KEY_SITTING, false);
        }
    }

    public boolean isTamed() {
        return getBoolean(KEY_TAMED, false);
    }

    public String owner() {
        return getString(KEY_OWNER, "");
    }

    public boolean isOwnedBy(String username) {
        return isTamed() && !username.isEmpty() && owner().equalsIgnoreCase(username);
    }

    /** 以指定玩家名驯服；主人名持久化，空白名由调用方拒绝。 */
    public boolean tame(String ownerName) {
        if (ownerName == null || ownerName.isBlank() || ownerName.length() > 64) {
            throw new IllegalArgumentException("Tame owner must be a non-blank name of at most 64 characters");
        }
        boolean changed = !isTamed() || !owner().equalsIgnoreCase(ownerName);
        putBoolean(KEY_TAMED, true);
        putString(KEY_OWNER, ownerName);
        return changed;
    }

    public void setTamed(boolean tamed) {
        putBoolean(KEY_TAMED, tamed);
        if (!tamed) {
            removeData(KEY_OWNER);
            setSitting(false);
        }
    }

    public boolean isSitting() {
        return getBoolean(KEY_SITTING, false);
    }

    public boolean setSitting(boolean sitting) {
        if (sitting && !isTamed()) {
            return false;
        }
        boolean changed = isSitting() != sitting;
        putBoolean(KEY_SITTING, sitting);
        if (changed && sitting) {
            setVelocity(Vec3.ZERO);
        }
        return changed;
    }

    public boolean toggleSitting() {
        return setSitting(!isSitting());
    }

    public int collarColor() {
        return Math.max(0, Math.min(15, getInt(KEY_COLLAR_COLOR, 0)));
    }

    public void setCollarColor(int color) {
        if (color < 0 || color > 15) {
            throw new IllegalArgumentException("Collar color must be in [0, 15]");
        }
        putInt(KEY_COLLAR_COLOR, color);
    }

    public int variant() {
        return getInt(KEY_VARIANT, 0);
    }

    public void setVariant(int variant) {
        putInt(KEY_VARIANT, variant);
    }

    @Override
    protected void tickBehavior(World world, long currentTick) {
        if (isSitting()) {
            setVelocity(Vec3.ZERO);
            return;
        }
        super.tickBehavior(world, currentTick);
    }
}
