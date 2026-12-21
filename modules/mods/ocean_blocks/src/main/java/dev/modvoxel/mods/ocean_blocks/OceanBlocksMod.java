package dev.modvoxel.mods.ocean_blocks;

import dev.modvoxel.api.mod.ModContext;
import dev.modvoxel.api.mod.ModInitializer;

/** ocean_blocks 主题内容入口点。 */
public final class OceanBlocksMod implements ModInitializer {
    @Override
    public void onInitialize(ModContext context) {
        OceanBlocksContent.register(context);
    }
}
