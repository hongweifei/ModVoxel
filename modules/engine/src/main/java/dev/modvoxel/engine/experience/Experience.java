package dev.modvoxel.engine.experience;

/**
 * 确定性经验曲线与点数运算。
 *
 * <p>累计经验曲线保持一致：0-16 级每级 2L+7，17-31 级每级 5L-38，31 级以上每级 9L-158；
 * 所有计算使用 64 位整数并限制合理上限，避免溢出。等级由累计点数唯一推导，进度为当前等级内
 * 已获得点数，下一级需求为非零值。</p>
 */
public final class Experience {

    public static final int MAX_LEVEL = 1_000_000;
    public static final long MAX_TOTAL = totalForLevel(MAX_LEVEL);

    private Experience() {
    }

    /** 从当前等级升到下一级所需的经验点数。 */
    public static int costForNextLevel(int level) {
        if (level < 0 || level > MAX_LEVEL) {
            throw new IllegalArgumentException("Experience level " + level + " out of range");
        }
        if (level >= MAX_LEVEL) {
            return 0;
        }
        if (level <= 15) {
            return 2 * level + 7;
        }
        if (level <= 30) {
            return 5 * level - 38;
        }
        return 9 * level - 158;
    }

    /** 达到指定等级所需的最小累计点数。 */
    public static long totalForLevel(int level) {
        if (level < 0 || level > MAX_LEVEL) {
            throw new IllegalArgumentException("Experience level " + level + " out of range");
        }
        if (level <= 16) {
            return (long) level * level + 6L * level;
        }
        if (level <= 31) {
            return (5L * level * level - 81L * level + 720L) / 2L;
        }
        return (9L * level * level - 325L * level + 4440L) / 2L;
    }

    /** 根据累计点数求当前等级。 */
    public static int levelForTotal(long total) {
        if (total < 0) {
            throw new IllegalArgumentException("Experience total must not be negative");
        }
        if (total >= MAX_TOTAL) {
            return MAX_LEVEL;
        }
        int low = 0;
        int high = MAX_LEVEL;
        while (low + 1 < high) {
            int middle = (low + high) >>> 1;
            if (totalForLevel(middle) <= total) {
                low = middle;
            } else {
                high = middle;
            }
        }
        return low;
    }

    /** 当前等级内的经验进度。 */
    public static int progressForTotal(long total) {
        int level = levelForTotal(total);
        if (level >= MAX_LEVEL) {
            return 0;
        }
        long base = totalForLevel(level);
        long progress = total - base;
        return (int) Math.min(Integer.MAX_VALUE, progress);
    }

    /** 从当前等级升到下一级的点数需求；满级返回 0。 */
    public static int nextLevelCostForTotal(long total) {
        int level = levelForTotal(total);
        if (level >= MAX_LEVEL) {
            return 0;
        }
        return (int) (totalForLevel(level + 1) - totalForLevel(level));
    }

    /** 归一化进度 {@code [0,1]}；满级为 1。 */
    public static float fractionForTotal(long total) {
        int level = levelForTotal(total);
        if (level >= MAX_LEVEL) {
            return 1.0f;
        }
        long base = totalForLevel(level);
        long next = totalForLevel(level + 1);
        if (next <= base) {
            return 1.0f;
        }
        return Math.max(0.0f, Math.min(1.0f, (float) ((total - base) / (double) (next - base))));
    }

    /** 增加经验点数并钳制到曲线最大值。 */
    public static long add(long total, int amount) {
        if (total < 0) {
            throw new IllegalArgumentException("Experience total must not be negative");
        }
        if (amount < 0) {
            throw new IllegalArgumentException("Experience amount must not be negative");
        }
        long next = total + amount;
        if (next < total) {
            return MAX_TOTAL;
        }
        return Math.min(MAX_TOTAL, next);
    }

    /** 扣除整等级所需点数；经验不足保留原值并返回原值，调用前通常用 canSpendLevels 校验。 */
    public static long spendLevels(long total, int levels) {
        if (total < 0) {
            throw new IllegalArgumentException("Experience total must not be negative");
        }
        if (levels < 0) {
            throw new IllegalArgumentException("Experience levels must not be negative");
        }
        if (levels == 0) {
            return total;
        }
        int current = levelForTotal(total);
        if (current < levels) {
            throw new IllegalArgumentException("Not enough experience levels");
        }
        int target = current - levels;
        long base = totalForLevel(target);
        return Math.min(total, base);
    }

    public static boolean canSpendLevels(long total, int levels) {
        if (total < 0 || levels < 0) {
            return false;
        }
        return levelForTotal(total) >= levels;
    }
}
