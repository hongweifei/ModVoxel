package dev.modvoxel.client.render;

import dev.modvoxel.client.ui.TextRenderer;
import dev.modvoxel.client.ui.UiCanvas;
import dev.modvoxel.client.ui.UiMesh;
import dev.modvoxel.client.world.ProceduralAtlas;

/**
 * 在相同的帧中的基础 HUD 之后构建可选的 2D HUD 覆盖几何体。
 *
 * <p>{@link #buildUi} 返回具有实体 HUD-布局几何图形和每页纹理文本网格的复合 {@link UiMesh}。可以直接绘制到可重用画布中的源覆盖 {@link #paintInto}；所有来源都实现 {@link #buildUi}。</p>
 */
@FunctionalInterface
public interface HudOverlaySource {

    /** 版本值指示叠加可能每帧改变。 */
    long DYNAMIC_VERSION = Long.MIN_VALUE;

    /** 不发出几何图形的空叠加源。 */
    HudOverlaySource NONE = (width, height, atlas, text) -> null;

    /**
     * 可缓存覆盖的内容修订。平台可能会返回稳定的值，而叠加层不变；默认将覆盖标记为动态变化。
     */
    default long version() {
        return DYNAMIC_VERSION;
    }

    /** 当该源的输出对于稳定的 {@link #version()} 保持有效时为真。 */
    default boolean isStatic() {
        return false;
    }

    /**
     * 可选的免分配绘画路径，直接绘制到可重复使用的画布中。返回 {@code true} 告诉渲染器画布包含这个帧的完整覆盖几何体；返回 {@code false} 回落到 {@link #buildUi}。
     */
    default boolean paintInto(UiCanvas canvas, ProceduralAtlas atlas, TextRenderer text) {
        return false;
    }

    /**
     * 为当前帧构建实体和文本叠加几何体。
     *
     * @param width 帧缓冲区宽度（以像素为单位）
     * @param height 帧缓冲区高度（以像素为单位）
     * @param atlas CPU 图集用于语义物品/方块颜色
     * @param text Unicode 文本渲染器，对于纯实体覆盖可能是 null
     * @return 复合叠加网格，或当不应该绘制任何内容时 null
     */
    UiMesh buildUi(int width, int height, ProceduralAtlas atlas, TextRenderer text);
}
