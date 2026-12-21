package dev.modvoxel.mods.base;

import static dev.modvoxel.mods.base.ParityContent.id;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Enchantment;
import dev.modvoxel.api.content.Menu;
import dev.modvoxel.api.content.MenuSettings;
import dev.modvoxel.api.content.MobEffect;
import dev.modvoxel.api.content.Particle;
import dev.modvoxel.api.content.SoundEvent;
import dev.modvoxel.api.mod.ModContext;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.Registry;

/** 状态效果、附魔、菜单、粒子和声音事件注册，属性来自奇偶校验资源表。 */
final class ParityEffects {

    private ParityEffects() {
    }

    static void registerEffects(ModContext context, ParityTables tables) {
        Registry<MobEffect> effects = context.registries().registry(Registries.MOB_EFFECT);
        for (ParityTables.EffectRow row : tables.effects()) {
            ResourceLocation location = id(row.path());
            if (effects.contains(location)) {
                continue;
            }
            context.registries().register(Registries.MOB_EFFECT, location,
                    new MobEffect(row.settings(), BaseEffectBehaviors.forPath(row.path())));
        }
    }

    static void registerEnchantments(ModContext context, ParityTables tables) {
        Registry<Enchantment> enchantments = context.registries().registry(Registries.ENCHANTMENT);
        for (ParityTables.EnchantmentRow row : tables.enchantments()) {
            ResourceLocation location = id(row.path());
            if (enchantments.contains(location)) {
                continue;
            }
            context.registries().register(Registries.ENCHANTMENT, location,
                    new Enchantment(row.settings()));
        }
    }

    static void registerMenus(ModContext context, ParityTables tables) {
        Registry<Menu> menus = context.registries().registry(Registries.MENU);
        for (ParityTables.MenuRow row : tables.menus()) {
            String path = row.path();
            ResourceLocation location = id(path);
            if (menus.contains(location)) {
                continue;
            }
            context.registries().register(Registries.MENU, location, new Menu(new MenuSettings(
                    row.slots(), row.includesPlayerInventory(), "menu.modvoxel.base." + path.replace('/', '.'))));
        }
    }

    static void registerParticles(ModContext context, ParityTables tables) {
        Registry<Particle> particles = context.registries().registry(Registries.PARTICLE);
        for (ParityTables.ParticleRow row : tables.particles()) {
            ResourceLocation location = id(row.path());
            if (particles.contains(location)) {
                continue;
            }
            context.registries().register(Registries.PARTICLE, location, new Particle(row.settings()));
        }
    }

    static void registerSounds(ModContext context, ParityTables tables) {
        Registry<SoundEvent> sounds = context.registries().registry(Registries.SOUND_EVENT);
        for (ParityTables.SoundRow row : tables.sounds()) {
            ResourceLocation location = id(row.path());
            if (sounds.contains(location)) {
                continue;
            }
            context.registries().register(Registries.SOUND_EVENT, location,
                    new SoundEvent(location, row.range()));
        }
    }
}
