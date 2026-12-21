package dev.modvoxel.mods.deepfreeze;

import dev.modvoxel.mods.base.BaseTestHarness;
import dev.modvoxel.mods.biomes.ClimateBiomeSource;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.content.EntityType;
import dev.modvoxel.api.content.Item;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.engine.action.BlockActions;
import dev.modvoxel.engine.entity.Entity;
import dev.modvoxel.engine.entity.EntityPhysics;
import dev.modvoxel.engine.inventory.Inventory;
import dev.modvoxel.engine.world.ChunkColumn;
import dev.modvoxel.engine.world.World;
import dev.modvoxel.mods.deepfreeze.DeepFreezeContent;
import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FrozenFeaturesTest {

    @Test
    void frozenWorldFeaturesGenerateGrowAndCascadeDeterministically() {
        iceCavesAreDeterministicContainAllFeaturesAndVaryWithSeed();
        icicleGrowsToFiveSegmentsThenCascadesWhenSupportRemoved();
    }

    @Test
    void iceCrystalAndBrittleIceRespectSupportAndEntityRules() {
        iceCrystalRequiresSolidSupport();
        brittleIceCracksUnderEntitiesButNotTaggedEntities();
    }

    private void iceCavesAreDeterministicContainAllFeaturesAndVaryWithSeed() {
        BaseTestHarness harness = BaseTestHarness.boot();
        DeepFreezeContent content = new DeepFreezeContent();
        World first = harness.newWorld(777L);
        World second = harness.newWorld(777L);
        World other = harness.newWorld(778L);
        World reordered = harness.newWorld(777L);

        int chosenX = Integer.MIN_VALUE;
        int chosenZ = Integer.MIN_VALUE;
        for (int chunkX = -8; chunkX <= 8 && chosenX == Integer.MIN_VALUE; chunkX++) {
            for (int chunkZ = -8; chunkZ <= 8 && chosenX == Integer.MIN_VALUE; chunkZ++) {
                if (isColdPeaks(first, chunkX, chunkZ)) {
                    chosenX = chunkX;
                    chosenZ = chunkZ;
                }
            }
        }
        assertTrue(chosenX != Integer.MIN_VALUE, "seed must contain a cold_peaks chunk");

        ChunkColumn a = first.getOrCreateChunk(chosenX, chosenZ);
        ChunkColumn b = second.getOrCreateChunk(chosenX, chosenZ);
        ChunkColumn c = other.getOrCreateChunk(chosenX, chosenZ);
        reordered.getOrCreateChunk(chosenX + 1, chosenZ);
        reordered.getOrCreateChunk(chosenX - 1, chosenZ);
        ChunkColumn d = reordered.getOrCreateChunk(chosenX, chosenZ);

        Block packedIce = harness.get(Registries.BLOCK, content.packedIce);
        Block calcite = harness.get(Registries.BLOCK, content.calcite);
        Block iceCrystal = harness.get(Registries.BLOCK, content.iceCrystal);
        Block icicle = harness.get(Registries.BLOCK, content.icicle);
        Block brittleIce = harness.get(Registries.BLOCK, content.brittleIce);
        Block glacialOre = harness.get(Registries.BLOCK, content.glacialOre);

        int packedIceCount = 0;
        int calciteCount = 0;
        int crystalCount = 0;
        int icicleCount = 0;
        int brittleCount = 0;
        int oreCount = 0;
        boolean differsBySeed = false;
        Set<DeepFreezeContent.IciclePart> icicleParts = EnumSet.noneOf(DeepFreezeContent.IciclePart.class);
        for (int localX = 0; localX < 16; localX++) {
            for (int localY = 0; localY < a.height(); localY++) {
                for (int localZ = 0; localZ < 16; localZ++) {
                    BlockState expected = a.getBlock(localX, localY, localZ);
                    assertEquals(expected, b.getBlock(localX, localY, localZ), "same seed mismatch");
                    assertEquals(expected, d.getBlock(localX, localY, localZ), "chunk order mismatch");
                    if (!expected.equals(c.getBlock(localX, localY, localZ))) {
                        differsBySeed = true;
                    }
                    Block block = expected.block();
                    if (block == packedIce) {
                        packedIceCount++;
                    } else if (block == calcite) {
                        calciteCount++;
                    } else if (block == iceCrystal) {
                        crystalCount++;
                    } else if (block == icicle) {
                        icicleCount++;
                        icicleParts.add((DeepFreezeContent.IciclePart) expected.values().get("part"));
                    } else if (block == brittleIce) {
                        brittleCount++;
                    } else if (block == glacialOre) {
                        oreCount++;
                    }
                }
            }
        }
        assertTrue(packedIceCount > 0, "ice cave shell must contain packed ice");
        assertTrue(calciteCount > 0, "ice cave shell must contain calcite");
        assertTrue(crystalCount > 0, "ice cave floor must contain an ice crystal");
        assertTrue(icicleCount >= 3, "ice cave must contain an icicle chain");
        assertTrue(brittleCount >= 3, "ice cave must contain a brittle ice crevasse");
        assertTrue(oreCount > 0, "ice cave must contain a glacial ore pocket");
        assertEquals(Set.of(DeepFreezeContent.IciclePart.BASE,
                DeepFreezeContent.IciclePart.MIDDLE, DeepFreezeContent.IciclePart.TIP), icicleParts);
        assertTrue(differsBySeed, "different seeds should produce different chunks");
    }

    private static boolean isColdPeaks(World world, int chunkX, int chunkZ) {
        for (int localX : new int[] {6, 9}) {
            for (int localZ : new int[] {6, 9}) {
                ResourceLocation biomeId = world.registries().registry(Registries.BIOME)
                        .keyOfOrThrow(world.biomeAt(chunkX * 16 + localX, chunkZ * 16 + localZ)).location();
                if (!biomeId.equals(ClimateBiomeSource.COLD_PEAKS)) {
                    return false;
                }
            }
        }
        return true;
    }

    private void icicleGrowsToFiveSegmentsThenCascadesWhenSupportRemoved() {
        BaseTestHarness harness = BaseTestHarness.boot();
        DeepFreezeContent content = new DeepFreezeContent();
        World world = harness.newWorld(51L);
        Block stone = harness.registries.registry(Registries.BLOCK).getOrThrow(harness.id("stone"));
        world.setBlockState(5, 105, 5, stone.defaultState());

        Item icicleItem = harness.item("icicle");
        Inventory inventory = new Inventory(2);
        inventory.setStack(0, ItemStack.of(icicleItem, 1));
        BlockPos basePosition = new BlockPos(5, 104, 5);
        assertTrue(BlockActions.tryPlace(world, harness.events, inventory, 0, basePosition));

        for (long target : new long[] {10, 20, 30, 40}) {
            BaseTestHarness.advanceTo(world, target);
            BlockState base = world.getBlockState(basePosition);
            assertEquals(DeepFreezeContent.IciclePart.BASE, base.values().get("part"));
        }
        BaseTestHarness.advanceTo(world, 50);
        Block icicleBlock = harness.get(Registries.BLOCK, content.icicle);
        assertEquals(DeepFreezeContent.IciclePart.BASE, world.getBlockState(5, 104, 5).values().get("part"));
        assertEquals(DeepFreezeContent.IciclePart.MIDDLE, world.getBlockState(5, 103, 5).values().get("part"));
        assertEquals(DeepFreezeContent.IciclePart.MIDDLE, world.getBlockState(5, 102, 5).values().get("part"));
        assertEquals(DeepFreezeContent.IciclePart.MIDDLE, world.getBlockState(5, 101, 5).values().get("part"));
        assertEquals(DeepFreezeContent.IciclePart.TIP, world.getBlockState(5, 100, 5).values().get("part"));
        assertNotEquals(icicleBlock, world.getBlockState(5, 99, 5).block(), "growth stops at five segments");

        world.setBlockState(5, 105, 5, world.emptyState());
        for (int y = 100; y <= 104; y++) {
            assertEquals(world.emptyState(), world.getBlockState(5, y, 5), "unsupported icicle at y=" + y);
        }

        // 不支持的放置将被拒绝，而不消耗物品。
        BlockPos unsupported = new BlockPos(7, 104, 7);
        inventory.setStack(0, ItemStack.of(icicleItem, 1));
        assertFalse(BlockActions.tryPlace(world, harness.events, inventory, 0, unsupported));
        assertEquals(1, inventory.getStack(0).count());
    }

    private void iceCrystalRequiresSolidSupport() {
        BaseTestHarness harness = BaseTestHarness.boot();
        DeepFreezeContent content = new DeepFreezeContent();
        World world = harness.newWorld(52L);
        Block stone = harness.registries.registry(Registries.BLOCK).getOrThrow(harness.id("stone"));
        Item crystalItem = harness.item("ice_crystal");
        Inventory inventory = new Inventory(1);
        inventory.setStack(0, ItemStack.of(crystalItem, 1));

        assertFalse(BlockActions.tryPlace(world, harness.events, inventory, 0, new BlockPos(3, 100, 3)));
        world.setBlockState(3, 99, 3, stone.defaultState());
        assertTrue(BlockActions.tryPlace(world, harness.events, inventory, 0, new BlockPos(3, 100, 3)));
        assertEquals(content.iceCrystal.location(), harness.registries.registry(Registries.BLOCK)
                .keyOfOrThrow(world.getBlockState(3, 100, 3).block()).location());
        world.setBlockState(3, 99, 3, world.emptyState());
        assertEquals(world.emptyState(), world.getBlockState(3, 100, 3));
    }

    private void brittleIceCracksUnderEntitiesButNotTaggedEntities() {
        BaseTestHarness harness = BaseTestHarness.boot();
        DeepFreezeContent content = new DeepFreezeContent();
        World world = harness.newWorld(53L);
        Block brittleIce = harness.get(Registries.BLOCK, content.brittleIce);
        EntityType frostbiteType = harness.get(Registries.ENTITY_TYPE, content.frostbite);
        EntityType cubeType = harness.registries.registry(Registries.ENTITY_TYPE).getOrThrow(harness.id("drift_cube"));
        BlockPos blockPosition = new BlockPos(4, 100, 4);
        world.setBlockState(blockPosition, brittleIce.defaultState());

        Entity frostbite = new Entity(1, frostbiteType, new Vec3(4.5, 102.0, 4.5));
        assertTrue(world.addEntity(frostbite));
        EntityPhysics.move(world, frostbite, new Vec3(0.0, -5.0, 0.0));
        assertTrue(frostbite.isOnGround());
        BaseTestHarness.tick(world, 30);
        assertEquals(0, world.getBlockState(blockPosition).values().get("crack"));
        assertEquals(brittleIce, world.getBlockState(blockPosition).block());

        Entity cube = new Entity(2, cubeType, new Vec3(4.5, 102.0, 4.5));
        assertTrue(world.addEntity(cube));
        EntityPhysics.move(world, cube, new Vec3(0.0, -5.0, 0.0));
        assertTrue(cube.isOnGround());
        BaseTestHarness.advanceTo(world, 35);
        assertEquals(1, world.getBlockState(blockPosition).values().get("crack"));
        BaseTestHarness.advanceTo(world, 40);
        assertEquals(2, world.getBlockState(blockPosition).values().get("crack"));
        BaseTestHarness.advanceTo(world, 45);
        assertEquals(3, world.getBlockState(blockPosition).values().get("crack"));
        BaseTestHarness.advanceTo(world, 50);
        assertEquals(world.emptyState(), world.getBlockState(blockPosition));
    }
}
