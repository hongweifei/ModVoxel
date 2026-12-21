package dev.modvoxel.mods.end_blocks;

import dev.modvoxel.api.mod.ModContext;
import dev.modvoxel.api.mod.ModInitializer;

/** end_blocks 主题内容入口点。 */
public final class EndBlocksMod implements ModInitializer {
    @Override
    public void onInitialize(ModContext context) {
        EndBlocksContent.register(context);
    }
}
