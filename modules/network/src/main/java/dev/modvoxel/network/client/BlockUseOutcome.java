package dev.modvoxel.network.client;

import java.util.Objects;

/**
 * 方块使用请求的结果快照。
 */
public record BlockUseOutcome(long sequenceId, boolean accepted, String reason) {

    public BlockUseOutcome {
        Objects.requireNonNull(reason, "reason");
    }
}
