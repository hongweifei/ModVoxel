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

/** 状态-效果、结界、菜单、粒子和声音-事件注册。 */
final class ParityEffects {

    private ParityEffects() {
    }

    static void registerEffects(ModContext context) {
        Registry<MobEffect> effects = context.registries().registry(Registries.MOB_EFFECT);
        for (String path : EFFECTS) {
            ResourceLocation location = id(path);
            if (effects.contains(location)) {
                continue;
            }
            context.registries().register(Registries.MOB_EFFECT, location,
                    new MobEffect(new MobEffectSettings(effectColor(path), 255, isBeneficial(path))));
        }
    }

    private static int effectColor(String path) {
        if (path.equals("poison") || path.equals("instant_damage") || path.equals("wither")
                || path.equals("bad_omen") || path.equals("raid_omen") || path.equals("trial_omen")) {
            return 0x7A9A3A;
        }
        if (path.equals("regeneration") || path.equals("instant_health") || path.equals("saturation")
                || path.equals("health_boost")) {
            return 0xE8607A;
        }
        if (path.equals("fire_resistance") || path.equals("strength")) {
            return 0xD8603A;
        }
        if (path.equals("speed") || path.equals("haste") || path.equals("jump_boost")) {
            return 0x8AB8E0;
        }
        if (path.equals("night_vision") || path.equals("glowing")) {
            return 0x9A8AE0;
        }
        if (path.equals("freezing") || path.equals("slowness") || path.equals("mining_fatigue")) {
            return 0x7AC8E0;
        }
        return 0x9AA0A8;
    }

    private static boolean isBeneficial(String path) {
        return switch (path) {
            case "absorption", "breath_of_the_nautilus", "conduit_power", "dolphins_grace",
                 "fire_resistance", "glowing", "haste", "health_boost", "hero_of_the_village",
                 "instant_health", "invisibility", "jump_boost", "luck", "night_vision",
                 "regeneration", "resistance", "saturation", "slow_falling", "speed", "strength",
                 "water_breathing" -> true;
            default -> false;
        };
    }

    static void registerEnchantments(ModContext context) {
        Registry<Enchantment> enchantments = context.registries().registry(Registries.ENCHANTMENT);
        for (String path : ENCHANTMENTS) {
            ResourceLocation location = id(path);
            if (enchantments.contains(location)) {
                continue;
            }
            boolean treasure = path.equals("binding_curse") || path.equals("vanishing_curse")
                    || path.equals("mending") || path.equals("frost_walker") || path.equals("soul_speed")
                    || path.equals("swift_sneak") || path.equals("wind_burst");
            int maxLevel = path.equals("binding_curse") || path.equals("vanishing_curse")
                    || path.equals("mending") || path.equals("aqua_affinity")
                    || path.equals("channeling") || path.equals("infinity")
                    || path.equals("silk_touch") || path.equals("flame") ? 1 : 3;
            context.registries().register(Registries.ENCHANTMENT, location, new Enchantment(
                    new EnchantmentSettings(maxLevel, EnchantmentRarity.UNCOMMON, 1, 30, treasure)));
        }
    }

    static void registerMenus(ModContext context) {
        Registry<Menu> menus = context.registries().registry(Registries.MENU);
        for (String path : MENUS) {
            ResourceLocation location = id(path);
            if (menus.contains(location)) {
                continue;
            }
            int slots = switch (path) {
                case "generic_9x1" -> 9;
                case "generic_9x2" -> 18;
                case "generic_9x3", "generic_3x3", "dispenser", "dropper" -> 27;
                case "generic_9x4" -> 36;
                case "generic_9x5" -> 45;
                case "generic_9x6", "shulker_box" -> 54;
                case "anvil" -> 3;
                case "beacon" -> 1;
                case "enchantment" -> 2;
                case "stonecutter" -> 1;
                case "smithing" -> 4;
                case "grindstone" -> 2;
                case "loom" -> 4;
                case "cartography_table" -> 3;
                case "lectern" -> 1;
                case "merchant" -> 3;
                default -> 27;
            };
            boolean playerInventory = !path.equals("beacon") && !path.equals("stonecutter")
                    && !path.equals("loom") && !path.equals("merchant") && !path.equals("lectern");
            context.registries().register(Registries.MENU, location, new Menu(new MenuSettings(
                    slots, playerInventory, "menu.modvoxel.base." + path.replace('/', '.'))));
        }
    }

    static void registerParticles(ModContext context) {
        Registry<Particle> particles = context.registries().registry(Registries.PARTICLE);
        for (String path : PARTICLES) {
            ResourceLocation location = id(path);
            if (particles.contains(location)) {
                continue;
            }
            context.registries().register(Registries.PARTICLE, location,
                    new Particle(new ParticleSettings(20, 0.1, 0.0, false)));
        }
    }

    static void registerSounds(ModContext context) {
        Registry<SoundEvent> sounds = context.registries().registry(Registries.SOUND_EVENT);
        for (String path : SOUNDS) {
            ResourceLocation location = id(path);
            if (sounds.contains(location)) {
                continue;
            }
            context.registries().register(Registries.SOUND_EVENT, location, new SoundEvent(location, 16.0f));
        }
    }
}
