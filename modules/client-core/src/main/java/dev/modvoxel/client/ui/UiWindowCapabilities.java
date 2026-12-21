package dev.modvoxel.client.ui;

/**
 * 设置 &gt; 视频使用平台窗口事实来公开实时窗口模式和分辨率控件。不支持的功能会从选项列表中省略，并提供面向玩家的禁用原因，不会在应用时失败。
 */
public record UiWindowCapabilities(
        int monitorWidth,
        int monitorHeight,
        boolean fullscreenSupported,
        boolean borderlessSupported,
        boolean resolutionSupported,
        String unavailableReason) {

    public UiWindowCapabilities {
        monitorWidth = Math.max(0, monitorWidth);
        monitorHeight = Math.max(0, monitorHeight);
        unavailableReason = unavailableReason == null ? "" : unavailableReason;
    }

    /** 为无头测试和没有监视器查询的平台设置确定性功能。 */
    public static UiWindowCapabilities headless() {
        return new UiWindowCapabilities(1920, 1080, true, true, true, "");
    }

    /** 平台报告没有窗口管理功能（例如受限的嵌入式目标）。 */
    public static UiWindowCapabilities unsupported(String reason) {
        return new UiWindowCapabilities(0, 0, false, false, false,
                reason == null ? "" : reason);
    }

    public boolean hasNativeSize() {
        return monitorWidth > 0 && monitorHeight > 0;
    }
}
