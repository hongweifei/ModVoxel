package dev.modvoxel.client.player;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.EquipmentSlot;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.event.Subscription;
import dev.modvoxel.api.gameplay.DamageKind;
import dev.modvoxel.api.gameplay.DamageSource;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.client.TestWorld;
import dev.modvoxel.engine.combat.Combat;
import dev.modvoxel.engine.entity.EntityDamageEvent;
import dev.modvoxel.engine.inventory.Inventory;
import dev.modvoxel.engine.survival.Consumables;
import dev.modvoxel.engine.world.World;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlayerBodySurvivalTest {

    private static final float DT = 1.0f / 60.0f;

    private static void simulate(PlayerBody body, int frames) {
        for (int index = 0; index < frames; index++) {
            body.update(DT, PlayerBody.MoveInput.NONE);
        }
    }

    @Test
    void fallDamageHonorsDistanceProtectionEventsAndCreative() {
        TestWorld fixture = TestWorld.create();
        World world = fixture.newWorld();
        fixture.fillFloor(world, 0, 20, 20);

        PlayerBody falling = new PlayerBody(world, new Vec3(2.5, 10.0, 2.5));
        simulate(falling, 180);
        assertTrue(falling.isOnGround());
        assertEquals(1.0, falling.feetPosition().y(), 1.0e-3);
        assertEquals(14.0, falling.health(), 1.0e-6, "9 block fall deals 6 damage points");

        Subscription cancel = fixture.events.subscribe(EntityDamageEvent.class, event -> {
            if (event.source().kind() == DamageKind.FALL) {
                event.cancel();
            }
        });
        PlayerBody canceled = new PlayerBody(world, new Vec3(4.5, 10.0, 4.5));
        simulate(canceled, 180);
        assertEquals(20.0, canceled.health(), 1.0e-6, "canceled fall damage must not reduce health");
        cancel.unsubscribe();

        PlayerBody flying = new PlayerBody(world, new Vec3(6.5, 10.0, 6.5));
        flying.setFlying(true);
        simulate(flying, 60);
        assertEquals(20.0, flying.health(), 1.0e-6, "flying is exempt from fall damage");

        PlayerBody creative = new PlayerBody(world, new Vec3(8.5, 10.0, 8.5));
        creative.setCreative(true);
        simulate(creative, 180);
        assertEquals(20.0, creative.health(), 1.0e-6, "creative mode is exempt from fall damage");

        World liquidWorld = fixture.newWorld();
        fixture.fillFloor(liquidWorld, 0, 20, 20);
        for (int y = 1; y <= 9; y++) {
            liquidWorld.setBlockState(10, y, 10, fixture.water.defaultState());
        }
        PlayerBody swimmer = new PlayerBody(liquidWorld, new Vec3(10.5, 10.0, 10.5));
        simulate(swimmer, 180);
        assertEquals(20.0, swimmer.health(), 1.0e-6, "liquid resets accumulated fall distance");
    }

    @Test
    void consumableUsePredictsProgressCancelsAndAppliesVitals() {
        TestWorld fixture = TestWorld.create();
        World world = fixture.newWorld();
        fixture.fillFloor(world, 0, 10, 10);
        PlayerBody body = new PlayerBody(world, new Vec3(2.5, 1.0, 2.5));
        Inventory inventory = new Inventory(1);
        inventory.setStack(0, ItemStack.of(fixture.foodItem, 2));
        body.entity().setFoodLevel(10);
        body.entity().setSaturation(0.0f);

        assertTrue(body.startUsingItem(inventory, 0));
        assertTrue(body.isUsingItem());
        assertEquals(0, body.useTicks());
        assertEquals(4, body.useRequiredTicks());
        simulate(body, 6);
        assertTrue(body.isUsingItem());
        assertTrue(body.useProgress() > 0.0f && body.useProgress() < 1.0f);
        simulate(body, 12);
        assertFalse(body.isUsingItem());
        assertEquals(Consumables.ConsumeStatus.CONSUMED, body.lastItemUseStatus());
        assertEquals(1, inventory.getStack(0).count());
        assertEquals(14, body.foodLevel());
        assertEquals(2.4f, body.saturation(), 1.0e-6f);

        body.entity().setFoodLevel(10);
        body.entity().setSaturation(0.0f);
        inventory.setStack(0, ItemStack.of(fixture.foodItem, 2));
        assertTrue(body.startUsingItem(inventory, 0));
        simulate(body, 3);
        body.stopUsingItem();
        assertFalse(body.isUsingItem());
        assertEquals(Consumables.ConsumeStatus.CANCELLED, body.lastItemUseStatus());
        assertEquals(2, inventory.getStack(0).count());
        assertEquals(10, body.foodLevel());

        assertTrue(body.startUsingItem(inventory, 0));
        simulate(body, 3);
        inventory.setStack(0, ItemStack.EMPTY);
        simulate(body, 3);
        assertFalse(body.isUsingItem());
        assertEquals(Consumables.ConsumeStatus.CANCELLED, body.lastItemUseStatus());

        body.entity().setFoodLevel(20);
        inventory.setStack(0, ItemStack.of(fixture.foodItem, 1));
        assertFalse(body.startUsingItem(inventory, 0), "full food cannot begin use");
    }

    @Test
    void localDeathDropsClearInventoryAndEquipment() {
        TestWorld fixture = TestWorld.create();
        World world = fixture.newWorld();
        fixture.fillFloor(world, 0, 10, 10);
        PlayerBody body = new PlayerBody(world, new Vec3(2.5, 1.0, 2.5));
        Inventory inventory = new Inventory(2);
        var item = fixture.registries.registry(Registries.ITEM)
                .getOrThrow(ResourceLocation.of("test", "item_stone"));
        inventory.setStack(0, ItemStack.of(item, 3));
        body.set(EquipmentSlot.MAIN_HAND, ItemStack.of(item, 1));
        Combat.damage(world, body.entity(), DamageSource.of(DamageKind.GENERIC), 100.0);
        int frames = 0;
        while (body.respawnCount() == 0 && frames < 100) {
            body.update(DT, PlayerBody.MoveInput.NONE);
            frames++;
        }
        assertEquals(1, body.respawnCount());
        Vec3 deathPosition = body.lastDeathPosition().orElseThrow();
        int dropped = PlayerDeathDrops.dropInventoryAndEquipment(world, deathPosition, inventory, body);
        assertEquals(2, dropped);
        assertTrue(inventory.isEmpty());
        assertTrue(body.get(EquipmentSlot.MAIN_HAND).isEmpty());
        assertTrue(world.entityCount() >= 1, "stacks may merge into one item entity");
    }

    @Test
    void bedRespawnPointIsUsedOnDeathAndInvalidPointsFallBackToSpawn() {
        TestWorld fixture = TestWorld.create();
        World world = fixture.newWorld();
        fixture.fillFloor(world, 0, 20, 20);
        PlayerBody body = new PlayerBody(world, new Vec3(2.5, 1.0, 2.5));
        Vec3 bedPoint = new Vec3(6.5, 1.5625, 6.5);
        body.setRespawnPoint(bedPoint);
        assertTrue(body.respawnPoint().isPresent());
        Combat.damage(world, body.entity(), DamageSource.of(DamageKind.GENERIC), 100.0);
        assertTrue(body.entity().isDead());
        int frames = 0;
        while (body.respawnCount() == 0 && frames < 100) {
            body.update(DT, PlayerBody.MoveInput.NONE);
            frames++;
        }
        assertEquals(1, body.respawnCount());
        assertEquals(20.0, body.health(), 0.0);
        assertEquals(6.5, body.feetPosition().x(), 1.0e-6);
        assertEquals(1.5625, body.feetPosition().y(), 1.0e-6);
        assertEquals(6.5, body.feetPosition().z(), 1.0e-6);

        body.setRespawnPoint(new Vec3(2.5, 0.0, 2.5));
        Combat.damage(world, body.entity(), DamageSource.of(DamageKind.GENERIC), 100.0);
        frames = 0;
        while (body.respawnCount() == 1 && frames < 100) {
            body.update(DT, PlayerBody.MoveInput.NONE);
            frames++;
        }
        assertEquals(2, body.respawnCount());
        assertTrue(body.respawnPoint().isEmpty(), "invalid obstructed respawn point is cleared");
        assertEquals(PlayerBody.findSpawnFeet(world), body.feetPosition());
    }
}
