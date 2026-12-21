package dev.modvoxel.engine.block;

import dev.modvoxel.api.content.BlockEntityType;
import dev.modvoxel.api.content.Item;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.engine.alchemy.BrewingRecipes;
import dev.modvoxel.engine.inventory.Inventory;
import dev.modvoxel.engine.world.World;

import java.util.Objects;

/**
 * 五槽位酿造台方块实体：槽 0 为材料、槽 1..3 为药水瓶、槽 4 为烈焰粉燃料。
 * 酿造进度与总时长保存在 {@code brew_time}/{@code brew_total} 数据键中，随世界格式持久化。
 */
public class BrewingStandBlockEntity extends BlockEntity {

    public static final int SLOT_INGREDIENT = 0;
    public static final int SLOT_POTION_FIRST = 1;
    public static final int SLOT_POTION_LAST = 3;
    public static final int SLOT_FUEL = 4;
    public static final int SLOTS = 5;
    public static final int BREW_TICKS = 400;

    public static final String KEY_BREW_TIME = "brew_time";
    public static final String KEY_BREW_TOTAL = "brew_total";

    public BrewingStandBlockEntity(BlockEntityType type, BlockPos position) {
        super(type, position);
        if (type.settings().inventorySlots() != SLOTS) {
            throw new IllegalArgumentException(
                    "BrewingStandBlockEntity requires exactly " + SLOTS + " inventory slots, got "
                            + type.settings().inventorySlots());
        }
    }

    public int brewTimeRemaining() {
        return getInt(KEY_BREW_TIME, 0);
    }

    public int brewTimeTotal() {
        return getInt(KEY_BREW_TOTAL, 0);
    }

    public boolean isBrewing() {
        return brewTimeRemaining() > 0;
    }

    @Override
    public void tick(World world, long currentTick) {
        Objects.requireNonNull(world, "world");
        Inventory inventory = inventoryOrThrow();
        int time = getInt(KEY_BREW_TIME, 0);
        int total = getInt(KEY_BREW_TOTAL, 0);
        if (time <= 0) {
            if (canStart(world, inventory) && consumeFuel(world, inventory)) {
                time = BREW_TICKS;
                total = BREW_TICKS;
            } else {
                time = 0;
                total = 0;
            }
        }
        if (time > 0) {
            time--;
            if (time <= 0) {
                if (!complete(world, inventory)) {
                    total = 0;
                }
                time = 0;
            }
        }
        putInt(KEY_BREW_TIME, time);
        putInt(KEY_BREW_TOTAL, total);
    }

    private static boolean canStart(World world, Inventory inventory) {
        ItemStack ingredient = inventory.getStack(SLOT_INGREDIENT);
        if (ingredient.isEmpty()) {
            return false;
        }
        for (int slot = SLOT_POTION_FIRST; slot <= SLOT_POTION_LAST; slot++) {
            ItemStack potion = inventory.getStack(slot);
            if (!potion.isEmpty() && BrewingRecipes.canBrew(world, potion, ingredient)) {
                return true;
            }
        }
        return false;
    }

    private static boolean consumeFuel(World world, Inventory inventory) {
        ItemStack fuel = inventory.getStack(SLOT_FUEL);
        if (fuel.isEmpty() || !"blaze_powder".equals(pathOf(world, fuel.item()))) {
            return false;
        }
        inventory.setStack(SLOT_FUEL, fuel.shrink(1));
        return true;
    }

    private static boolean complete(World world, Inventory inventory) {
        ItemStack ingredient = inventory.getStack(SLOT_INGREDIENT);
        if (ingredient.isEmpty()) {
            return false;
        }
        boolean changed = false;
        for (int slot = SLOT_POTION_FIRST; slot <= SLOT_POTION_LAST; slot++) {
            ItemStack potion = inventory.getStack(slot);
            if (potion.isEmpty()) {
                continue;
            }
            var result = BrewingRecipes.brew(world, potion, ingredient);
            if (result.isPresent()) {
                inventory.setStack(slot, result.get());
                changed = true;
            }
        }
        if (changed) {
            inventory.setStack(SLOT_INGREDIENT, ingredient.shrink(1));
        }
        return changed;
    }

    private static String pathOf(World world, Item item) {
        Registry<Item> items = world.registries().registry(Registries.ITEM);
        return items.keyOf(item).map(key -> key.location().path()).orElse("");
    }
}
