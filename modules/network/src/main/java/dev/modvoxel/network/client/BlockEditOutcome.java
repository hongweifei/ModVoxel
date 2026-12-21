package dev.modvoxel.network.client;

import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.math.BlockPos;

import java.util.Objects;

/**
 * 方块编辑请求的不可变结果，通过客户端序列 ID 关联。
 *
 * @param sequenceId 请求中的序列 ID
 * @param position 请求的目标位置
 * @param accepted true 当服务端应用编辑时
 * @param reason 接受时为空，否则简短的拒绝原因
 * @param correctedState 拒绝目标的权威方块状态，或 {@code null}
 * 当被接受或不可用时
 */
public record BlockEditOutcome(
        long sequenceId,
        BlockPos position,
        boolean accepted,
        String reason,
        BlockState correctedState) {

    public BlockEditOutcome {
        Objects.requireNonNull(position, "position");
        Objects.requireNonNull(reason, "reason");
    }
}
