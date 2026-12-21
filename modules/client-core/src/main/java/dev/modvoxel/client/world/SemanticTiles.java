package dev.modvoxel.client.world;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Block;

import java.util.List;

/**
 * 客户端图集的原始语义纹理生成器。图块是从标识符关键字/族（石头、矿石、冰、木材、树叶、水晶、金属等）和确定性哈希中选择的 16x16 RGBA 图案。不读取外部或第三方纹理。
 *
 * <p>该类是包私有的；{@link ProceduralAtlas} 是公共入口点。</p>
 */
final class SemanticTiles {

    static final int SIZE = SemanticTileCanvas.SIZE;

    record Variant(String suffix, byte[] pixels) {
    }

    private SemanticTiles() {
    }

    static byte[] blockMain(ResourceLocation id, Block block) {
        return SemanticBlockPainters.blockMain(id, block);
    }

    static List<Variant> blockVariants(ResourceLocation id, Block block) {
        return SemanticBlockPainters.blockVariants(id, block);
    }

    static byte[] liquidMain(LiquidAppearance appearance) {
        return SemanticLiquidTiles.liquidMain(appearance);
    }

    static byte[] liquidFrame(LiquidAppearance appearance, int frame, int frameCount) {
        return SemanticLiquidTiles.liquidFrame(appearance, frame, frameCount);
    }

    static byte[] particleSprite(String name) {
        return SemanticLiquidTiles.particleSprite(name);
    }

    static byte[] crackOverlay(int stage) {
        return SemanticSpriteTiles.crackOverlay(stage);
    }

    static byte[] entity(ResourceLocation typeId) {
        return SemanticSpriteTiles.entity(typeId);
    }

    static byte[] item(ResourceLocation itemId, ResourceLocation placeableBlock, byte[] blockTile) {
        return SemanticSpriteTiles.item(itemId, placeableBlock, blockTile);
    }
}
