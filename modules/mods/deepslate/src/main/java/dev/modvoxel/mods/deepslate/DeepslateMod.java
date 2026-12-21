package dev.modvoxel.mods.deepslate;

import dev.modvoxel.api.mod.ModContext;
import dev.modvoxel.api.mod.ModInitializer;

/** deepslate 主题内容入口点。 */
public final class DeepslateMod implements ModInitializer {
    @Override
    public void onInitialize(ModContext context) {
        DeepslateContent.register(context);
    }
}
