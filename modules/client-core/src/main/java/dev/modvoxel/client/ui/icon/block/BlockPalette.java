package dev.modvoxel.client.ui.icon.block;

import dev.modvoxel.client.ui.icon.IconPaletteData;

import java.util.Set;

/**
 * 语义方块颜色解析入口；颜色映射由 {@code modvoxel:ui/icon/palettes.json} 驱动。
 *
 * <p>本类保留面向图标画家的稳定调用契约，分支顺序、木材/染料/叶子/铜/珊瑚分类均由资源表定义。</p>
 */
public final class BlockPalette {
    private BlockPalette() {
    }

    public static int resolveBaseColor(String path, Set<String> tokens, int dye, int wood, int fallback) {
        return IconPaletteData.get().resolveBlockBase(path, tokens, dye, wood, fallback);
    }

    public static int coralColor(String path) {
        return IconPaletteData.get().coralColor(path);
    }
}
