package dev.modvoxel.network.client;

import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.network.protocol.UseItemStatus;

import java.util.Objects;

/**
 * 最近一次权威消耗品使用状态及使用进度。
 */
public record ItemUseState(
        long playerId,
        long sequenceId,
        int hotbarSlot,
        UseItemStatus status,
        int ticksUsed,
        int requiredTicks,
        ItemStack item,
        String reason) {

    public ItemUseState {
        if (playerId < 0) {
            throw new IllegalArgumentException("playerId must not be negative");
        }
        Objects.requireNonNull(status, "status");
        if (hotbarSlot < 0 || hotbarSlot >= 9) {
            throw new IllegalArgumentException("hotbarSlot must be in [0, 8]");
        }
        if (ticksUsed < 0 || requiredTicks < 0 || ticksUsed > requiredTicks) {
            throw new IllegalArgumentException("ticksUsed must be in [0, requiredTicks]");
        }
        Objects.requireNonNull(item, "item");
        Objects.requireNonNull(reason, "reason");
    }

    public boolean active() {
        return status.active();
    }

    public float progress() {
        if (requiredTicks <= 0) {
            return status == UseItemStatus.CONSUMED ? 1.0f : 0.0f;
        }
        return Math.max(0.0f, Math.min(1.0f, ticksUsed / (float) requiredTicks));
    }
}
