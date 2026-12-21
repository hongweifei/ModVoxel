package dev.modvoxel.android.perf;

import dev.modvoxel.client.world.ChunkRenderer;

import java.util.Locale;

/**
 * Android 质量预设。HIGH 是默认值，以原始分辨率渲染，渲染距离相同，并上传预算作为原始客户端；较低的预设选择较小的地形渲染比例（放大到原生表面；HUD/UI 保持原生）、更短的渲染距离和更紧密的区块上传预算。AUTO 从原始分辨率开始，让 {@link AndroidQualityGovernor}
 * 通过滞后调整地形比例/渲染距离。
 */
public enum AndroidQualityPreset {
    HIGH("high", "High", 6, 1.0f,
            ChunkRenderer.DEFAULT_MAX_UPLOADS_PER_FRAME,
            ChunkRenderer.DEFAULT_UPLOAD_BUDGET_NANOS, 0),
    MEDIUM("medium", "Medium", 5, 0.75f, 6, 1_500_000L, 2),
    LOW("low", "Low", 4, 0.5f, 4, 1_000_000L, 1),
    AUTO("auto", "Auto", -1, 1.0f, 6, 1_500_000L, 0);

    private final String id;
    private final String label;
    private final int renderDistance;
    private final float renderScale;
    private final int maxUploadsPerFrame;
    private final long uploadBudgetNanos;
    private final int workerCap;

    AndroidQualityPreset(String id, String label, int renderDistance, float renderScale,
            int maxUploadsPerFrame, long uploadBudgetNanos, int workerCap) {
        this.id = id;
        this.label = label;
        this.renderDistance = renderDistance;
        this.renderScale = renderScale;
        this.maxUploadsPerFrame = maxUploadsPerFrame;
        this.uploadBudgetNanos = uploadBudgetNanos;
        this.workerCap = workerCap;
    }

    public String id() {
        return id;
    }

    public String label() {
        return label;
    }

    /** 预设渲染距离；{@code -1} 保持用户配置的渲染距离。 */
    public int renderDistance() {
        return renderDistance;
    }

    /** 初始/原生固定地形渲染比例为 {@code (0, 1]}。 */
    public float renderScale() {
        return renderScale;
    }

    public int maxUploadsPerFrame() {
        return maxUploadsPerFrame;
    }

    public long uploadBudgetNanos() {
        return uploadBudgetNanos;
    }

    /** 工人数量受预设限制；0 表示使用平台默认值。 */
    public int workerCount(int defaultWorkers) {
        return workerCap <= 0 ? defaultWorkers : Math.min(workerCap, defaultWorkers);
    }

    /** 循环高 -> 中 -> 低 -> 自动 -> 高以获得 on-界面质量按钮。 */
    public AndroidQualityPreset next() {
        return switch (this) {
            case HIGH -> MEDIUM;
            case MEDIUM -> LOW;
            case LOW -> AUTO;
            case AUTO -> HIGH;
        };
    }

    public static AndroidQualityPreset fromId(String value) {
        if (value == null || value.isBlank()) {
            return HIGH;
        }
        String normalized = value.trim().toLowerCase(Locale.ROOT);
        for (AndroidQualityPreset preset : values()) {
            if (preset.id.equals(normalized) || preset.label.toLowerCase(Locale.ROOT).equals(normalized)) {
                return preset;
            }
        }
        return HIGH;
    }
}
