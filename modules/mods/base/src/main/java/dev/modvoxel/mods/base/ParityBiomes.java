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

/** 生物群系平价生物群系的注册和气候/地表分类。 */
final class ParityBiomes {

    private ParityBiomes() {
    }

    static void registerBiomes(ModContext context) {
        Registry<Biome> biomes = context.registries().registry(Registries.BIOME);
        Registry<Block> blocks = context.registries().registry(Registries.BLOCK);
        for (String path : BIOMES) {
            ResourceLocation location = id(path);
            if (biomes.contains(location)) {
                continue;
            }
            String surface = biomeSurface(path);
            String subsurface = biomeSubsurface(path);
            if (!surface.equals("grass_block") && !blocks.contains(id(surface))) {
                surface = "grass_block";
            }
            if (!blocks.contains(id(subsurface))) {
                subsurface = "dirt";
            }
            BiomeSettings.Builder builder = BiomeSettings.builder()
                    .surfaceBlock(id(surface))
                    .subsurfaceBlock(id(subsurface))
                    .surfaceDepth(biomeDepth(path))
                    .temperature(biomeTemperature(path))
                    .humidity(biomeHumidity(path))
                    .grassColor(biomeGrassColor(path))
                    .fogColor(biomeFogColor(path));
            if (biomeHasTrees(path)) {
                builder.trees(id("oak_log"),
                        id("oak_leaves"), 0.02);
            }
            context.registries().register(Registries.BIOME, location, new Biome(builder.build()));
        }
    }

    private static String biomeSurface(String path) {
        if (path.equals("soul_sand_valley")) {
            return "soul_sand";
        }
        if (path.contains("nether") || path.contains("crimson") || path.contains("warped")
                || path.equals("basalt_deltas")) {
            return "netherrack";
        }
        if (path.contains("end") || path.equals("the_void")) {
            return path.equals("the_void") ? "obsidian" : "end_stone";
        }
        if (path.contains("ocean") || path.contains("beach") || path.contains("river")
                || path.contains("shore")) {
            return "sand";
        }
        if (path.contains("badlands") || path.equals("desert")) {
            return "sand";
        }
        if (path.equals("deep_dark")) {
            return "deepslate";
        }
        if (path.contains("frozen") || path.contains("ice") || path.contains("snow")
                || path.contains("grove") || path.contains("peaks")) {
            return "stone";
        }
        if (path.contains("mushroom")) {
            return "dirt";
        }
        return "grass_block";
    }

    private static String biomeSubsurface(String path) {
        String surface = biomeSurface(path);
        if (surface.equals("sand")) {
            return "sand";
        }
        if (surface.equals("netherrack") || surface.equals("end_stone") || surface.equals("obsidian")) {
            return "stone";
        }
        if (surface.equals("deepslate")) {
            return "deepslate";
        }
        if (surface.equals("stone")) {
            return "stone";
        }
        if (surface.equals("dirt")) {
            return "dirt";
        }
        return "dirt";
    }

    private static int biomeDepth(String path) {
        return path.contains("ocean") || path.contains("deep") ? 4 : 3;
    }

    private static double biomeTemperature(String path) {
        if (path.contains("nether") || path.contains("crimson") || path.contains("warped")
                || path.equals("basalt_deltas") || path.equals("soul_sand_valley")
                || path.equals("sulfur_caves")) {
            return 2.0;
        }
        if (path.contains("frozen") || path.contains("ice") || path.contains("snow")
                || path.contains("grove") || path.contains("peaks")) {
            return -0.5;
        }
        if (path.contains("ocean") || path.contains("river") || path.equals("the_end")
                || path.contains("end_")) {
            return 0.5;
        }
        if (path.contains("badlands") || path.equals("desert")) {
            return 1.6;
        }
        return 0.7;
    }

    private static double biomeHumidity(String path) {
        if (path.contains("desert") || path.contains("badlands") || path.contains("savanna")
                || path.contains("nether") || path.contains("end") || path.equals("the_void")) {
            return 0.15;
        }
        if (path.contains("swamp") || path.contains("jungle") || path.contains("ocean")
                || path.contains("river")) {
            return 0.85;
        }
        return 0.5;
    }

    private static int biomeGrassColor(String path) {
        if (path.contains("badlands")) {
            return 0xB07A4A;
        }
        if (path.contains("desert") || path.contains("savanna")) {
            return 0xA7A85A;
        }
        if (path.contains("nether") || path.contains("crimson") || path.contains("warped")
                || path.contains("end") || path.equals("the_void")) {
            return 0x8A7A6A;
        }
        if (path.contains("frozen") || path.contains("ice") || path.contains("snow")
                || path.contains("peaks")) {
            return 0x8FA89A;
        }
        return 0x7FB85A;
    }

    private static int biomeFogColor(String path) {
        if (path.contains("nether") || path.contains("crimson") || path.contains("warped")
                || path.contains("soul_sand")) {
            return 0x4A1818;
        }
        if (path.contains("end") || path.equals("the_void")) {
            return 0x100A18;
        }
        if (path.contains("frozen") || path.contains("ice") || path.contains("snow")) {
            return 0xC8DCE8;
        }
        if (path.contains("ocean") || path.contains("river")) {
            return 0x8AB8D8;
        }
        return 0xC0D8F0;
    }

    private static boolean biomeHasTrees(String path) {
        return !path.contains("nether") && !path.contains("crimson") && !path.contains("warped")
                && !path.contains("end") && !path.equals("the_void") && !path.contains("ocean")
                && !path.contains("river") && !path.contains("badlands") && !path.contains("desert")
                && !path.contains("peaks") && !path.contains("beach") && !path.contains("shore")
                && (path.contains("forest") || path.contains("taiga") || path.contains("jungle")
                || path.contains("savanna") || path.contains("swamp") || path.contains("bamboo")
                || path.contains("cherry") || path.contains("grove") || path.contains("meadow")
                || path.contains("plains") || path.contains("wooded") || path.contains("windswept")
                || path.contains("dappled") || path.contains("old_growth") || path.contains("sunflower"));
    }
}
