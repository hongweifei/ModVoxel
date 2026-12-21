package dev.modvoxel.api.gameplay;

import java.util.Objects;

/**
 * 损坏事件来源的不可变描述。
 *
 * @param kind 粗损伤类别
 * @param causingEntityId 造成损坏的实体的 id，如果没有则为 {@code -1}
 * @param directEntityId 直接造成损害的实体的 id（例如
 * 射弹），或者当没有时 {@code -1}
 * @param bypassesInvulnerability 伤害是否忽略目标的无敌窗口
 * @param bypassesArmor 伤害是否忽略护甲减免和护甲耐久
 */
public record DamageSource(
        DamageKind kind,
        int causingEntityId,
        int directEntityId,
        boolean bypassesInvulnerability,
        boolean bypassesArmor) {

    public DamageSource {
        Objects.requireNonNull(kind, "kind");
        if (causingEntityId < -1) {
            throw new IllegalArgumentException("causingEntityId must be -1 or non-negative");
        }
        if (directEntityId < -1) {
            throw new IllegalArgumentException("directEntityId must be -1 or non-negative");
        }
    }

    /** 留下两个旁路标志 false 的便捷构造函数。 */
    public DamageSource(DamageKind kind, int causingEntityId, int directEntityId, boolean bypassesInvulnerability) {
        this(kind, causingEntityId, directEntityId, bypassesInvulnerability, false);
    }

    public static DamageSource of(DamageKind kind) {
        return new DamageSource(kind, -1, -1, false, false);
    }

    public static DamageSource of(DamageKind kind, boolean bypassesArmor) {
        return new DamageSource(kind, -1, -1, false, bypassesArmor);
    }

    public static DamageSource fromEntity(DamageKind kind, int entityId) {
        if (entityId < 0) {
            throw new IllegalArgumentException("entityId must be non-negative");
        }
        return new DamageSource(kind, entityId, entityId, false, false);
    }

    public static DamageSource projectile(int causingEntityId, int projectileEntityId) {
        return new DamageSource(DamageKind.RANGED, causingEntityId, projectileEntityId, false, false);
    }

    /** 返回此源的副本，忽略目标的无敌窗口。 */
    public DamageSource bypassingInvulnerability() {
        return new DamageSource(kind, causingEntityId, directEntityId, true, bypassesArmor);
    }

    /** 返回此源的副本，忽略护甲缓解和耐久性。 */
    public DamageSource bypassingArmor() {
        return new DamageSource(kind, causingEntityId, directEntityId, bypassesInvulnerability, true);
    }
}
