package dev.modvoxel.client.ui.icon;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Item;
import dev.modvoxel.client.ui.icon.block.BlockClassifier;
import dev.modvoxel.client.ui.icon.block.BlockObjects;
import dev.modvoxel.client.ui.icon.block.BlockPlants;
import dev.modvoxel.client.ui.icon.block.BlockShape;
import dev.modvoxel.client.ui.icon.block.BlockShapes;
import dev.modvoxel.client.ui.icon.block.BlockStyle;
import dev.modvoxel.client.world.ProceduralAtlas;

import java.util.Locale;

import static dev.modvoxel.client.ui.icon.IconPixelOps.drawCracks;
import static dev.modvoxel.client.ui.icon.IconPixelOps.outline;
import static dev.modvoxel.client.ui.icon.IconPixelOps.tile;

/**
 * 用于确定性 16x16 方块图标生成的薄立面。分类、调色板、纹理和家庭剪影位于 {@code ui.icon.block}；此类解析图集图块，按形状系列调度并应用共享损坏/轮廓通道。
 */
final class IconBlockArt {

    private IconBlockArt() {
    }

    static int[] block(ResourceLocation blockId, ProceduralAtlas atlas, Item item) {
        String path = blockId.path().toLowerCase(Locale.ROOT);
        int[] sideRaw = tile(atlas, ProceduralAtlas.spriteId(blockId));
        ResourceLocation topId = ProceduralAtlas.variantSpriteId(blockId, "top");
        int[] topRaw = atlas == null ? null
                : atlas.findSprite(topId).map(sprite -> tile(atlas, topId)).orElse(null);
        BlockStyle style = new BlockStyle(path, sideRaw, topRaw);
        int[] out = switch (BlockClassifier.classifyBlock(path)) {
            case CUBE -> BlockShapes.drawCube(style);
            case SLAB -> BlockShapes.drawSlab(style);
            case STAIRS -> BlockShapes.drawStairs(style);
            case WALL -> BlockShapes.drawWall(style);
            case FENCE -> BlockShapes.drawFence(style);
            case FENCE_GATE -> BlockShapes.drawFenceGate(style);
            case DOOR -> BlockShapes.drawDoor(style);
            case TRAPDOOR -> BlockShapes.drawTrapdoor(style);
            case PANE -> BlockShapes.drawPane(style);
            case BARS -> BlockShapes.drawBars(style);
            case GLASS -> BlockShapes.drawGlass(style);
            case SAPLING -> BlockPlants.drawSapling(style);
            case FLOWER -> BlockPlants.drawFlower(style);
            case PLANT -> BlockPlants.drawPlant(style);
            case CROP -> BlockPlants.drawCropBlock(style);
            case MUSHROOM -> BlockPlants.drawMushroom(style);
            case CACTUS -> BlockPlants.drawCactus(style);
            case BAMBOO -> BlockPlants.drawBamboo(style);
            case VINE -> BlockPlants.drawVine(style);
            case LILY_PAD -> BlockPlants.drawLilyPad(style);
            case SEAGRASS -> BlockPlants.drawSeagrass(style);
            case KELP -> BlockPlants.drawKelp(style);
            case ROOTS -> BlockPlants.drawRoots(style);
            case POTTED -> BlockPlants.drawPotted(style);
            case CORAL -> BlockPlants.drawCoral(style);
            case FAN -> BlockPlants.drawFan(style);
            case TORCH -> BlockObjects.drawTorch(style);
            case LANTERN -> BlockObjects.drawLantern(style);
            case CANDLE -> BlockObjects.drawCandle(style);
            case SIGN -> BlockObjects.drawSign(style, false);
            case HANGING_SIGN -> BlockObjects.drawSign(style, true);
            case BANNER -> BlockObjects.drawBanner(style);
            case BED -> BlockObjects.drawBed(style);
            case CARPET -> BlockObjects.drawCarpet(style);
            case BUTTON -> BlockObjects.drawButton(style);
            case PRESSURE_PLATE -> BlockObjects.drawPressurePlate(style);
            case LEVER -> BlockObjects.drawLever(style);
            case RAIL -> BlockObjects.drawRail(style);
            case CAKE -> BlockObjects.drawCake(style);
            case POT -> BlockObjects.drawPot(style);
            case CHEST -> BlockObjects.drawChest(style);
            case SHULKER -> BlockObjects.drawShulker(style);
            case ANVIL -> BlockObjects.drawAnvil(style);
            case CAULDRON -> BlockObjects.drawCauldron(style);
            case CAMPFIRE -> BlockObjects.drawCampfire(style);
            case BELL -> BlockObjects.drawBell(style);
            case HOPPER -> BlockObjects.drawHopper(style);
            case BREWING_STAND -> BlockObjects.drawBrewingStand(style);
            case CONDUIT -> BlockObjects.drawConduit(style);
            case CHAIN -> BlockObjects.drawChain(style);
            case GRATE -> BlockObjects.drawGrate(style);
            case BULB -> BlockObjects.drawBulb(style);
            case ROD -> BlockObjects.drawRod(style);
            case CLUSTER -> BlockObjects.drawCluster(style);
            case STATUE -> BlockObjects.drawStatue(style);
        };
        if (path.contains("cracked") || path.contains("damaged")) {
            drawCracks(out, style.seed);
        }
        outline(out, 0.46f);
        return out;
    }
}
