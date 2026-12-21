package dev.modvoxel.mods.stone;

import dev.modvoxel.api.mod.ModContext;
import dev.modvoxel.api.mod.ModInitializer;

/** 基础石质主体主题入口点。 */
public final class StoneMod implements ModInitializer {
    @Override
    public void onInitialize(ModContext context) {
        StoneContent.register(context);
    }
}
