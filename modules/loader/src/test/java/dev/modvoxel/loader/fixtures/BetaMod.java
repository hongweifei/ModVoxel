package dev.modvoxel.loader.fixtures;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.BlockSettings;
import dev.modvoxel.api.mod.ModContext;
import dev.modvoxel.api.mod.ModInitializer;
import dev.modvoxel.api.registry.Registries;

/**
 * 取决于 {@link AlphaMod} 的注册是否存在，证明依赖优先顺序。
 */
public final class BetaMod implements ModInitializer {

    @Override
    public void onInitialize(ModContext context) {
        if (!context.registries().registry(Registries.BLOCK)
                .contains(ResourceLocation.of("alpha", "alpha_block"))) {
            throw new IllegalStateException("beta initialized before alpha registered its block");
        }
        context.registries().register(
                Registries.BLOCK,
                ResourceLocation.of("beta", "beta_block"),
                new Block(BlockSettings.builder().hardness(2.0f).build()));
    }
}
