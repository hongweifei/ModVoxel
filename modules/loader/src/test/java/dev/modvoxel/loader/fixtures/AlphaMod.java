package dev.modvoxel.loader.fixtures;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.BlockSettings;
import dev.modvoxel.api.mod.ModContext;
import dev.modvoxel.api.mod.ModInitializer;
import dev.modvoxel.api.registry.Registries;

/**
 * 通过隔离的模组类加载器加载测试装置。
 */
public final class AlphaMod implements ModInitializer {

    @Override
    public void onInitialize(ModContext context) {
        context.registries().register(
                Registries.BLOCK,
                ResourceLocation.of("alpha", "alpha_block"),
                new Block(BlockSettings.builder().hardness(1.0f).build()));
    }
}
