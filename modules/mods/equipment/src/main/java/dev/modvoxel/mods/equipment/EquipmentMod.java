package dev.modvoxel.mods.equipment;

import dev.modvoxel.api.mod.ModContext;
import dev.modvoxel.api.mod.ModInitializer;

/** equipment 主题内容入口点。 */
public final class EquipmentMod implements ModInitializer {
    @Override
    public void onInitialize(ModContext context) {
        EquipmentContent.register(context);
    }
}
