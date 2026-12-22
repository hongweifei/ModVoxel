package dev.modvoxel.mods.base;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.mod.ModContext;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.engine.entity.Entity;
import dev.modvoxel.engine.entity.EntityDeathEvent;
import dev.modvoxel.engine.entity.EntityFactory;
import dev.modvoxel.engine.experience.ExperienceOrbEntity;
import dev.modvoxel.engine.experience.ExperienceOrbs;

/** 基础模组的经验球工厂与生物击杀经验掉落。 */
final class BaseExperienceRuntime {

    private BaseExperienceRuntime() {
    }

    static void register(ModContext context) {
        ResourceLocation orbId = ResourceLocation.of(BaseMod.NAMESPACE, "experience_orb");
        if (context.registries().registry(Registries.ENTITY_TYPE).contains(orbId)) {
            context.registries().register(EntityFactory.REGISTRY_TYPE, orbId,
                    (id, type, position) -> new ExperienceOrbEntity(id, type, position));
        }
        context.events().subscribe(EntityDeathEvent.class, BaseExperienceRuntime::dropExperience);
    }

    private static void dropExperience(EntityDeathEvent event) {
        Entity entity = event.entity();
        if (entity instanceof ExperienceOrbEntity) {
            return;
        }
        int reward = entity.experienceReward();
        if (reward <= 0) {
            reward = rewardFor(event, entity);
        }
        if (reward > 0) {
            ExperienceOrbs.spawn(event.world(), entity.position(), reward);
        }
    }

    private static int rewardFor(EntityDeathEvent event, Entity entity) {
        Registry<dev.modvoxel.api.content.EntityType> types =
                event.world().registries().registry(Registries.ENTITY_TYPE);
        String path = types.keyOf(entity.type())
                .map(key -> key.location().path())
                .orElse("");
        return switch (path) {
            case "zombie", "skeleton", "creeper", "spider", "frostbite" -> 5;
            case "pillager", "vindicator", "witch" -> 5;
            case "evoker" -> 10;
            case "ravager" -> 12;
            case "cow", "pig", "sheep", "chicken", "rabbit" ->
                    1 + (PathHash.of(entity.id()) % 3);
            case "cod", "salmon", "tropical_fish", "pufferfish", "squid" ->
                    1 + (PathHash.of(entity.id()) % 3);
            case "bat" -> 1;
            default -> 0;
        };
    }

    private static final class PathHash {
        private PathHash() {
        }

        static int of(int id) {
            return Math.floorMod(id * 0x9E3779B1, 3);
        }
    }
}
