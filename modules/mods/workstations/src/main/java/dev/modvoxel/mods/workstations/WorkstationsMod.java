package dev.modvoxel.mods.workstations;

import dev.modvoxel.api.mod.ModContext;
import dev.modvoxel.api.mod.ModInitializer;

/** workstations 主题内容入口点。 */
public final class WorkstationsMod implements ModInitializer {
    @Override
    public void onInitialize(ModContext context) {
        WorkstationsContent.register(context);
    }
}
