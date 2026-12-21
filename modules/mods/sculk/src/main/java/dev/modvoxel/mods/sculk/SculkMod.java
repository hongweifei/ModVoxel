package dev.modvoxel.mods.sculk;

import dev.modvoxel.api.mod.ModContext;
import dev.modvoxel.api.mod.ModInitializer;

/** sculk 主题内容入口点。 */
public final class SculkMod implements ModInitializer {
    @Override
    public void onInitialize(ModContext context) {
        SculkContent.register(context);
    }
}
