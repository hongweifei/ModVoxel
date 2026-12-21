package dev.modvoxel.mods.color;

import dev.modvoxel.api.mod.ModContext;
import dev.modvoxel.api.mod.ModInitializer;
import dev.modvoxel.mods.kit.ContentCatalog;

/**
 * 捆绑的十六色内容模组的入口点。
 */
public final class ColorMod implements ModInitializer {

    @Override
    public void onInitialize(ModContext context) {
        ColorContent.register(new ContentCatalog(context));
    }
}
