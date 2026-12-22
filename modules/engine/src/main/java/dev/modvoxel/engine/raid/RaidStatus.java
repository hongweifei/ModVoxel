package dev.modvoxel.engine.raid;

/**
 * 袭击生命周期状态。
 */
public enum RaidStatus {
    /** 波次之间的等待阶段。 */
    PREPARING,
    /** 当前波次仍在生成或战斗中。 */
    ACTIVE,
    /** 所有波次被清除，袭击胜利。 */
    VICTORY,
    /** 防守方全部倒下或超过最大持续时间，袭击失败。 */
    DEFEAT
}
