package dev.modvoxel.engine;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Biome;
import dev.modvoxel.api.content.BiomeSettings;
import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.BlockSettings;
import dev.modvoxel.api.content.DataComponents;
import dev.modvoxel.api.content.Dimension;
import dev.modvoxel.api.content.DimensionSettings;
import dev.modvoxel.api.content.Enchantment;
import dev.modvoxel.api.content.EnchantmentRarity;
import dev.modvoxel.api.content.EnchantmentSettings;
import dev.modvoxel.api.content.EntityCategory;
import dev.modvoxel.api.content.EntitySettings;
import dev.modvoxel.api.content.EntityType;
import dev.modvoxel.api.content.EquipmentSlot;
import dev.modvoxel.api.content.Item;
import dev.modvoxel.api.content.ItemSettings;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.content.MobEffect;
import dev.modvoxel.api.content.MobEffectSettings;
import dev.modvoxel.api.content.ToolClass;
import dev.modvoxel.api.content.ToolSpec;
import dev.modvoxel.api.event.SimpleEventBus;
import dev.modvoxel.api.gameplay.DamageKind;
import dev.modvoxel.api.gameplay.DamageSource;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.api.registry.GameRegistry;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.engine.alchemy.BrewingRecipes;
import dev.modvoxel.engine.alchemy.PotionRuntime;
import dev.modvoxel.engine.alchemy.Potions;
import dev.modvoxel.engine.combat.Combat;
import dev.modvoxel.engine.enchant.EnchantmentOffer;
import dev.modvoxel.engine.enchant.EnchantmentRuntime;
import dev.modvoxel.engine.entity.Entity;
import dev.modvoxel.engine.experience.Experience;
import dev.modvoxel.engine.experience.ExperienceOrbEntity;
import dev.modvoxel.engine.experience.ExperienceOrbs;
import dev.modvoxel.engine.world.World;
import dev.modvoxel.engine.world.WorldSettings;
import dev.modvoxel.engine.worldgen.DefaultWorldPipeline;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProgressionRuntimeTest {

    private static final String NS = "test";

    private static ResourceLocation id(String path) {
        return ResourceLocation.of(NS, path);
    }

    private static final class Fixture {
        final GameRegistry registries = new GameRegistry();
        final SimpleEventBus events = new SimpleEventBus();
        final World world;
        final Item potion;
        final Item splash;
        final Item lingering;
        final Item arrow;
        final Item tippedArrow;
        final Item sword;
        final Item pickaxe;
        final EntityType walker;
        final EntityType orbType;

        Fixture() {
            ResourceLocation airId = id("air");
            ResourceLocation groundId = id("ground");
            registries.register(Registries.BLOCK, airId, new Block(BlockSettings.builder()
                    .solid(false).fullCube(false).opaque(false).replaceable(true).breakable(false).build()));
            registries.register(Registries.BLOCK, groundId, new Block(BlockSettings.builder()
                    .hardness(1.5f).experience(4).build()));
            potion = item("potion", ItemSettings.builder().maxStackSize(1).build());
            splash = item("splash_potion", ItemSettings.builder().maxStackSize(1).build());
            lingering = item("lingering_potion", ItemSettings.builder().maxStackSize(1).build());
            arrow = item("arrow", ItemSettings.builder().build());
            tippedArrow = item("tipped_arrow", ItemSettings.builder().maxStackSize(1).build());
            item("nether_wart", ItemSettings.builder().build());
            item("sugar", ItemSettings.builder().build());
            item("redstone", ItemSettings.builder().build());
            item("glowstone_dust", ItemSettings.builder().build());
            item("gunpowder", ItemSettings.builder().build());
            item("dragon_breath", ItemSettings.builder().build());
            item("blaze_powder", ItemSettings.builder().build());
            item("book", ItemSettings.builder().build());
            item("enchanted_book", ItemSettings.builder().build());
            sword = item("diamond_sword", ItemSettings.builder().maxStackSize(1).maxDamage(100)
                    .tool(new ToolSpec(ToolClass.SWORD, 6.0f)).build());
            pickaxe = item("diamond_pickaxe", ItemSettings.builder().maxStackSize(1).maxDamage(100)
                    .tool(new ToolSpec(ToolClass.PICKAXE, 8.0f)).build());
            item("armor", ItemSettings.builder().maxStackSize(1).maxDamage(100)
                    .equipmentSlot(EquipmentSlot.CHEST).armorPoints(4).build());
            registerEffect("speed");
            registerEffect("poison");
            registerEffect("regeneration");
            registerEffect("resistance");
            registerEffect("fire_resistance");
            registerEnchantment("sharpness", 3);
            registerEnchantment("smite", 3);
            registerEnchantment("protection", 3);
            registerEnchantment("efficiency", 3);
            registerEnchantment("unbreaking", 3);
            registerEnchantment("mending", 1);
            registerEnchantment("fire_aspect", 2);
            registerEnchantment("knockback", 2);
            registerEnchantment("looting", 3);
            registerEnchantment("silk_touch", 1);
            registerEnchantment("fortune", 3);
            registerEnchantment("power", 3);
            registerEnchantment("punch", 2);
            registerEnchantment("flame", 1);
            registerEnchantment("infinity", 1);
            registerEnchantment("thorns", 2);
            walker = new EntityType(new EntitySettings(20.0, 0.6, 1.8, 0.1, EntityCategory.MISC));
            orbType = new EntityType(new EntitySettings(1.0, 0.25, 0.25, 0.0, EntityCategory.MISC));
            registries.register(Registries.ENTITY_TYPE, id("walker"), walker);
            registries.register(Registries.ENTITY_TYPE, id("experience_orb"), orbType);
            registries.register(Registries.BIOME, id("meadow"), new Biome(BiomeSettings.builder()
                    .surfaceBlock(groundId).subsurfaceBlock(groundId).surfaceDepth(1).build()));
            registries.register(Registries.DIMENSION, id("world"), new Dimension(DimensionSettings.builder()
                    .emptyBlock(airId).baseBlock(groundId).defaultBiome(id("meadow"))
                    .minY(-64).height(128).seaLevel(0).build()));
            registries.freeze();
            world = new World(new WorldSettings(id("world"), 7L), registries, events,
                    new DefaultWorldPipeline(events));
        }

        private Item item(String path, ItemSettings settings) {
            Item item = new Item(settings);
            registries.register(Registries.ITEM, id(path), item);
            return item;
        }

        private void registerEffect(String path) {
            registries.register(Registries.MOB_EFFECT, ResourceLocation.of("modvoxel.base", path),
                    new MobEffect(new MobEffectSettings(0xFFFFFF, 255, true)));
        }

        private void registerEnchantment(String path, int maxLevel) {
            registries.register(Registries.ENCHANTMENT, id(path),
                    new Enchantment(new EnchantmentSettings(
                            maxLevel, EnchantmentRarity.UNCOMMON, 1, 30, false)));
        }
    }

    @Test
    void experienceCurveBoundariesAndSpendingAreConsistent() {
        assertEquals(0L, Experience.totalForLevel(0));
        assertEquals(7L, Experience.totalForLevel(1));
        assertEquals(352L, Experience.totalForLevel(16));
        assertEquals(394L, Experience.totalForLevel(17));
        assertEquals(1507L, Experience.totalForLevel(31));
        assertEquals(1628L, Experience.totalForLevel(32));
        assertEquals(16, Experience.levelForTotal(352));
        assertEquals(42, Experience.nextLevelCostForTotal(352));
        assertEquals(10, Experience.progressForTotal(362));
        assertEquals(0, Experience.progressForTotal(Experience.MAX_TOTAL));
        assertTrue(Experience.canSpendLevels(362, 2));
        assertEquals(Experience.totalForLevel(14), Experience.spendLevels(362, 2));
        assertFalse(Experience.canSpendLevels(362, 20));
        assertThrows(IllegalArgumentException.class, () -> Experience.totalForLevel(-1));
    }

    @Test
    void brewingConversionsAndPotionAreaEffectsWork() {
        assertEquals(48, Potions.registered().size());
        Fixture fixture = new Fixture();
        ItemStack water = ItemStack.of(fixture.potion, 1)
                .withComponent(DataComponents.POTION, Potions.water());
        ItemStack awkward = BrewingRecipes.brew(fixture.world, water,
                ItemStack.of(fixture.registries.registry(Registries.ITEM).getOrThrow(id("nether_wart")), 1))
                .orElseThrow();
        assertEquals(Potions.awkward(), awkward.getComponent(DataComponents.POTION).orElseThrow());
        ItemStack sugar = ItemStack.of(
                fixture.registries.registry(Registries.ITEM).getOrThrow(id("sugar")), 1);
        ItemStack swiftness = BrewingRecipes.brew(fixture.world, awkward, sugar).orElseThrow();
        assertEquals(ResourceLocation.of("modvoxel.base", "swiftness"),
                swiftness.getComponent(DataComponents.POTION).orElseThrow());
        ItemStack redstone = ItemStack.of(
                fixture.registries.registry(Registries.ITEM).getOrThrow(id("redstone")), 1);
        assertEquals(ResourceLocation.of("modvoxel.base", "long_swiftness"),
                BrewingRecipes.brew(fixture.world, swiftness, redstone).orElseThrow()
                        .getComponent(DataComponents.POTION).orElseThrow());
        ItemStack glowstone = ItemStack.of(
                fixture.registries.registry(Registries.ITEM).getOrThrow(id("glowstone_dust")), 1);
        assertEquals(ResourceLocation.of("modvoxel.base", "strong_swiftness"),
                BrewingRecipes.brew(fixture.world, swiftness, glowstone).orElseThrow()
                        .getComponent(DataComponents.POTION).orElseThrow());
        ItemStack gunpowder = ItemStack.of(
                fixture.registries.registry(Registries.ITEM).getOrThrow(id("gunpowder")), 1);
        ItemStack splashPotion = BrewingRecipes.brew(fixture.world, swiftness, gunpowder).orElseThrow();
        assertEquals(fixture.splash, splashPotion.item());
        ItemStack dragonBreath = ItemStack.of(
                fixture.registries.registry(Registries.ITEM).getOrThrow(id("dragon_breath")), 1);
        ItemStack lingeringPotion = BrewingRecipes.brew(fixture.world, splashPotion, dragonBreath).orElseThrow();
        assertEquals(fixture.lingering, lingeringPotion.item());
        assertEquals(fixture.tippedArrow,
                BrewingRecipes.brew(fixture.world, lingeringPotion, ItemStack.of(fixture.arrow, 1))
                        .orElseThrow().item());

        Entity target = fixture.world.spawnEntity(fixture.walker, new Vec3(0.0, 65.0, 0.0)).orElseThrow();
        PotionRuntime.apply(fixture.world, target, swiftness, 1.0, 0);
        MobEffect speedEffect = fixture.world.registries().registry(Registries.MOB_EFFECT)
                .getOrThrow(ResourceLocation.of("modvoxel.base", "speed"));
        assertTrue(target.effect(speedEffect).isPresent());
        assertEquals(1, PotionRuntime.applyArea(fixture.world, target.position(), 4.0,
                swiftness, 0.75, 0, -1));
    }

    @Test
    void experienceOrbsSpawnMergeAttractAndCollect() {
        Fixture fixture = new Fixture();
        Vec3 position = new Vec3(0.0, 65.0, 0.0);
        ExperienceOrbEntity first = ExperienceOrbs.spawn(fixture.world, position, 4).orElseThrow();
        assertEquals(4, first.amount());
        ExperienceOrbEntity merged = ExperienceOrbs.spawn(fixture.world, position, 3).orElseThrow();
        assertTrue(first == merged);
        assertEquals(7, first.amount());
        assertFalse(ExperienceOrbs.attract(fixture.world, first,
                position.add(10.0, 0.0, 0.0), ExperienceOrbs.MAGNET_RADIUS));
        assertTrue(ExperienceOrbs.attract(fixture.world, first,
                first.position().add(0.5, 0.0, 0.0), ExperienceOrbs.MAGNET_RADIUS));
        assertEquals(7, ExperienceOrbs.collect(fixture.world, first));
        assertTrue(fixture.world.entities().isEmpty());
    }

    @Test
    void enchantingOffersApplyConflictsAnvilDurabilityAndCombatEffects() {
        Fixture fixture = new Fixture();
        ItemStack sword = ItemStack.of(fixture.sword, 1);
        List<EnchantmentOffer> offers = EnchantmentRuntime.offers(fixture.world, sword, 30);
        assertFalse(offers.isEmpty());
        assertTrue(offers.size() <= 3);
        assertEquals(offers, EnchantmentRuntime.offers(fixture.world, sword, 30));
        assertTrue(offers.stream().allMatch(offer -> offer.cost() >= 1 && offer.level() >= 1));

        ItemStack sharp = EnchantmentRuntime.withEnchantment(
                fixture.world, sword, id("sharpness"), 2);
        assertEquals(2, EnchantmentRuntime.level(fixture.world, sharp, "sharpness"));
        assertThrows(IllegalArgumentException.class, () -> EnchantmentRuntime.applyEnchantment(
                fixture.world, sharp, id("smite"), 1));
        ItemStack combined = EnchantmentRuntime.anvilMerge(fixture.world, sharp,
                EnchantmentRuntime.withEnchantment(fixture.world, sword, id("sharpness"), 2)).result();
        assertEquals(3, EnchantmentRuntime.level(fixture.world, combined, "sharpness"));

        Entity attacker = fixture.world.spawnEntity(fixture.walker, new Vec3(0, 65, 0)).orElseThrow();
        Entity target = fixture.world.spawnEntity(fixture.walker, new Vec3(1, 65, 0)).orElseThrow();
        attacker.setEquipment(EquipmentSlot.MAIN_HAND,
                EnchantmentRuntime.withEnchantment(fixture.world, sword, id("sharpness"), 3));
        assertEquals(2.0, EnchantmentRuntime.weaponBonus(
                fixture.world, attacker.equipment(EquipmentSlot.MAIN_HAND), target,
                DamageSource.fromEntity(DamageKind.MELEE, attacker.id())), 1.0e-9);
        target.setEquipment(EquipmentSlot.CHEST, EnchantmentRuntime.withEnchantment(
                fixture.world, ItemStack.of(fixture.registries.registry(Registries.ITEM).getOrThrow(id("armor")), 1),
                id("protection"), 3));
        double healthBefore = target.health();
        Combat.damage(fixture.world, target,
                DamageSource.fromEntity(DamageKind.MELEE, attacker.id()), 10.0);
        double expected = healthBefore - ((10.0 + 2.0) * (1.0 - 0.8 / 25.0) * 0.88);
        assertEquals(expected, target.health(), 0.001);

        ItemStack efficiency = EnchantmentRuntime.withEnchantment(
                fixture.world, ItemStack.of(fixture.pickaxe, 1), id("efficiency"), 2);
        assertEquals(5.0f, EnchantmentRuntime.miningSpeedMultiplier(fixture.world, efficiency));
        ItemStack mending = EnchantmentRuntime.withEnchantment(
                fixture.world, ItemStack.of(fixture.pickaxe, 1).withDamage(4), id("mending"), 1);
        var repaired = EnchantmentRuntime.mend(mending, 5);
        assertEquals(4, repaired.experienceUsed());
        assertEquals(2, repaired.stack().damage());
        ItemStack unbreaking = EnchantmentRuntime.withEnchantment(
                fixture.world, ItemStack.of(fixture.pickaxe, 1), id("unbreaking"), 2);
        assertTrue(EnchantmentRuntime.durabilitySaved(unbreaking, 1));
        assertFalse(EnchantmentRuntime.durabilitySaved(unbreaking, 0));
    }
}
