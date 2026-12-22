package dev.modvoxel.network.client;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.ItemStack;

import java.util.List;
import java.util.Objects;

/**
 * 客户端当前打开的交易界面的不可变权威快照。
 */
public record OpenTrade(
        long tradeId,
        int entityId,
        ResourceLocation profession,
        int level,
        int xp,
        int reputation,
        long revision,
        List<Offer> offers,
        int selectedIndex) {

    /** 单条报价的当前价格与库存状态。 */
    public record Offer(
            ItemStack inputA,
            int costA,
            ItemStack inputB,
            int costB,
            ItemStack output,
            int maxUses,
            int uses,
            int xp,
            boolean outOfStock) {
        public Offer {
            Objects.requireNonNull(inputA, "inputA");
            Objects.requireNonNull(inputB, "inputB");
            Objects.requireNonNull(output, "output");
            if (inputA.isEmpty() || output.isEmpty()) {
                throw new IllegalArgumentException("Offer inputs and output must not be empty");
            }
            if (costA < 1 || maxUses < 1 || uses < 0 || uses > maxUses || xp < 0) {
                throw new IllegalArgumentException("Invalid merchant offer counters");
            }
            if (inputB.isEmpty() ? costB != 0 : (costB < 1 || costB > 999)) {
                throw new IllegalArgumentException("Invalid merchant offer second cost: " + costB);
            }
            if (costA > 999) {
                throw new IllegalArgumentException("Merchant offer costA out of range: " + costA);
            }
        }

        public boolean hasSecondInput() {
            return !inputB.isEmpty();
        }

        public int remainingUses() {
            return Math.max(0, maxUses - uses);
        }
    }

    public OpenTrade {
        if (tradeId <= 0L) {
            throw new IllegalArgumentException("tradeId must be positive");
        }
        if (entityId < 0) {
            throw new IllegalArgumentException("entityId must not be negative");
        }
        Objects.requireNonNull(profession, "profession");
        if (level < 1 || level > 5 || xp < 0 || revision < 0L) {
            throw new IllegalArgumentException("Invalid merchant profile or revision");
        }
        Objects.requireNonNull(offers, "offers");
        if (offers.size() > 32 || selectedIndex < -1 || selectedIndex >= offers.size()) {
            throw new IllegalArgumentException("Invalid offer list or selected index");
        }
        offers = List.copyOf(offers);
    }
}
