package dev.modvoxel.mods.sandstone;

import dev.modvoxel.api.mod.ModContext;
import dev.modvoxel.api.mod.ModInitializer;

/** sandstone 主题内容入口点。 */
public final class SandstoneMod implements ModInitializer {
    @Override
    public void onInitialize(ModContext context) {
        SandstoneContent.register(context);
    }
}
