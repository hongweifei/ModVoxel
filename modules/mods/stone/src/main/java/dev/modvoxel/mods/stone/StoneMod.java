package dev.modvoxel.mods.stone;

import dev.modvoxel.api.mod.ModContext;
import dev.modvoxel.api.mod.ModInitializer;
import dev.modvoxel.mods.kit.ContentCatalog;

/**
 * 捆绑的石头、土壤和矿物族含量模组的入口点。
 */
public final class StoneMod implements ModInitializer {

    @Override
    public void onInitialize(ModContext context) {
        StoneContent.register(new ContentCatalog(context));
    }
}
