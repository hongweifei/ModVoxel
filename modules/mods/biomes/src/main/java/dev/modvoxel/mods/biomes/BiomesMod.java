package dev.modvoxel.mods.biomes;

import dev.modvoxel.api.mod.ModContext;
import dev.modvoxel.api.mod.ModInitializer;

/** biomes 主题内容入口点。 */
public final class BiomesMod implements ModInitializer {
    @Override
    public void onInitialize(ModContext context) {
        BiomesContent.register(context);
    }
}
