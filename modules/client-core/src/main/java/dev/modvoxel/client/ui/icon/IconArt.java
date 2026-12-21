package dev.modvoxel.client.ui.icon;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Item;
import dev.modvoxel.client.world.ProceduralAtlas;

/** 用于确定性 16x16 语义方块和物品图标生成的公共入口点。 */
public final class IconArt {

    public static final int SIZE = IconPixelOps.SIZE;

    private IconArt() {
    }

    public static void clearCache() {
        IconPixelOps.clearTileCache();
    }

    public static int[] block(ResourceLocation blockId, ProceduralAtlas atlas, Item item) {
        return IconBlockArt.block(blockId, atlas, item);
    }

    public static int[] item(ResourceLocation itemId, ProceduralAtlas atlas, Item item) {
        return IconItemArt.item(itemId, atlas, item);
    }
}
