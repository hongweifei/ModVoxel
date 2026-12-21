package dev.modvoxel.network.client;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.math.BlockPos;

import java.util.List;
import java.util.Objects;

/**
 * 当前对本地玩家开放的容器的不可变快照。{@code slots} 仅持有容器库存槽位（玩家库存保留在 {@code ClientState.inventory}）；{@code cursor} 是服务端持有的权威游标堆栈。
 */
public record OpenContainer(
        long containerId,
        BlockPos position,
        ResourceLocation blockEntityType,
        long revision,
        List<ItemStack> slots,
        ItemStack cursor,
        List<EnchantOffer> enchantOffers,
        int selectedEnchantOffer) {

    /** 单个附魔台候选附魔的客户端快照。 */
    public record EnchantOffer(ResourceLocation enchantment, int level, int cost) {
        public EnchantOffer {
            Objects.requireNonNull(enchantment, "enchantment");
            if (level < 1 || cost < 1) {
                throw new IllegalArgumentException("offer level and cost must be positive");
            }
        }
    }

    public OpenContainer(
            long containerId,
            BlockPos position,
            ResourceLocation blockEntityType,
            long revision,
            List<ItemStack> slots,
            ItemStack cursor) {
        this(containerId, position, blockEntityType, revision, slots, cursor, List.of(), -1);
    }

    public OpenContainer {
        if (containerId <= 0) {
            throw new IllegalArgumentException("containerId must be positive");
        }
        Objects.requireNonNull(position, "position");
        Objects.requireNonNull(blockEntityType, "blockEntityType");
        if (revision < 0) {
            throw new IllegalArgumentException("revision must not be negative");
        }
        Objects.requireNonNull(slots, "slots");
        Objects.requireNonNull(cursor, "cursor");
        Objects.requireNonNull(enchantOffers, "enchantOffers");
        slots = List.copyOf(slots);
        enchantOffers = List.copyOf(enchantOffers);
        if (selectedEnchantOffer < -1 || selectedEnchantOffer >= enchantOffers.size()) {
            throw new IllegalArgumentException(
                    "selectedEnchantOffer out of range: " + selectedEnchantOffer);
        }
    }
}
