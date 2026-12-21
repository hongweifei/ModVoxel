package dev.modvoxel.mods.flora;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Biome;
import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.mod.ModContext;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.engine.math.DeterministicRandom;
import dev.modvoxel.engine.world.ChunkColumn;
import dev.modvoxel.engine.world.World;
import dev.modvoxel.engine.worldgen.ChunkGeneratedEvent;
import dev.modvoxel.mods.kit.ContentIds;

/** 沙漠仙人掌的确定性区块生成特征。 */
final class FloraFeatures {
    private static final ResourceLocation CACTUS_ID = ContentIds.id(ContentIds.FLORA, "cactus");

    private final BlockState cactusState;
    private final Biome desert;

    private FloraFeatures(World world) {
        Registry<Block> blocks = world.registries().registry(Registries.BLOCK);
        this.cactusState = blocks.getOrThrow(CACTUS_ID).defaultState();
        ResourceLocation desertId = ContentIds.locateBiome(world.registries(), "desert");
        this.desert = desertId == null ? null
                : world.registries().registry(Registries.BIOME).get(desertId).orElse(null);
    }

    static void registerEvents(ModContext context) {
        context.events().subscribe(ChunkGeneratedEvent.class, event -> {
            FloraFeatures feature = new FloraFeatures(event.world());
            feature.generate(event.world(), event.chunk());
        });
    }

    private void generate(World world, ChunkColumn chunk) {
        BlockState air = world.emptyState();
        long seed = DeterministicRandom.mix(world.seed()
                ^ ((long) chunk.chunkX() << 32)
                ^ (chunk.chunkZ() & 0xFFFFFFFFL)
                ^ 0x2C4A7B1FEL);
        DeterministicRandom random = new DeterministicRandom(seed);
        for (int attempt = 0; attempt < 12; attempt++) {
            int localX = random.nextInt(16);
            int localZ = random.nextInt(16);
            int worldX = chunk.chunkX() * 16 + localX;
            int worldZ = chunk.chunkZ() * 16 + localZ;
            if (desert == null || world.biomeAt(worldX, worldZ) != desert) {
                continue;
            }
            int topLocal = findTopSolidLocal(chunk, localX, localZ, air);
            if (topLocal < 0 || topLocal + 2 >= chunk.height()) {
                continue;
            }
            if (!chunk.getBlock(localX, topLocal + 1, localZ).equals(air)) {
                continue;
            }
            int height = 1 + random.nextInt(3);
            for (int offset = 1; offset <= height && topLocal + offset < chunk.height(); offset++) {
                if (chunk.getBlock(localX, topLocal + offset, localZ).equals(air)) {
                    chunk.setBlock(localX, topLocal + offset, localZ, cactusState);
                }
            }
        }
    }

    private static int findTopSolidLocal(ChunkColumn chunk, int localX, int localZ, BlockState air) {
        for (int localY = chunk.height() - 1; localY >= 0; localY--) {
            BlockState state = chunk.getBlock(localX, localY, localZ);
            if (!state.equals(air) && state.block().settings().solid()) {
                return localY;
            }
        }
        return -1;
    }
}
