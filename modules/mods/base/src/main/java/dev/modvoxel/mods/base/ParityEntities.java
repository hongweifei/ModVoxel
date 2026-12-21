package dev.modvoxel.mods.base;

import static dev.modvoxel.mods.base.ParityContent.id;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.EntityCategory;
import dev.modvoxel.api.content.EntityType;
import dev.modvoxel.api.mod.ModContext;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.Registry;

import java.util.ArrayList;
import java.util.List;

/** 实体奇偶生物和射弹的类型注册，类型属性来自资源表。 */
final class ParityEntities {

    private ParityEntities() {
    }

    static void registerEntityTypes(ModContext context, ParityTables tables) {
        Registry<EntityType> types = context.registries().registry(Registries.ENTITY_TYPE);
        List<EntityType> hostileTypes = new ArrayList<>();
        List<EntityType> passiveTypes = new ArrayList<>();
        for (ParityTables.EntityRow row : tables.entities()) {
            String path = row.path();
            ResourceLocation location = id(path);
            if (types.contains(location)) {
                continue;
            }
            EntityType type = new EntityType(row.settings());
            context.registries().register(Registries.ENTITY_TYPE, location, type);
            if (type.settings().category() == EntityCategory.HOSTILE) {
                hostileTypes.add(type);
            } else if (type.settings().category() == EntityCategory.PASSIVE) {
                passiveTypes.add(type);
            }
        }
        ParityMobRuntime.registerEvents(context, hostileTypes, passiveTypes);
    }
}
