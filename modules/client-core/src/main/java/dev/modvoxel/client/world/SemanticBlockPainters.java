package dev.modvoxel.client.world;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Block;
import dev.modvoxel.client.world.SemanticTiles.Variant;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import static dev.modvoxel.client.world.SemanticLiquidTiles.drawLiquidMain;
import static dev.modvoxel.client.world.SemanticMineralPainters.*;
import static dev.modvoxel.client.world.SemanticPatternPainters.*;
import static dev.modvoxel.client.world.SemanticTerrainPainters.*;
import static dev.modvoxel.client.world.SemanticWoodPainters.*;
import static dev.modvoxel.client.world.SemanticTileCanvas.SIZE;
import static dev.modvoxel.client.world.SemanticTileMath.*;
import static dev.modvoxel.client.world.SemanticFloraPainters.*;
import static dev.modvoxel.client.world.SemanticObjectPainters.*;
import static dev.modvoxel.client.world.SemanticTilePalette.*;

/** 程序方块瓷砖画家和方块变体生成器。 */
final class SemanticBlockPainters {
    private SemanticBlockPainters() {
    }

    static byte[] blockMain(ResourceLocation id, Block block) {
        long seed = seedOf("block/" + id);
        Family family = classify(id);
        SemanticTileCanvas canvas = new SemanticTileCanvas();
        if (block != null && block.settings().liquid()) {
            drawLiquidMain(canvas, seed, LiquidAppearance.forBlock(block, id));
            return canvas.pixels;
        }
        if (SemanticRedstonePainters.isRedstonePath(id.path())) {
            SemanticRedstonePainters.drawMain(canvas, id, block);
            return canvas.pixels;
        }
        switch (family) {
            case AIR -> canvas.fill(0, 0, 0, 0);
            case GRASS -> drawGrassSide(canvas, seed);
            case LOG -> drawBark(canvas, seed, woodColor(id, seed));
            case PLANKS -> drawPlanks(canvas, seed, woodColor(id, seed ^ 0x51A7L));
            case LEAVES -> {
                int[] leaves = leafPalette(id);
                drawLeaves(canvas, seed, leaves[0], leaves[1], leaves[2]);
            }
            case WATER -> drawLiquidMain(canvas, seed, LiquidAppearance.forBlockId(id));
            case LAVA -> drawLiquidMain(canvas, seed, LiquidAppearance.forBlockId(id));
            case GLASS -> drawGlass(canvas, seed);
            case TORCH -> drawTorch(canvas, seed);
            case BRITTLE_ICE -> drawIce(canvas, seed, 0x9AD4EE, 0xC8ECFA, 0x6FAED0);
            case PACKED_ICE -> drawPackedIce(canvas, seed, 0x7FC8E8, 0xB8E8F7, 0x4E9CC4);
            case BLUE_ICE -> drawPackedIce(canvas, seed, 0x3F84D6, 0x73B7F2, 0x255FA8);
            case FROSTED_ICE -> drawFrostedIce(canvas, seed);
            case ICE -> drawIce(canvas, seed, 0x8FCBE8, 0xD7F1FC, 0x5D9CC0);
            case ICICLE -> drawIcicleTile(canvas, seed);
            case SNOW -> drawSnow(canvas, seed, 0xF2F7FB, 0xCFDFEC, 0xFFFFFF);
            case SNOW_BRICKS -> drawSnow(canvas, seed, 0xEEF5FA, 0xCFE0EF, 0xFFFFFF);
            case CALCITE -> drawCalcite(canvas, seed);
            case SOULSHALE -> drawSoulshale(canvas, seed);
            case ORE -> drawOre(canvas, seed, id, block);
            case CRYSTAL -> drawCrystal(canvas, seed, 0x7AD6F0, 0xE0FBFF, 0x3A8FB8);
            case AMETHYST -> drawCrystal(canvas, seed, 0x9A6BE0, 0xE2C8FF, 0x5E3A9E);
            case SULFUR -> drawSulfur(canvas, seed);
            case METAL -> drawMetalBlock(canvas, seed, metalColor(id, seed));
            case JUXEBOX -> drawJukebox(canvas, seed);
            case CHEST -> drawChest(canvas, seed, woodColor(seed));
            case BARREL -> drawBarrel(canvas, seed);
            case DIRT -> drawDirt(canvas, seed);
            case SAND -> drawSand(canvas, seed);
            case SANDSTONE -> drawSandstone(canvas, seed);
            case STONE -> drawStone(canvas, seed, 0x8A8F96, 0xB2B8BE, 0x5F646B);
            case DEEPSLATE -> drawDeepslate(canvas, seed);
            case COBBLE -> drawCobble(canvas, seed);
            case GRAVEL -> drawGravel(canvas, seed);
            case CLAY -> drawClay(canvas, seed);
            case COLOR -> drawColorBlock(canvas, seed, id);
            case BED -> drawBed(canvas, seed, id);
            case BANNER -> drawBanner(canvas, seed, id);
            case COPPER -> drawCopper(canvas, seed, id);
            case TUFF -> drawStone(canvas, seed, 0x6E6F66, 0x8C8D7F, 0x4D4E47);
            case BLACKSTONE -> drawStone(canvas, seed, 0x322E36, 0x4A4550, 0x1E1B22);
            case BASALT -> drawBasalt(canvas, seed);
            case CROP -> drawCrop(canvas, seed, 0);
            case FLOWER -> drawFlower(canvas, seed, id);
            case PLANT -> drawPlant(canvas, seed, id);
            case SAPLING -> drawSapling(canvas, seed, id);
            case MUSHROOM -> drawMushroom(canvas, seed, id);
            case CACTUS -> drawCactus(canvas, seed, id);
            case BAMBOO -> drawBamboo(canvas, seed);
            case LANTERN -> drawLantern(canvas, seed);
            case BARS -> drawBars(canvas, seed);
            default -> drawFallback(canvas, seed, "block/" + id);
        }
        applyModifiers(canvas, seed, id, family);
        return canvas.pixels;
    }

    static List<Variant> blockVariants(ResourceLocation id, Block block) {
        List<Variant> variants = new ArrayList<>();
        long seed = seedOf("block/" + id);
        Family family = classify(id);
        String path = id.path().toLowerCase(Locale.ROOT);
        Set<String> tokens = tokens(path);
        if (family == Family.GRASS) {
            SemanticTileCanvas top = new SemanticTileCanvas();
            drawGrassTop(top, seed ^ 0x11L);
            variants.add(new Variant("top", top.pixels));
            SemanticTileCanvas bottom = new SemanticTileCanvas();
            drawDirt(bottom, seed ^ 0x22L);
            variants.add(new Variant("bottom", bottom.pixels));
        } else if (family == Family.LOG) {
            SemanticTileCanvas top = new SemanticTileCanvas();
            drawLogRings(top, seed ^ 0x33L, woodColor(id, seed));
            variants.add(new Variant("top", top.pixels));
        } else if (tokens.contains("pillar")) {
            SemanticTileCanvas top = new SemanticTileCanvas();
            drawPillarEnd(top, seed ^ 0x44L, baseMaterialColor(family, id, seed));
            variants.add(new Variant("top", top.pixels));
        } else if (family == Family.CROP && block != null) {
            String propertyName = block.property("age").isPresent() ? "age"
                    : block.property("stage").isPresent() ? "stage" : null;
            if (propertyName != null) {
                for (int stage = 1; stage <= 3; stage++) {
                    SemanticTileCanvas stageCanvas = new SemanticTileCanvas();
                    drawCrop(stageCanvas, seed, stage);
                    variants.add(new Variant("stage" + stage, stageCanvas.pixels));
                }
            }
        }
        if (tokens.contains("brittle") || family == Family.BRITTLE_ICE) {
            int maxCrack = 3;
            if (block != null) {
                var property = block.property("crack");
                if (property.isPresent()) {
                    int max = 0;
                    for (Object value : property.get().values()) {
                        if (value instanceof Integer integer) {
                            max = Math.max(max, integer);
                        }
                    }
                    if (max > 0) {
                        maxCrack = max;
                    }
                }
            }
            for (int stage = 1; stage <= maxCrack; stage++) {
                SemanticTileCanvas cracked = new SemanticTileCanvas();
                System.arraycopy(blockMain(id, block), 0, cracked.pixels, 0, cracked.pixels.length);
                drawCrackOverlay(cracked, seed, stage, maxCrack);
                variants.add(new Variant("crack" + stage, cracked.pixels));
            }
        }
        if (SemanticRedstonePainters.isRedstonePath(path)) {
            variants.addAll(SemanticRedstonePainters.variants(id, block, blockMain(id, block)));
        }
        return variants;
    }

    private static void applyModifiers(SemanticTileCanvas canvas, long seed, ResourceLocation id, Family family) {
        Set<String> tokens = tokens(id.path().toLowerCase(Locale.ROOT));
        if (family == Family.AIR || family == Family.TORCH || family == Family.GLASS
                || family == Family.WATER || family == Family.LAVA || family == Family.LEAVES || family == Family.CRYSTAL
                || family == Family.AMETHYST || family == Family.ICICLE || family == Family.CROP
                || family == Family.FLOWER || family == Family.PLANT || family == Family.SAPLING
                || family == Family.MUSHROOM || family == Family.CACTUS || family == Family.BAMBOO
                || family == Family.LANTERN || family == Family.BARS) {
            return;
        }
        int base = baseMaterialColor(family, id, seed);
        if (tokens.contains("polished")) {
            drawPolishedGlints(canvas, seed ^ 0x9911L, base);
        }
        if (tokens.contains("chiseled")) {
            drawChiseledFrame(canvas, seed ^ 0xC415L, base);
        }
        if (tokens.contains("bricks") || tokens.contains("brick")) {
            drawBrickPattern(canvas, seed ^ 0xB71C3L, base, shade(base, 0.62f));
        }
        if (tokens.contains("pillar")) {
            drawPillarFlutes(canvas, seed ^ 0x9111L, base);
        }
        if (tokens.contains("cracked") || tokens.contains("chipped")) {
            drawCrackOverlay(canvas, seed ^ 0xC7ACL, 2, 3);
        }
    }
}
