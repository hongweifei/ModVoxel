package dev.modvoxel.engine;

import dev.modvoxel.api.content.EquipmentSlot;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.event.Subscription;
import dev.modvoxel.api.gameplay.DamageKind;
import dev.modvoxel.api.gameplay.DamageSource;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.engine.combat.Combat;
import dev.modvoxel.engine.entity.ArmorDamageEvent;
import dev.modvoxel.engine.entity.DamageResult;
import dev.modvoxel.engine.entity.Entity;
import dev.modvoxel.engine.entity.Equipment;
import dev.modvoxel.engine.entity.EquipmentChangeEvent;
import dev.modvoxel.engine.inventory.Inventory;
import dev.modvoxel.engine.survival.Consumables;
import dev.modvoxel.engine.survival.Survival;
import dev.modvoxel.engine.world.World;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SurvivalEquipmentTest {

    private static void advanceTo(World world, long targetTick) {
        long current = world.currentTick();
        while (current < targetTick) {
            world.tick(++current);
        }
    }

    @Test
    void equipmentRulesArmorMitigationDurabilityAndBreakingStayStrict() {
        equipmentRulesHonorDeclaredSlotsTagsLimitsAndEvents();
        armorMitigatesDamageTakesDurabilityAndBreaks();
    }

    @Test
    void consumablesExhaustionRegenerationStarvationAndAirSupplyStayDeterministic() {
        consumablesProgressOverConfiguredTicksAndFailExplicitly();
        survivalExhaustionDecayRegenerationStarvationAndAirSupply();
    }

    void equipmentRulesHonorDeclaredSlotsTagsLimitsAndEvents() {
        GameplayFixture fixture = new GameplayFixture();
        World world = fixture.newWorld(1L);
        Entity entity = new Entity(1, fixture.walker, new Vec3(0.0, 50.0, 0.0));
        assertTrue(world.addEntity(entity));

        assertTrue(Equipment.equip(world, entity, EquipmentSlot.HEAD, ItemStack.of(fixture.helmet, 1)));
        assertSame(fixture.helmet, entity.equipment(EquipmentSlot.HEAD).item());
        assertFalse(Equipment.equip(world, entity, EquipmentSlot.CHEST, ItemStack.of(fixture.helmet, 1)));
        assertFalse(Equipment.equip(world, entity, EquipmentSlot.HEAD, ItemStack.of(fixture.plainItem, 1)));
        assertTrue(Equipment.equip(world, entity, EquipmentSlot.HEAD, ItemStack.of(fixture.taggedArmor, 1)),
                "slot tag admits tagged items");
        assertTrue(entity.equipment(EquipmentSlot.HEAD).item() == fixture.taggedArmor);
        assertTrue(Equipment.equip(world, entity, EquipmentSlot.MAIN_HAND, ItemStack.of(fixture.plainItem, 12)));
        assertTrue(Equipment.equip(world, entity, EquipmentSlot.OFF_HAND, ItemStack.of(fixture.plainItem, 1)));
        assertFalse(Equipment.canEquip(world, EquipmentSlot.MAIN_HAND, ItemStack.of(fixture.bigItem, 65)));
        assertTrue(Equipment.canEquip(world, EquipmentSlot.MAIN_HAND, ItemStack.of(fixture.bigItem, 64)));
        assertTrue(Equipment.canEquip(world, EquipmentSlot.HEAD, ItemStack.EMPTY),
                "empty stack always unequips");

        Subscription cancel = fixture.events.subscribe(EquipmentChangeEvent.class, event -> event.cancel());
        assertFalse(Equipment.equip(world, entity, EquipmentSlot.CHEST, ItemStack.of(fixture.chestplate, 1)));
        assertTrue(entity.equipment(EquipmentSlot.CHEST).isEmpty());
        assertSame(ItemStack.EMPTY, Equipment.unequip(world, entity, EquipmentSlot.HEAD));
        assertFalse(entity.equipment(EquipmentSlot.HEAD).isEmpty());
        cancel.unsubscribe();

        assertTrue(Equipment.equip(world, entity, EquipmentSlot.CHEST, ItemStack.of(fixture.chestplate, 1)));
        assertSame(fixture.chestplate, entity.equipment(EquipmentSlot.CHEST).item());
        ItemStack removed = Equipment.unequip(world, entity, EquipmentSlot.CHEST);
        assertSame(fixture.chestplate, removed.item());
        assertSame(ItemStack.EMPTY, Equipment.unequip(world, entity, EquipmentSlot.CHEST));
    }

    void armorMitigatesDamageTakesDurabilityAndBreaks() {
        GameplayFixture fixture = new GameplayFixture();
        World world = fixture.newWorld(2L);
        Entity entity = new Entity(1, fixture.walker, new Vec3(0.0, 50.0, 0.0));
        entity.setFoodLevel(10);
        world.addEntity(entity);
        assertTrue(Equipment.equip(world, entity, EquipmentSlot.HEAD, ItemStack.of(fixture.helmet, 1)));
        assertTrue(Equipment.equip(world, entity, EquipmentSlot.CHEST, ItemStack.of(fixture.chestplate, 1)));

        DamageResult result = Combat.damage(
                world, entity, DamageSource.of(DamageKind.GENERIC), 10.0, new Vec3(0.2, 0.0, 0.0));
        double expectedMitigated = 10.0 * (1.0 - (8.0 - 10.0 / 2.5) / 25.0);
        assertEquals(expectedMitigated, result.appliedDamage(), 1.0e-9);
        assertEquals(20.0 - expectedMitigated, entity.health(), 1.0e-9);
        assertEquals(2, entity.equipment(EquipmentSlot.HEAD).damage());
        assertEquals(2, entity.equipment(EquipmentSlot.CHEST).damage());
        assertEquals(0.2, entity.velocity().x(), 1.0e-9);

        // 护甲旁路造成全部伤害且耐久度不变。
        entity.setInvulnerabilityTicks(0);
        DamageResult bypass = Combat.damage(
                world,
                entity,
                DamageSource.of(DamageKind.GENERIC, true),
                3.0);
        assertEquals(3.0, bypass.appliedDamage(), 1.0e-9);
        assertEquals(2, entity.equipment(EquipmentSlot.HEAD).damage());
        assertEquals(2, entity.equipment(EquipmentSlot.CHEST).damage());

        // ArmorDamageEvent 可以取消所选件的耐久度。
        List<EquipmentSlot> armorEvents = new ArrayList<>();
        Subscription cancelHead = fixture.events.subscribe(ArmorDamageEvent.class, event -> {
            armorEvents.add(event.slot());
            if (event.slot() == EquipmentSlot.HEAD) {
                event.cancel();
            }
        });
        entity.setInvulnerabilityTicks(0);
        Combat.damage(world, entity, DamageSource.of(DamageKind.GENERIC), 4.0);
        assertEquals(List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST), armorEvents);
        assertEquals(2, entity.equipment(EquipmentSlot.HEAD).damage(), "canceled piece keeps durability");
        assertEquals(3, entity.equipment(EquipmentSlot.CHEST).damage());
        cancelHead.unsubscribe();

        // 重复击打会破坏头部件并将其从槽位上取下。
        Entity brittle = new Entity(2, fixture.walker, new Vec3(0.0, 50.0, 0.0));
        brittle.setFoodLevel(10);
        world.addEntity(brittle);
        assertTrue(Equipment.equip(world, brittle, EquipmentSlot.HEAD, ItemStack.of(fixture.helmet, 1)));
        for (int hit = 0; hit < 3; hit++) {
            brittle.setHealth(20.0);
            brittle.setInvulnerabilityTicks(0);
            Combat.damage(world, brittle, DamageSource.of(DamageKind.GENERIC), 8.0);
        }
        assertTrue(brittle.equipment(EquipmentSlot.HEAD).isEmpty(),
                "durability beyond maxDamage breaks and removes the armor piece");
    }

    void consumablesProgressOverConfiguredTicksAndFailExplicitly() {
        GameplayFixture fixture = new GameplayFixture();
        World world = fixture.newWorld(3L);
        Entity entity = new Entity(1, fixture.walker, new Vec3(0.0, 50.0, 0.0));
        world.addEntity(entity);
        Inventory inventory = new Inventory(2);
        inventory.setStack(0, ItemStack.of(fixture.foodItem, 2));

        assertThrows(IllegalArgumentException.class,
                () -> Consumables.begin(world, entity, ItemStack.EMPTY));
        assertThrows(IllegalArgumentException.class,
                () -> Consumables.begin(world, entity, ItemStack.of(fixture.stoneItem, 1)));
        entity.setFoodLevel(20);
        assertThrows(IllegalStateException.class,
                () -> Consumables.begin(world, entity, ItemStack.of(fixture.foodItem, 1)));
        entity.setFoodLevel(10);
        entity.setSaturation(0.0f);

        Consumables.ConsumableUse use = Consumables.begin(world, entity, inventory.getStack(0));
        assertEquals(5, use.requiredTicks());
        for (int tick = 0; tick < 4; tick++) {
            assertEquals(Consumables.ConsumeStatus.IN_PROGRESS, use.tick(inventory, 0));
        }
        assertEquals(4, use.ticksUsed());
        assertEquals(1, use.remainingTicks());
        assertEquals(Consumables.ConsumeStatus.CONSUMED, use.tick(inventory, 0));
        assertEquals(1, inventory.getStack(0).count());
        assertEquals(14, entity.foodLevel());
        assertEquals(2.4f, entity.saturation(), 1.0e-6f);
        assertEquals(Consumables.ConsumeStatus.CANCELLED, use.tick(inventory, 0),
                "finished sessions are not reusable");

        // 使用过程中槽位发生变化时取消。
        entity.setFoodLevel(10);
        Consumables.ConsumableUse interrupted = Consumables.begin(world, entity, inventory.getStack(0));
        assertEquals(Consumables.ConsumeStatus.IN_PROGRESS, interrupted.tick(inventory, 0));
        inventory.setStack(0, ItemStack.of(fixture.stoneItem, 1));
        assertEquals(Consumables.ConsumeStatus.CANCELLED, interrupted.tick(inventory, 0));
        assertEquals(1, inventory.getStack(0).count());

        // 在最后的刻以 FULL 结束之前就已经吃饱了，并且不消耗任何东西。
        inventory.setStack(1, ItemStack.of(fixture.foodItem, 1));
        entity.setFoodLevel(19);
        Consumables.ConsumableUse filling = Consumables.begin(world, entity, inventory.getStack(1));
        for (int tick = 0; tick < 4; tick++) {
            assertEquals(Consumables.ConsumeStatus.IN_PROGRESS, filling.tick(inventory, 1));
        }
        entity.setFoodLevel(20);
        assertEquals(Consumables.ConsumeStatus.FULL, filling.tick(inventory, 1));
        assertEquals(1, inventory.getStack(1).count());
    }

    void survivalExhaustionDecayRegenerationStarvationAndAirSupply() {
        GameplayFixture fixture = new GameplayFixture();
        World world = fixture.newWorld(4L);
        Entity entity = new Entity(1, fixture.walker, new Vec3(0.0, 50.0, 0.0));
        world.addEntity(entity);

        entity.setFoodLevel(10);
        entity.setSaturation(2.0f);
        entity.setExhaustion(9.0f);
        world.tick(1);
        assertEquals(1.0f, entity.exhaustion(), 1.0e-6f);
        assertEquals(0.0f, entity.saturation(), 1.0e-6f);
        assertEquals(10, entity.foodLevel());

        entity.setExhaustion(4.5f);
        world.tick(2);
        assertEquals(0.5f, entity.exhaustion(), 1.0e-6f);
        assertEquals(9, entity.foodLevel(), "exhaustion drains food once saturation is empty");

        Entity healthy = new Entity(2, fixture.walker, new Vec3(2.0, 50.0, 2.0));
        healthy.setFoodLevel(18);
        healthy.setSaturation(0.0f);
        healthy.setHealth(10.0);
        world.addEntity(healthy);
        advanceTo(world, 80);
        assertEquals(11.0, healthy.health(), 1.0e-9, "food >= 18 regenerates 1 health at tick 80");
        assertEquals(Survival.REGEN_EXHAUSTION, healthy.exhaustion(), 1.0e-6f);

        Entity starving = new Entity(3, fixture.walker, new Vec3(4.0, 50.0, 4.0));
        starving.setFoodLevel(0);
        starving.setSaturation(0.0f);
        world.addEntity(starving);
        advanceTo(world, 160);
        assertEquals(19.0, starving.health(), 1.0e-9, "food level zero takes starvation damage every 80 ticks");
        assertTrue(starving.invulnerabilityTicks() > 0);

        // 水浸会排出空气，零空气时会被淹死；留下水会补充空气。
        Entity swimmer = new Entity(4, fixture.walker, new Vec3(6.5, 50.0, 6.5));
        world.addEntity(swimmer);
        world.setBlockState(6, 51, 6, fixture.water.defaultState());
        swimmer.setAirSupply(0);
        advanceTo(world, 180);
        assertEquals(18.0, swimmer.health(), 1.0e-9, "zero air deals 2 drowning damage every 20 ticks");
        assertEquals(0, swimmer.airSupply());
        world.setBlockState(6, 51, 6, world.emptyState());
        world.tick(181);
        assertEquals(Survival.AIR_REFILL_PER_TICK, swimmer.airSupply());
    }
}
