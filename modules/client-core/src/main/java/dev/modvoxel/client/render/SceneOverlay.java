package dev.modvoxel.client.render;

import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.client.world.BlockVisuals;

import java.util.Objects;

/**
 * 可选的世界-空间和 HUD 覆盖帧：目标方块选择/打破裂缝，粒子和可选的 HUD 覆盖源（库存/暂停/调试/吐司）。
 */
public record SceneOverlay(
        TargetOverlay target,
        dev.modvoxel.client.effect.ParticleSystem particles,
        HudOverlaySource hudOverlay,
        boolean hideHud) {

    public static final SceneOverlay NONE = new SceneOverlay(null, null, HudOverlaySource.NONE, false);

    public SceneOverlay {
        if (hudOverlay == null) {
            hudOverlay = HudOverlaySource.NONE;
        }
    }

    /** 目标方块形状和打破进度（0..1）。 */
    public record TargetOverlay(BlockPos position, BlockVisuals.VisualShape shape, float breakProgress) {
        public TargetOverlay {
            Objects.requireNonNull(position, "position");
            Objects.requireNonNull(shape, "shape");
            if (!Float.isFinite(breakProgress)) {
                throw new IllegalArgumentException("breakProgress must be finite");
            }
            breakProgress = Math.max(0.0f, Math.min(1.0f, breakProgress));
        }
    }

    public static SceneOverlay of(
            TargetOverlay target,
            dev.modvoxel.client.effect.ParticleSystem particles,
            HudOverlaySource hudOverlay,
            boolean hideHud) {
        return new SceneOverlay(target, particles, hudOverlay, hideHud);
    }
}
