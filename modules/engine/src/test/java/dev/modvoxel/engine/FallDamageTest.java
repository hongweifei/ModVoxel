package dev.modvoxel.engine;

import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.event.Subscription;
import dev.modvoxel.api.gameplay.DamageKind;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.engine.combat.Combat;
import dev.modvoxel.engine.entity.Entity;
import dev.modvoxel.engine.entity.EntityDamageEvent;
import dev.modvoxel.engine.survival.Consumables;
import dev.modvoxel.engine.survival.FallDamage;
import dev.modvoxel.engine.world.World;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FallDamageTest {

    @Test
    void formulaTrackerAndProtectionAreDeterministic() {
        assertEquals(0.0, FallDamage.damageFor(0.0), 0.0);
        assertEquals(0.0, FallDamage.damageFor(3.0), 0.0);
        assertEquals(1.0, FallDamage.damageFor(3.01), 0.0);
        assertEquals(1.0, FallDamage.damageFor(4.0), 0.0);
        assertEquals(2.0, FallDamage.damageFor(4.01), 0.0);
        assertEquals(7.0, FallDamage.damageFor(10.0), 0.0);
        assertThrows(IllegalArgumentException.class, () -> FallDamage.damageFor(-0.1));
        assertThrows(IllegalArgumentException.class, () -> FallDamage.damageFor(Double.NaN));

        FallDamage.Tracker tracker = new FallDamage.Tracker(10.0);
        assertEquals(0.0, tracker.observe(9.0, false, false), 0.0);
        assertEquals(0.0, tracker.observe(11.0, false, false), 0.0);
        assertEquals(8.0, tracker.observe(3.0, true, false), 0.0);
        assertEquals(0.0, tracker.observe(3.0, true, false), 0.0);
        assertFalse(tracker.airborne());

        tracker.observe(20.0, false, false);
        tracker.observe(15.0, false, true);
        assertEquals(0.0, tracker.observe(5.0, true, false), 0.0,
                "protection such as liquid or ladder resets accumulated fall distance");

        tracker.observe(30.0, false, false);
        assertEquals(20.0, tracker.observe(10.0, true, false), 0.0);
    }

    @Test
    void fallDamageUsesCombatEventsInvulnerabilityAndCanKill() {
        TestContent content = TestContent.create();
        World world = content.newWorld(34L);
        Entity entity = new Entity(1, content.walker, new Vec3(2.5, 20.0, 2.5));
        world.addEntity(entity);

        Subscription cancel = content.events.subscribe(EntityDamageEvent.class, event -> {
            assertTrue(event.source().kind() == DamageKind.FALL);
            event.cancel();
        });
        assertFalse(FallDamage.apply(world, entity, 8.0).damaged());
        assertEquals(20.0, entity.health(), 0.0);
        cancel.unsubscribe();

        assertTrue(FallDamage.apply(world, entity, 8.0).damaged());
        assertEquals(15.0, entity.health(), 1.0e-9);
        assertEquals(Combat.INVULNERABILITY_TICKS, entity.invulnerabilityTicks());
        assertFalse(FallDamage.apply(world, entity, 8.0).damaged(),
                "fall damage respects the shared invulnerability window");
        assertEquals(15.0, entity.health(), 1.0e-9);

        entity.setInvulnerabilityTicks(0);
        assertTrue(FallDamage.apply(world, entity, 20.0).killed());
        assertTrue(entity.isDead());
        assertTrue(world.entity(1).isEmpty());
    }

    @Test
    void entityFreeConsumableUseAdvancesAndAppliesToExplicitVitals() {
        GameplayFixture fixture = new GameplayFixture();
        ItemStack apple = ItemStack.of(fixture.foodItem, 2);
        Consumables.ConsumableUse use = Consumables.begin(apple);
        assertEquals(5, use.requiredTicks());
        var inventory = new dev.modvoxel.engine.inventory.Inventory(1);
        inventory.setStack(0, apple);
        for (int tick = 0; tick < 4; tick++) {
            assertEquals(Consumables.ConsumeStatus.IN_PROGRESS,
                    use.tick(inventory, 0, true, 10));
            assertEquals(tick + 1, use.ticksUsed());
        }
        assertEquals(0.8f, use.progress(), 1.0e-6f);
        assertEquals(Consumables.ConsumeStatus.CONSUMED,
                use.tick(inventory, 0, true, 10));
        assertEquals(1, inventory.getStack(0).count());
        assertEquals(4, use.nutrition());
        assertEquals(2.4f, use.saturation(), 1.0e-6f);
        assertEquals(Consumables.ConsumeStatus.CANCELLED,
                use.tick(inventory, 0, true, 10));

        ItemStack second = ItemStack.of(fixture.foodItem, 1);
        inventory.setStack(0, second);
        Consumables.ConsumableUse cancelled = Consumables.begin(second);
        assertEquals(Consumables.ConsumeStatus.IN_PROGRESS,
                cancelled.tick(inventory, 0, true, 10));
        assertEquals(Consumables.ConsumeStatus.CANCELLED,
                cancelled.tick(inventory, 0, false, 10));
        assertEquals(1, inventory.getStack(0).count());
    }
}
