package dev.modvoxel.client.ui.icon.block;

import java.util.Set;

import static dev.modvoxel.client.ui.icon.IconPixelOps.average;
import static dev.modvoxel.client.ui.icon.IconPixelOps.colorForName;
import static dev.modvoxel.client.ui.icon.IconPixelOps.hash64;
import static dev.modvoxel.client.ui.icon.IconPixelOps.hashColor;
import static dev.modvoxel.client.ui.icon.IconPixelOps.leafPalette;
import static dev.modvoxel.client.ui.icon.IconPixelOps.tokens;
import static dev.modvoxel.client.ui.icon.IconPixelOps.woodColorFor;

/**
 * 一个方块图标的不可变解析样式：路径标记、图集原始图块、语义基色、染料/木材/叶子调色板和噪声种子。
 */
public final class BlockStyle {

    public final String path;
    public final Set<String> tokens;
    public final long seed;
    public final int[] sideRaw;
    public final int[] topRaw;
    public final int base;
    public final int dye;
    public final int wood;
    public final int[] leaves;
    public final boolean colored;

    public BlockStyle(String path, int[] sideRaw, int[] topRaw) {
        this.path = path;
        this.tokens = tokens(path);
        this.seed = hash64(path);
        this.sideRaw = sideRaw;
        this.topRaw = topRaw;
        this.dye = BlockClassifier.isColorable(path, tokens) ? colorForName(path) : -1;
        this.colored = dye >= 0;
        int woodValue = woodColorFor(path);
        this.wood = woodValue >= 0 ? woodValue : -1;
        this.leaves = leafPalette(path);
        int fallback = sideRaw != null ? average(sideRaw, hashColor(path)) : hashColor(path);
        this.base = BlockPalette.resolveBaseColor(path, tokens, dye, woodValue, fallback);
    }

    public int texture(boolean top) {
        int[] raw = top && topRaw != null ? topRaw : sideRaw;
        return base;
    }
}
