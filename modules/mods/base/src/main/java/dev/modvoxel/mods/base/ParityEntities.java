package dev.modvoxel.mods.base;

import static dev.modvoxel.mods.base.ParityContent.*;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Biome;
import dev.modvoxel.api.content.BiomeSettings;
import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.BlockEntitySettings;
import dev.modvoxel.api.content.BlockEntityType;
import dev.modvoxel.api.content.BlockSettings;
import dev.modvoxel.api.content.CookingMethod;
import dev.modvoxel.api.content.CookingRecipe;
import dev.modvoxel.api.content.Enchantment;
import dev.modvoxel.api.content.EnchantmentRarity;
import dev.modvoxel.api.content.EnchantmentSettings;
import dev.modvoxel.api.content.EntityCategory;
import dev.modvoxel.api.content.EntitySettings;
import dev.modvoxel.api.content.EntityType;
import dev.modvoxel.api.content.Item;
import dev.modvoxel.api.content.ItemIngredient;
import dev.modvoxel.api.content.ItemSettings;
import dev.modvoxel.api.content.LootTable;
import dev.modvoxel.api.content.Menu;
import dev.modvoxel.api.content.MenuSettings;
import dev.modvoxel.api.content.MobEffect;
import dev.modvoxel.api.content.MobEffectSettings;
import dev.modvoxel.api.content.Particle;
import dev.modvoxel.api.content.ParticleSettings;
import dev.modvoxel.api.content.Recipe;
import dev.modvoxel.api.content.ShapedRecipe;
import dev.modvoxel.api.content.SoundEvent;
import dev.modvoxel.api.content.ToolClass;
import dev.modvoxel.api.mod.ModContext;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.api.registry.RegistryKey;
import dev.modvoxel.engine.block.BlockEntityFactory;
import dev.modvoxel.engine.block.ChestBlockEntity;
import dev.modvoxel.engine.block.FurnaceBlockEntity;
import dev.modvoxel.engine.block.SignBlockEntity;

import java.util.ArrayList;
import java.util.List;

/** 实体奇偶生物和射弹的类型注册和类别/设置规则。 */
final class ParityEntities {

    private ParityEntities() {
    }

    static void registerEntityTypes(ModContext context) {
        Registry<EntityType> types = context.registries().registry(Registries.ENTITY_TYPE);
        List<EntityType> hostileTypes = new ArrayList<>();
        List<EntityType> passiveTypes = new ArrayList<>();
        for (String path : ENTITIES) {
            ResourceLocation location = id(path);
            if (types.contains(location)) {
                continue;
            }
            EntityType type = new EntityType(entitySettings(path));
            context.registries().register(Registries.ENTITY_TYPE, location, type);
            if (type.settings().category() == EntityCategory.HOSTILE) {
                hostileTypes.add(type);
            } else if (type.settings().category() == EntityCategory.PASSIVE) {
                passiveTypes.add(type);
            }
        }
        ParityMobRuntime.registerEvents(context, hostileTypes, passiveTypes);
    }

    private static EntitySettings entitySettings(String path) {
        if (path.equals("player")) {
            return new EntitySettings(20.0, 0.6, 1.8, 0.1, EntityCategory.PASSIVE, 1.0, 0.0, 40);
        }
        if (path.endsWith("_boat") || path.endsWith("_raft") || path.endsWith("_chest_boat")
                || path.endsWith("_chest_raft")) {
            return new EntitySettings(4.0, 1.375, 0.5625, 0.0, EntityCategory.MISC, 0.0, 0.0, 40);
        }
        if (path.endsWith("_minecart") || path.equals("minecart")) {
            return new EntitySettings(4.0, 0.98, 0.7, 0.0, EntityCategory.MISC, 0.0, 0.0, 40);
        }
        if (isProjectileOrEffect(path)) {
            return new EntitySettings(1.0, 0.25, 0.25, 0.0, EntityCategory.MISC, 0.0, 0.0, 40);
        }
        if (isHostile(path)) {
            double ranged = path.contains("skeleton") || path.contains("pillager")
                    || path.contains("evoker") || path.contains("witch")
                    || path.contains("blaze") || path.contains("ghast")
                    || path.contains("shulker") || path.contains("breeze")
                    || path.contains("bogged") || path.contains("parched") ? 2.0 : 0.0;
            return new EntitySettings(20.0, 0.6, 1.95, 0.21, EntityCategory.HOSTILE,
                    path.contains("warden") || path.contains("ravager") ? 6.0 : 2.5, ranged, 40);
        }
        if (isAmbient(path)) {
            return new EntitySettings(6.0, 0.5, 0.5, 0.12, EntityCategory.AMBIENT, 0.0, 0.0, 40);
        }
        if (isPassive(path)) {
            return new EntitySettings(10.0, 0.9, 0.9, 0.15, EntityCategory.PASSIVE, 0.0, 0.0, 40);
        }
        return new EntitySettings(4.0, 0.5, 0.5, 0.0, EntityCategory.MISC, 0.0, 0.0, 40);
    }

    private static boolean isProjectileOrEffect(String path) {
        return path.equals("arrow") || path.equals("spectral_arrow") || path.equals("trident")
                || path.equals("egg") || path.equals("ender_pearl") || path.equals("eye_of_ender")
                || path.equals("experience_bottle") || path.equals("experience_orb")
                || path.equals("firework_rocket") || path.equals("fireball")
                || path.equals("small_fireball") || path.equals("dragon_fireball")
                || path.equals("wither_skull") || path.equals("snowball")
                || path.equals("llama_spit") || path.equals("shulker_bullet")
                || path.equals("wind_charge") || path.equals("breeze_wind_charge")
                || path.equals("fishing_bobber") || path.equals("lightning_bolt")
                || path.equals("area_effect_cloud") || path.equals("lingering_potion")
                || path.equals("splash_potion") || path.equals("evoker_fangs")
                || path.equals("end_crystal") || path.equals("tnt") || path.equals("falling_block")
                || path.equals("armor_stand") || path.equals("painting") || path.equals("item_frame")
                || path.equals("glow_item_frame") || path.equals("leash_knot") || path.equals("marker")
                || path.equals("interaction") || path.equals("block_display")
                || path.equals("item_display") || path.equals("text_display")
                || path.equals("mannequin") || path.equals("cushion")
                || path.equals("ominous_item_spawner") || path.equals("item");
    }

    private static boolean isHostile(String path) {
        return switch (path) {
            case "blaze", "bogged", "breeze", "cave_spider", "creaking", "creeper", "drowned",
                 "elder_guardian", "enderman", "endermite", "evoker", "ghast", "giant", "guardian",
                 "hoglin", "husk", "illusioner", "magma_cube", "phantom", "piglin", "piglin_brute",
                 "pillager", "ravager", "shulker", "silverfish", "skeleton", "slime", "spider",
                 "stray", "vex", "vindicator", "warden", "witch", "wither", "wither_skeleton",
                 "zoglin", "zombie", "zombie_horse", "zombie_villager", "zombified_piglin",
                 "zombie_nautilus", "parched", "camel_husk" -> true;
            default -> false;
        };
    }

    private static boolean isAmbient(String path) {
        return path.equals("bat") || path.equals("squid") || path.equals("glow_squid")
                || path.equals("tadpole") || path.equals("nautilus");
    }

    private static boolean isPassive(String path) {
        return switch (path) {
            case "allay", "armadillo", "axolotl", "bee", "camel", "cat", "chicken", "cod", "copper_golem",
                 "cow", "dolphin", "donkey", "fox", "frog", "goat", "happy_ghast", "horse", "iron_golem",
                 "llama", "mooshroom", "mule", "ocelot", "panda", "parrot", "pig", "polar_bear",
                 "pufferfish", "rabbit", "salmon", "sheep", "sniffer", "snow_golem", "strider",
                 "trader_llama", "tropical_fish", "turtle", "villager", "wandering_trader", "wolf",
                 "sulfur_cube" -> true;
            default -> false;
        };
    }
}
