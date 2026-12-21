package dev.modvoxel.mods.amethyst;

import dev.modvoxel.api.mod.ModContext;
import dev.modvoxel.api.mod.ModInitializer;

/** amethyst 主题内容入口点。 */
public final class AmethystMod implements ModInitializer {
    @Override
    public void onInitialize(ModContext context) {
        AmethystContent.register(context);
    }
}
