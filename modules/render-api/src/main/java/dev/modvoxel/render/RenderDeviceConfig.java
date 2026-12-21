package dev.modvoxel.render;

import java.util.Objects;

/**
 * 设备创建参数独立于任何图形 API。
 *
 * @param applicationName 向司机报告的姓名
 * @param validationEnabled 请求 API 验证/调试层（如果可用）
 * @param preferredFramesInFlight 所需的帧流水线深度，以 {@code [1, 4]} 为单位
 */
public record RenderDeviceConfig(String applicationName, boolean validationEnabled, int preferredFramesInFlight) {

    public RenderDeviceConfig {
        Objects.requireNonNull(applicationName, "applicationName");
        if (applicationName.isBlank()) {
            throw new IllegalArgumentException("applicationName must not be blank");
        }
        if (preferredFramesInFlight < 1 || preferredFramesInFlight > 4) {
            throw new IllegalArgumentException("preferredFramesInFlight must be in [1, 4]");
        }
    }

    public static RenderDeviceConfig defaults(String applicationName) {
        return new RenderDeviceConfig(applicationName, false, 2);
    }
}
