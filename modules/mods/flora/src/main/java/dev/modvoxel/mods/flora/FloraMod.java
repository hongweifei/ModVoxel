package dev.modvoxel.mods.flora;

import dev.modvoxel.api.mod.ModContext;
import dev.modvoxel.api.mod.ModInitializer;

/** flora 主题内容入口点。 */
public final class FloraMod implements ModInitializer {
    @Override
    public void onInitialize(ModContext context) {
        FloraContent.register(context);
    }
}
