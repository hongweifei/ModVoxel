package dev.modvoxel.mods.base;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Biome;
import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.BlockEntityType;
import dev.modvoxel.api.content.CookingMethod;
import dev.modvoxel.api.content.Enchantment;
import dev.modvoxel.api.content.EntityCategory;
import dev.modvoxel.api.content.EntityType;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.content.Menu;
import dev.modvoxel.api.content.MobEffect;
import dev.modvoxel.api.content.Particle;
import dev.modvoxel.api.content.SoundEvent;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.engine.crafting.CookingResult;
import dev.modvoxel.engine.entity.Entity;
import dev.modvoxel.mods.kit.ContentIds;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ParityContentTest {

    private static ResourceLocation base(String path) {
        return ResourceLocation.of(BaseMod.NAMESPACE, path);
    }

    @Test
    void parityContentCoversOfficialRegistriesSettingsAndMobGoals() {
        registersFullOfficialIdentifierCoverageAcrossRegistries();
        newContentSettingsRecipesBiomesEntitiesAndHooksAreUsable();
        parityHostileAndPassiveMobsReceiveBasicGoals();
    }

    private void registersFullOfficialIdentifierCoverageAcrossRegistries() {
        BaseTestHarness harness = BaseTestHarness.boot();
        assertEquals(1314, harness.registries.registry(Registries.BLOCK).size());
        assertEquals(1691, harness.registries.registry(Registries.ITEM).size());
        assertEquals(1079, harness.recipes.size());
        assertEquals(1214, harness.registries.registry(Registries.LOOT_TABLE).size());
        assertEquals(69, harness.registries.registry(Registries.BIOME).size());
        assertEquals(164, harness.registries.registry(Registries.ENTITY_TYPE).size());
        assertEquals(42, harness.registries.registry(Registries.MOB_EFFECT).size());
        assertEquals(44, harness.registries.registry(Registries.ENCHANTMENT).size());
        assertEquals(27, harness.registries.registry(Registries.MENU).size());
        assertEquals(129, harness.registries.registry(Registries.PARTICLE).size());
        assertEquals(2051, harness.registries.registry(Registries.SOUND_EVENT).size());
        assertEquals(52, harness.registries.registry(Registries.BLOCK_ENTITY_TYPE).size());

        assertTrue(harness.hasBlock("grass_block"));
        assertTrue(harness.hasBlock("short_grass"));
        assertTrue(harness.hasBlock("oak_log"));
        assertTrue(harness.hasBlock("oak_planks"));
        assertTrue(harness.hasBlock("oak_leaves"));
        assertTrue(harness.hasItem("lapis_lazuli"));
        assertTrue(harness.hasItem("beef"));
        assertTrue(harness.hasItem("cooked_beef"));
        for (String path : List.of("deepslate_brick_slab", "deepslate_brick_stairs",
                "deepslate_brick_wall", "deepslate_tile_slab", "deepslate_tile_stairs",
                "deepslate_tile_wall", "polished_blackstone_brick_slab",
                "polished_blackstone_brick_stairs", "polished_blackstone_brick_wall")) {
            assertTrue(harness.hasBlock(path), path);
            assertTrue(harness.hasItem(path), path);
        }
        assertNotNull(ContentIds.locateIn(harness.registries.registry(Registries.RECIPE), "smoke_beef"));
        assertNotNull(ContentIds.locateIn(harness.registries.registry(Registries.RECIPE), "oak_planks"));

        assertTrue(harness.hasBlock("sulfur"));
        assertTrue(harness.hasBlock("cinnabar"));
        assertTrue(harness.hasBlock("quartz_block"));
        assertTrue(harness.hasBlock("end_stone"));
        assertTrue(harness.hasBlock("netherrack"));
        assertTrue(harness.hasBlock("crying_obsidian"));
        assertTrue(harness.hasBlock("chiseled_quartz_block"));
        assertTrue(harness.hasBlock("potted_oak_sapling"));
        assertTrue(harness.hasBlock("candle_cake"));
        assertTrue(harness.hasBlock("sulfur_slab"));
        assertTrue(harness.hasItem("netherite_scrap"));
        assertTrue(harness.hasItem("zombie_spawn_egg"));
        assertTrue(harness.hasItem("music_disc_bounce"));
        assertTrue(harness.hasItem("quartz"));
        assertTrue(harness.registries.registry(Registries.LOOT_TABLE).contains(base("blocks/sulfur")));
        assertTrue(harness.registries.registry(Registries.RECIPE).contains(base("sulfur_slab")));
    }

    private void newContentSettingsRecipesBiomesEntitiesAndHooksAreUsable() {
        BaseTestHarness harness = BaseTestHarness.boot();
        Block sulfur = harness.block("sulfur");
        assertTrue(sulfur.settings().solid());
        Block potted = harness.block("potted_oak_sapling");
        assertFalse(potted.settings().solid());
        assertFalse(potted.settings().fullCube());
        Block beacon = harness.block("beacon");
        assertEquals(15, beacon.settings().lightEmission());
        assertEquals(3, harness.block("candle").settings().lightEmission());
        assertEquals(3, harness.block("candle_cake").settings().lightEmission());

        Biome end = harness.registries.registry(Registries.BIOME)
                .getOrThrow(ContentIds.id(ContentIds.BIOMES, "the_end"));
        assertEquals(ContentIds.id(ContentIds.END_BLOCKS, "end_stone"), end.settings().surfaceBlock());
        Biome nether = harness.registries.registry(Registries.BIOME)
                .getOrThrow(ContentIds.id(ContentIds.BIOMES, "nether_wastes"));
        assertEquals(ContentIds.id(ContentIds.NETHER_STONE, "netherrack"), nether.settings().surfaceBlock());
        Biome caves = harness.registries.registry(Registries.BIOME)
                .getOrThrow(ContentIds.id(ContentIds.BIOMES, "sulfur_caves"));
        assertTrue(caves.settings().temperature() > 1.0);

        EntityType zombie = harness.registries.registry(Registries.ENTITY_TYPE)
                .getOrThrow(base("zombie"));
        assertEquals(EntityCategory.HOSTILE, zombie.settings().category());
        assertTrue(zombie.settings().attackDamage() > 0.0);
        EntityType player = harness.registries.registry(Registries.ENTITY_TYPE)
                .getOrThrow(base("player"));
        assertEquals(EntityCategory.PASSIVE, player.settings().category());

        MobEffect regeneration = harness.registries.registry(Registries.MOB_EFFECT)
                .getOrThrow(base("regeneration"));
        assertTrue(regeneration.settings().beneficial());
        MobEffect wither = harness.registries.registry(Registries.MOB_EFFECT)
                .getOrThrow(base("wither"));
        assertFalse(wither.settings().beneficial());

        Enchantment mending = harness.registries.registry(Registries.ENCHANTMENT)
                .getOrThrow(base("mending"));
        assertTrue(mending.settings().treasureOnly());
        assertEquals(1, mending.settings().maxLevel());

        Menu anvil = harness.registries.registry(Registries.MENU)
                .getOrThrow(ContentIds.id(ContentIds.WORKSTATIONS, "anvil"));
        assertEquals(3, anvil.settings().slots());
        assertTrue(anvil.settings().includesPlayerInventory());

        Particle freezingParticle = harness.registries.registry(Registries.PARTICLE)
                .getOrThrow(ContentIds.id(ContentIds.DEEP_FREEZE, "freezing"));
        assertEquals(20, freezingParticle.settings().maxAge());
        SoundEvent hurt = harness.registries.registry(Registries.SOUND_EVENT)
                .getOrThrow(base("entity.player.hurt"));
        assertEquals(16.0f, hurt.range(), 0.0f);

        Registry<BlockEntityType> blockEntities = harness.registries.registry(Registries.BLOCK_ENTITY_TYPE);
        BlockEntityType hopper = blockEntities.getOrThrow(base("hopper"));
        assertEquals(5, hopper.settings().inventorySlots());
        assertTrue(hopper.settings().ticking());
        BlockEntityType beaconType = blockEntities.getOrThrow(base("beacon"));
        assertEquals(1, beaconType.settings().inventorySlots());

        assertNotNull(harness.registries.registry(Registries.FLUID).getOrThrow(base("water")));

        CookingResult quartzSmelt = harness.recipes.findCooking(
                ItemStack.of(harness.item("nether_quartz_ore"), 1), CookingMethod.SMELTING).orElseThrow();
        assertSame(harness.item("quartz"), quartzSmelt.result().item());
        assertEquals(CookingMethod.SMELTING, quartzSmelt.method());
    }

    private void parityHostileAndPassiveMobsReceiveBasicGoals() {
        BaseTestHarness harness = BaseTestHarness.boot();
        dev.modvoxel.engine.world.World world = harness.newWorld(31337L);
        Block stone = harness.block("stone");
        for (int x = 0; x <= 12; x++) {
            for (int z = 0; z <= 12; z++) {
                world.setBlockState(x, 0, z, stone.defaultState());
            }
        }
        Registry<EntityType> types = harness.registries.registry(Registries.ENTITY_TYPE);
        EntityType zombieType = types.getOrThrow(base("zombie"));
        EntityType pigType = types.getOrThrow(base("pig"));
        Entity zombie = new Entity(world.allocateEntityId(), zombieType, new Vec3(2.5, 1.0, 2.5));
        Entity pig = new Entity(world.allocateEntityId(), pigType, new Vec3(3.5, 1.0, 2.5));
        assertTrue(world.addEntity(zombie));
        assertTrue(world.addEntity(pig));
        assertTrue(zombie.goals().goals().size() >= 2, "hostile parity mob gets target + melee goals");
        assertTrue(!pig.goals().goals().isEmpty(), "passive parity mob gets a wander goal");
        double startHealth = pig.health();
        for (int tick = 1; tick <= 8; tick++) {
            world.tick(world.currentTick() + 1);
        }
        assertTrue(pig.health() < startHealth, "hostile parity mob should attack a nearby target");
        EntityType cowType = types.getOrThrow(base("cow"));
        Entity cow = new Entity(world.allocateEntityId(), cowType, new Vec3(9.5, 1.0, 9.5));
        assertTrue(world.addEntity(cow));
        double startX = cow.position().x();
        double startZ = cow.position().z();
        for (int tick = 1; tick <= 20; tick++) {
            world.tick(world.currentTick() + 1);
        }
        assertTrue(cow.position().x() != startX || cow.position().z() != startZ,
                "passive parity mob should wander");
    }
}
