package dev.modvoxel.mods.wood;

import dev.modvoxel.api.mod.ModContext;
import dev.modvoxel.api.mod.ModInitializer;
import dev.modvoxel.mods.kit.ContentCatalog;

/**
 * 捆绑的木材系列内容的入口点模组。
 */
public final class WoodMod implements ModInitializer {

    @Override
    public void onInitialize(ModContext context) {
        WoodContent.register(new ContentCatalog(context));
    }
}
