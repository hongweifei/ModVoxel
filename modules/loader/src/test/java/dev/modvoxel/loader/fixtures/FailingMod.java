package dev.modvoxel.loader.fixtures;

import dev.modvoxel.api.mod.ModContext;
import dev.modvoxel.api.mod.ModInitializer;

/**
 * 注册一个方块后总是初始化失败。
 */
public final class FailingMod implements ModInitializer {

    @Override
    public void onInitialize(ModContext context) {
        context.registries().register(
                dev.modvoxel.api.registry.Registries.BLOCK,
                dev.modvoxel.api.ResourceLocation.of("failing", "partial_block"),
                new dev.modvoxel.api.content.Block(dev.modvoxel.api.content.BlockSettings.builder().build()));
        throw new IllegalStateException("intentional initialization failure");
    }
}
