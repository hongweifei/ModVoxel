package dev.modvoxel.api.gameplay;

/**
 * 损坏的粗源类别。模组使用这些类型来描述战斗、环境和效果伤害，而引擎不知道具体的内容名称。
 */
public enum DamageKind {
    /** 没有特定来源的一般损坏。 */
    GENERIC,
    /** 来自实体的直接近战攻击。 */
    MELEE,
    /** 远程攻击，通常是射弹。 */
    RANGED,
    /** 寒冷或冰冻伤害，通常是由状态效果造成的周期性伤害。 */
    FREEZE,
    /** 坠落伤害。 */
    FALL,
    /** 接触损坏，例如荆棘或接触损坏的方块。 */
    CONTACT,
    /** 食物水平为零时的饥饿伤害。 */
    STARVE,
    /** 空气供应耗尽时会造成窒息伤害。 */
    DROWNING
}
