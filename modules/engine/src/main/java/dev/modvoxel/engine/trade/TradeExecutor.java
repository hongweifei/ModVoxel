package dev.modvoxel.engine.trade;

import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.engine.entity.Entity;
import dev.modvoxel.engine.inventory.Inventory;
import dev.modvoxel.engine.world.World;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * 交易执行器：校验输入、扣除玩家库存、递送输出（放不下的溢出返回为掉落堆栈）、
 * 推进报价使用次数与需求、增加商人经验并扣减疲劳。
 *
 * <p>所有状态变更只在整笔交易输入足够且报价未售罄后发生；批量模式最多连续执行
 * {@value #MAX_BULK_TRADES} 笔，每笔独立完成，输入或库存用尽即停止。</p>
 */
public final class TradeExecutor {

    public static final int MAX_BULK_TRADES = 64;
    public static final int FATIGUE_PER_TRADE = 20;

    private TradeExecutor() {
    }

    public record Result(
            boolean success,
            String rejection,
            int tradesExecuted,
            int xpAwarded,
            int playerExperience,
            int levelBefore,
            int levelAfter,
            int reputationUsed,
            List<ItemStack> drops) {

        public Result {
            rejection = rejection;
            drops = drops == null ? List.of() : List.copyOf(drops);
        }

        public boolean rejected() {
            return !success;
        }

        public static Result reject(String reason) {
            return new Result(false, Objects.requireNonNull(reason, "reason"),
                    0, 0, 0, 0, 0, 0, List.of());
        }
    }

    public static Result trade(
            World world, Entity merchant, Inventory player, int offerIndex, int reputationBonus,
            boolean bulk) {
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(merchant, "merchant");
        Objects.requireNonNull(player, "player");
        if (!merchant.isAlive()) {
            return Result.reject("Merchant is unavailable");
        }
        if (reputationBonus < -10_000 || reputationBonus > 10_000) {
            throw new IllegalArgumentException("reputationBonus outside [-10000, 10000]");
        }
        MerchantData data = MerchantData.of(merchant);
        List<TradeOffer> offers = new ArrayList<>(data.offers(world.registries()));
        if (offerIndex < 0 || offerIndex >= offers.size()) {
            return Result.reject("Trade offer does not exist");
        }
        int initialOfferIndex = offerIndex;
        int levelBefore = data.level();
        int reputation = Math.max(MerchantData.MIN_REPUTATION,
                Math.min(MerchantData.MAX_REPUTATION, data.reputation() + reputationBonus));
        int executed = 0;
        int xpAwarded = 0;
        int playerExperience = 0;
        List<ItemStack> drops = new ArrayList<>();
        int limit = bulk ? MAX_BULK_TRADES : 1;
        TradeOffer current = offers.get(initialOfferIndex);
        for (int step = 0; step < limit; step++) {
            if (current.isOutOfStock()) {
                if (executed == 0) {
                    return Result.reject("Trade is out of stock");
                }
                break;
            }
            int costA = current.adjustedInputA(reputation);
            int costB = current.adjustedInputB(reputation);
            ItemStack requiredA = current.inputA().withCount(costA);
            ItemStack requiredB = costB > 0 ? current.inputB().withCount(costB) : ItemStack.EMPTY;
            if (!hasEnough(player, current.inputA(), costA)
                    || (costB > 0 && !hasEnough(player, current.inputB(), costB))) {
                if (executed == 0) {
                    return Result.reject("Player does not have the required trade items");
                }
                break;
            }
            removeExactly(player, current.inputA(), costA);
            if (costB > 0) {
                removeExactly(player, current.inputB(), costB);
            }
            ItemStack remainder = player.insert(current.output());
            if (!remainder.isEmpty()) {
                drops.add(remainder);
            }
            current = current.consumed(1);
            executed++;
            xpAwarded += current.xp();
            playerExperience += Math.max(1, current.xp() / 2);
        }
        if (executed == 0) {
            return Result.reject("Trade could not be completed");
        }
        offers.set(initialOfferIndex, current);
        data.setOffers(offers, world.registries());
        if (xpAwarded > 0) {
            data.addXp(xpAwarded);
        }
        data.addFatigue(FATIGUE_PER_TRADE * executed);
        int levelAfter = data.level();
        return new Result(true, null, executed, xpAwarded, playerExperience,
                levelBefore, levelAfter, reputation, List.copyOf(drops));
    }

    public static boolean hasEnough(Inventory player, ItemStack template, int count) {
        if (count <= 0) {
            return true;
        }
        if (template.isEmpty()) {
            return false;
        }
        long available = 0L;
        for (int slot = 0; slot < player.size(); slot++) {
            ItemStack stack = player.getStack(slot);
            if (!stack.isEmpty() && stack.matches(template)) {
                available += stack.count();
                if (available >= count) {
                    return true;
                }
            }
        }
        return false;
    }

    public static boolean canAfford(
            Inventory player, TradeOffer offer, int reputation) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(offer, "offer");
        if (offer.isOutOfStock()) {
            return false;
        }
        int costA = offer.adjustedInputA(reputation);
        int costB = offer.adjustedInputB(reputation);
        return hasEnough(player, offer.inputA(), costA)
                && (costB == 0 || hasEnough(player, offer.inputB(), costB));
    }

    private static void removeExactly(Inventory player, ItemStack template, int count) {
        int remaining = count;
        for (int slot = 0; slot < player.size() && remaining > 0; slot++) {
            ItemStack stack = player.getStack(slot);
            if (stack.isEmpty() || !stack.matches(template)) {
                continue;
            }
            int take = Math.min(remaining, stack.count());
            player.setStack(slot, stack.shrink(take));
            remaining -= take;
        }
        if (remaining != 0) {
            throw new IllegalStateException("Inventory changed while removing trade input");
        }
    }
}
