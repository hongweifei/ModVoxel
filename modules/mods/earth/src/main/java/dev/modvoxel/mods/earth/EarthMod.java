package dev.modvoxel.mods.earth;

import dev.modvoxel.api.mod.ModContext;
import dev.modvoxel.api.mod.ModInitializer;

/** earth 主题内容入口点。 */
public final class EarthMod implements ModInitializer {
    @Override
    public void onInitialize(ModContext context) {
        EarthContent.register(context);
    }
}
