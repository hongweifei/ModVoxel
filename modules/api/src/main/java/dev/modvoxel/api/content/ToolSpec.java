package dev.modvoxel.api.content;

import java.util.Objects;

/**
 * 附加到物品的工具行为。
 *
 * @param toolClass 工具系列，或 {@link ToolClass#NONE}
 * @param miningSpeed 相对采矿速度；必须是有限且大于零
 */
public record ToolSpec(ToolClass toolClass, float miningSpeed) {

    public ToolSpec {
        Objects.requireNonNull(toolClass, "toolClass");
        ContentValidation.positiveFinite(miningSpeed, "Mining speed must be finite and positive");
    }
}
