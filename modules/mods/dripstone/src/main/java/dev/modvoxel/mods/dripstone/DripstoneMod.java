package dev.modvoxel.mods.dripstone;

import dev.modvoxel.api.mod.ModContext;
import dev.modvoxel.api.mod.ModInitializer;

/** dripstone 主题内容入口点。 */
public final class DripstoneMod implements ModInitializer {
    @Override
    public void onInitialize(ModContext context) {
        DripstoneContent.register(context);
    }
}
