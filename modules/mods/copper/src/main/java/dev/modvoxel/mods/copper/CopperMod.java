package dev.modvoxel.mods.copper;

import dev.modvoxel.api.mod.ModContext;
import dev.modvoxel.api.mod.ModInitializer;
import dev.modvoxel.mods.kit.ContentCatalog;

/**
 * 捆绑铜氧化和打蜡系列的切入点模组。
 */
public final class CopperMod implements ModInitializer {

    @Override
    public void onInitialize(ModContext context) {
        CopperContent.register(new ContentCatalog(context));
    }
}
