package dev.modvoxel.loader.fixtures;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.BlockSettings;
import dev.modvoxel.api.mod.ModContext;
import dev.modvoxel.api.mod.ModInitializer;
import dev.modvoxel.api.registry.Registries;

/**
 * 尝试注册与 AlphaMod 相同的 id，用于测试重复注册报告。
 */
public final class ConflictMod implements ModInitializer {

    @Override
    public void onInitialize(ModContext context) {
        context.registries().register(
                Registries.BLOCK,
                ResourceLocation.of("alpha", "alpha_block"),
                new Block(BlockSettings.builder().hardness(3.0f).build()));
    }
}
