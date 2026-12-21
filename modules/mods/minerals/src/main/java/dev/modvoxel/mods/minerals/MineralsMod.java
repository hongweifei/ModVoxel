package dev.modvoxel.mods.minerals;

import dev.modvoxel.api.mod.ModContext;
import dev.modvoxel.api.mod.ModInitializer;

/** minerals 主题内容入口点。 */
public final class MineralsMod implements ModInitializer {
    @Override
    public void onInitialize(ModContext context) {
        MineralsContent.register(context);
    }
}
