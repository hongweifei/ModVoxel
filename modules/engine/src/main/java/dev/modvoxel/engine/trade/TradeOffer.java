package dev.modvoxel.engine.trade;

import dev.modvoxel.api.content.ItemStack;

import java.util.Objects;

/**
 * 村民或流浪商人的一条确定性交易报价。
 *
 * <p>报价保存基础输入与输出堆栈、使用次数、最大使用次数、交易经验、价格乘数与需求。
 * 当前实际输入数量由 {@link #adjustedInputA(int)} 与 {@link #adjustedInputB(int)} 按声望和需求计算，
 * 不修改已保存的基础报价。</p>
 */
public record TradeOffer(
        ItemStack inputA,
        ItemStack inputB,
        ItemStack output,
        int maxUses,
        int uses,
        int xp,
        double priceMultiplier,
        int demand) {

    public static final int MAX_USES = 999;
    public static final int MAX_DEMAND = 999;
    public static final int MAX_XP = 255;
    public static final double MAX_PRICE_MULTIPLIER = 1.0;

    public TradeOffer {
        Objects.requireNonNull(inputA, "inputA");
        Objects.requireNonNull(inputB, "inputB");
        Objects.requireNonNull(output, "output");
        if (inputA.isEmpty()) {
            throw new IllegalArgumentException("Trade inputA must not be empty");
        }
        if (output.isEmpty()) {
            throw new IllegalArgumentException("Trade output must not be empty");
        }
        if (maxUses < 1 || maxUses > MAX_USES) {
            throw new IllegalArgumentException(
                    "Trade maxUses " + maxUses + " outside [1, " + MAX_USES + "]");
        }
        if (uses < 0 || uses > maxUses) {
            throw new IllegalArgumentException(
                    "Trade uses " + uses + " outside [0, " + maxUses + "]");
        }
        if (xp < 0 || xp > MAX_XP) {
            throw new IllegalArgumentException(
                    "Trade xp " + xp + " outside [0, " + MAX_XP + "]");
        }
        if (!Double.isFinite(priceMultiplier) || priceMultiplier < 0.0
                || priceMultiplier > MAX_PRICE_MULTIPLIER) {
            throw new IllegalArgumentException(
                    "Trade priceMultiplier must be finite and in [0, " + MAX_PRICE_MULTIPLIER
                            + "], got " + priceMultiplier);
        }
        if (demand < 0 || demand > MAX_DEMAND) {
            throw new IllegalArgumentException(
                    "Trade demand " + demand + " outside [0, " + MAX_DEMAND + "]");
        }
    }

    /** 创建没有第二输入、尚未使用且无需求的报价。 */
    public TradeOffer(
            ItemStack inputA,
            ItemStack output,
            int maxUses,
            int xp,
            double priceMultiplier) {
        this(inputA, ItemStack.EMPTY, output, maxUses, 0, xp, priceMultiplier, 0);
    }

    public boolean hasSecondInput() {
        return !inputB.isEmpty();
    }

    public boolean isOutOfStock() {
        return uses >= maxUses;
    }

    /** 当前声望与需求作用后的第一输入数量；始终在 {@code [1, maxStackSize]} 内。 */
    public int adjustedInputA(int reputation) {
        return adjustedCount(inputA, reputation);
    }

    /** 当前声望与需求作用后的第二输入数量；没有第二输入时返回 0。 */
    public int adjustedInputB(int reputation) {
        return inputB.isEmpty() ? 0 : adjustedCount(inputB, reputation);
    }

    private int adjustedCount(ItemStack base, int reputation) {
        int baseCount = base.count();
        int surcharge = (int) Math.floor(baseCount * demand * priceMultiplier);
        int discount = Math.max(0, Math.min(baseCount - 1, reputation / 10));
        long adjusted = (long) baseCount + surcharge - discount;
        int clamped = (int) Math.max(1L, Math.min(base.maxStackSize(), adjusted));
        return clamped;
    }

    /** 返回使用次数递增 {@code amount} 后的报价；超过最大使用次数时抛出异常。 */
    public TradeOffer withAdditionalUses(int amount) {
        if (amount < 0 || (long) uses + amount > maxUses) {
            throw new IllegalArgumentException(
                    "Cannot add " + amount + " uses to offer with " + uses + "/" + maxUses);
        }
        return new TradeOffer(inputA, inputB, output, maxUses, uses + amount, xp,
                priceMultiplier, demand);
    }

    /** 返回使用次数清零且需求按补货衰减后的报价。 */
    public TradeOffer restocked() {
        int nextDemand = Math.max(0, demand - 2);
        return new TradeOffer(inputA, inputB, output, maxUses, 0, xp, priceMultiplier, nextDemand);
    }

    /** 返回需求变化后的报价，用于交易后的确定性加价。 */
    public TradeOffer withDemand(int newDemand) {
        return new TradeOffer(inputA, inputB, output, maxUses, uses, xp, priceMultiplier, newDemand);
    }

    /** 交易成功后同时推进使用次数与需求。 */
    public TradeOffer consumed(int amount) {
        int nextUses = uses + amount;
        if (amount < 1 || nextUses > maxUses) {
            throw new IllegalArgumentException("Offer cannot be consumed " + amount + " time(s)");
        }
        int nextDemand = Math.min(MAX_DEMAND, demand + amount);
        return new TradeOffer(inputA, inputB, output, maxUses, nextUses, xp,
                priceMultiplier, nextDemand);
    }
}
