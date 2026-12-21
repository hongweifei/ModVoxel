package dev.modvoxel.mods.workstations;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.CookingMethod;
import dev.modvoxel.api.mod.ModContext;
import dev.modvoxel.api.mod.ModInitializer;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.engine.block.FurnaceBlockEntity;

/** workstations 主题内容入口点。 */
public final class WorkstationsMod implements ModInitializer {
    @Override
    public void onInitialize(ModContext context) {
        WorkstationsContent.register(context);
        configureCookingStations(context);
    }

    /** 为共享炉子方块实体类型绑定高炉与烟熏炉的烹饪方法。 */
    private static void configureCookingStations(ModContext context) {
        var types = context.registries().registry(Registries.BLOCK_ENTITY_TYPE);
        types.get(ResourceLocation.of("modvoxel.base", "blast_furnace"))
                .ifPresent(type -> FurnaceBlockEntity.registerCookingMethod(type, CookingMethod.BLASTING));
        types.get(ResourceLocation.of("modvoxel.base", "smoker"))
                .ifPresent(type -> FurnaceBlockEntity.registerCookingMethod(type, CookingMethod.SMOKING));
    }
}
