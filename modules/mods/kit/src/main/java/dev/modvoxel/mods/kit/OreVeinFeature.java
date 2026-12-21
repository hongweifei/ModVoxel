package dev.modvoxel.mods.kit;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.content.DimensionSettings;
import dev.modvoxel.api.mod.ModContext;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.engine.math.DeterministicRandom;
import dev.modvoxel.engine.world.ChunkColumn;
import dev.modvoxel.engine.world.World;
import dev.modvoxel.engine.worldgen.ChunkGeneratedEvent;

import java.util.List;

/** 通用确定性矿脉特征：在区块生成完成后将矿石替换进石质宿主。 */
public final class OreVeinFeature {

    public record OrePair(ResourceLocation stoneOre, ResourceLocation deepslateOre) {
    }

    private static final int[][] VEIN_OFFSETS = {{0, 0, 0}, {1, 0, 0}, {0, 1, 0}, {1, 1, 0}};
    public static final int STONE_ORE_MIN_Y = 4;
    public static final int STONE_ORE_SPAN = 15;
    public static final int DEEPSLATE_ORE_MIN_Y = -54;
    public static final int DEEPSLATE_ORE_SPAN = 42;

    private final List<OrePair> pairs;
    private final long salt;
    private BlockState host;
    private BlockState[] stoneOres;
    private BlockState[] deepslateOres;
    private boolean resolved;

    private OreVeinFeature(List<OrePair> pairs) {
        this.pairs = List.copyOf(pairs);
        this.salt = pairs.toString().hashCode() * 0x9E3779B97F4A7C15L;
    }

    public static void registerEvents(ModContext context, List<OrePair> pairs) {
        OreVeinFeature feature = new OreVeinFeature(pairs);
        context.events().subscribe(ChunkGeneratedEvent.class,
                event -> feature.generate(event.world(), event.chunk()));
    }

    private void resolve(World world) {
        if (resolved) {
            return;
        }
        Registry<Block> blocks = world.registries().registry(Registries.BLOCK);
        Block hostBlock = blocks.getOrThrow(ContentIds.id(ContentIds.STONE, "stone"));
        host = hostBlock.defaultState();
        stoneOres = new BlockState[pairs.size()];
        deepslateOres = new BlockState[pairs.size()];
        for (int index = 0; index < pairs.size(); index++) {
            OrePair pair = pairs.get(index);
            stoneOres[index] = blocks.get(pair.stoneOre()).map(Block::defaultState).orElse(null);
            deepslateOres[index] = blocks.get(pair.deepslateOre()).map(Block::defaultState).orElse(null);
        }
        resolved = true;
    }

    private void generate(World world, ChunkColumn chunk) {
        resolve(world);
        DimensionSettings dimension = world.dimension().settings();
        long seed = DeterministicRandom.mix(
                world.seed()
                        ^ ((long) chunk.chunkX() << 32)
                        ^ (chunk.chunkZ() & 0xFFFFFFFFL)
                        ^ 0x51A7E5EEDL
                        ^ salt);
        DeterministicRandom random = new DeterministicRandom(seed);
        for (int index = 0; index < pairs.size(); index++) {
            int worldY = STONE_ORE_MIN_Y + random.nextInt(STONE_ORE_SPAN);
            if (stoneOres[index] != null) {
                placeVein(chunk, dimension, random, stoneOres[index], worldY);
            }
        }
        for (int index = 0; index < pairs.size(); index++) {
            int worldY = DEEPSLATE_ORE_MIN_Y + random.nextInt(DEEPSLATE_ORE_SPAN);
            if (deepslateOres[index] != null) {
                placeVein(chunk, dimension, random, deepslateOres[index], worldY);
            }
        }
    }

    private void placeVein(ChunkColumn chunk, DimensionSettings dimension, DeterministicRandom random,
                           BlockState ore, int worldY) {
        int localX = random.nextInt(15);
        int localZ = random.nextInt(15);
        int localY = worldY - dimension.minY();
        for (int[] offset : VEIN_OFFSETS) {
            int x = localX + offset[0];
            int y = localY + offset[1];
            int z = localZ + offset[2];
            if (x < 0 || x >= 16 || z < 0 || z >= 16 || y < 0 || y >= chunk.height()) {
                continue;
            }
            if (chunk.getBlock(x, y, z).equals(host)) {
                chunk.setBlock(x, y, z, ore);
            }
        }
    }
}
