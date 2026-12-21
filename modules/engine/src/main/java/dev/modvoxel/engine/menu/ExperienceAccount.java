package dev.modvoxel.engine.menu;

/**
 * 菜单操作所需的玩家经验视图。网络会话由此映射到权威玩家经验，
 * 本地/测试菜单可使用 {@link #unlimited()}。
 */
public interface ExperienceAccount {

    /** 当前玩家等级。 */
    int level();

    /** 扣除整等级；余额不足返回 false 且不改变状态。 */
    boolean spendLevels(int levels);

    static ExperienceAccount unlimited() {
        return new ExperienceAccount() {
            @Override
            public int level() {
                return 30;
            }

            @Override
            public boolean spendLevels(int levels) {
                return levels >= 0;
            }
        };
    }
}
