package dev.modvoxel.mods.farming;

import dev.modvoxel.api.mod.ModContext;
import dev.modvoxel.api.mod.ModInitializer;

/** farming 主题内容入口点。 */
public final class FarmingMod implements ModInitializer {
    @Override
    public void onInitialize(ModContext context) {
        FarmingContent.register(context);
    }
}
