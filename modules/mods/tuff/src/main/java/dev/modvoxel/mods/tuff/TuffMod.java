package dev.modvoxel.mods.tuff;

import dev.modvoxel.api.mod.ModContext;
import dev.modvoxel.api.mod.ModInitializer;

/** tuff 主题内容入口点。 */
public final class TuffMod implements ModInitializer {
    @Override
    public void onInitialize(ModContext context) {
        TuffContent.register(context);
    }
}
