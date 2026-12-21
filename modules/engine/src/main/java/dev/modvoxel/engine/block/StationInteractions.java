package dev.modvoxel.engine.block;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.CookingMethod;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.engine.crafting.RecipeManager;
import dev.modvoxel.engine.crafting.StonecuttingResult;
import dev.modvoxel.engine.inventory.Container;
import dev.modvoxel.engine.inventory.Inventory;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * {@code BlockActions.useBlock} 使用的确定性站点交互助手。
 *
 * <p>当没有事件监听器取消 {@link BlockUseEvent} 时，{@link #dispatch(BlockUseEvent)} 尝试与引擎站交互：</p>
 * <ul>
 * <li><strong>宝箱</strong>：将持有的堆栈插入宝箱中；空手将第一个非空箱子放入交互的槽位中。</li>
 * <li><strong>Furnace</strong>：空手拿走输出栈；燃料物品移动到燃料槽位中；可熔炼的物品移动到输入槽位中。</li>
 * </ul>
 */
public final class StationInteractions {

    private StationInteractions() {
    }

    /**
     * 尝试与已发布的事件进行引擎站交互。
     *
     * @return true 处理交互时（调用者应将使用视为已处理）
     */
    public static boolean dispatch(BlockUseEvent event) {
        Objects.requireNonNull(event, "event");
        if (event.isCanceled()) {
            return true;
        }
        BlockEntity blockEntity = event.world().getBlockEntity(event.position()).orElse(null);
        if (blockEntity instanceof ChestBlockEntity chest) {
            return handleChest(event, chest);
        }
        if (blockEntity instanceof FurnaceBlockEntity furnace) {
            return handleFurnace(event, furnace);
        }
        if (blockEntity != null && blockEntity.hasInventory()) {
            return handleGenericContainer(event, blockEntity.inventoryOrThrow());
        }
        return false;
    }

    private static boolean handleGenericContainer(BlockUseEvent event, Inventory inventory) {
        Container container = event.container();
        int slot = event.slot();
        if (container == null || slot < 0) {
            return false;
        }
        ItemStack held = container.getStack(slot);
        if (held.isEmpty()) {
            for (int inventorySlot = 0; inventorySlot < inventory.size(); inventorySlot++) {
                ItemStack candidate = inventory.getStack(inventorySlot);
                if (!candidate.isEmpty()) {
                    inventory.setStack(inventorySlot, ItemStack.EMPTY);
                    container.setStack(slot, candidate);
                    return true;
                }
            }
            return false;
        }
        ItemStack remainder = insertIntoContainer(inventory, held);
        if (remainder.count() == held.count()) {
            return false;
        }
        container.setStack(slot, remainder);
        return true;
    }

    private static boolean handleChest(BlockUseEvent event, ChestBlockEntity chest) {
        Container container = event.container();
        int slot = event.slot();
        if (container == null || slot < 0) {
            return false;
        }
        Inventory chestInventory = chest.inventoryOrThrow();
        ItemStack held = container.getStack(slot);
        if (held.isEmpty()) {
            for (int chestSlot = 0; chestSlot < chestInventory.size(); chestSlot++) {
                ItemStack candidate = chestInventory.getStack(chestSlot);
                if (!candidate.isEmpty()) {
                    chestInventory.setStack(chestSlot, ItemStack.EMPTY);
                    container.setStack(slot, candidate);
                    return true;
                }
            }
            return false;
        }
        ItemStack remainder = insertIntoContainer(chestInventory, held);
        if (remainder.count() == held.count()) {
            return false;
        }
        container.setStack(slot, remainder);
        return true;
    }

    private static boolean handleFurnace(BlockUseEvent event, FurnaceBlockEntity furnace) {
        Container container = event.container();
        int slot = event.slot();
        if (container == null || slot < 0) {
            return false;
        }
        Inventory inventory = furnace.inventoryOrThrow();
        ItemStack held = container.getStack(slot);
        if (held.isEmpty()) {
            ItemStack output = inventory.getStack(FurnaceBlockEntity.SLOT_OUTPUT);
            if (output.isEmpty()) {
                return false;
            }
            inventory.setStack(FurnaceBlockEntity.SLOT_OUTPUT, ItemStack.EMPTY);
            container.setStack(slot, output);
            return true;
        }
        if (held.item().settings().fuelTicks() > 0) {
            ItemStack remainder = insertIntoSlot(inventory, FurnaceBlockEntity.SLOT_FUEL, held);
            if (remainder.count() != held.count()) {
                container.setStack(slot, remainder);
                return true;
            }
        }
        if (event.world().recipes().findCooking(held, CookingMethod.SMELTING).isPresent()
                || inventory.getStack(FurnaceBlockEntity.SLOT_INPUT).isEmpty()) {
            ItemStack remainder = insertIntoSlot(inventory, FurnaceBlockEntity.SLOT_INPUT, held);
            if (remainder.count() != held.count()) {
                container.setStack(slot, remainder);
                return true;
            }
        }
        return false;
    }

    /** 返回输入堆栈的确定性切石选项。 */
    public static List<StonecuttingResult> stonecuttingOptions(RecipeManager recipes, ItemStack input) {
        Objects.requireNonNull(recipes, "recipes");
        Objects.requireNonNull(input, "input");
        return recipes.findStonecutting(input);
    }

    /** 当配方匹配时，将一个输入堆栈切入选定的切石结果堆栈。 */
    public static Optional<ItemStack> stonecut(
            RecipeManager recipes, ItemStack input, ResourceLocation resultItem) {
        Objects.requireNonNull(recipes, "recipes");
        Objects.requireNonNull(input, "input");
        Objects.requireNonNull(resultItem, "resultItem");
        return recipes.findStonecutting(input, resultItem).map(StonecuttingResult::result);
    }

    /** 将尽可能多的 {@code stack} 插入到 {@code target} 中，按顺序扫描槽位。 */
    public static ItemStack insertIntoContainer(Container target, ItemStack stack) {
        Objects.requireNonNull(target, "target");
        Objects.requireNonNull(stack, "stack");
        ItemStack remainder = stack;
        for (int slot = 0; slot < target.size() && !remainder.isEmpty(); slot++) {
            remainder = insertIntoSlot(target, slot, remainder);
        }
        return remainder;
    }

    /**
     * 将尽可能多的 {@code stack} 插入到一个槽位中，合并兼容的堆栈或填充空的槽位。
     */
    public static ItemStack insertIntoSlot(Container target, int slot, ItemStack stack) {
        Objects.requireNonNull(target, "target");
        Objects.requireNonNull(stack, "stack");
        ItemStack existing = target.getStack(slot);
        if (existing.isEmpty()) {
            int moved = Math.min(stack.maxStackSize(), stack.count());
            target.setStack(slot, stack.withCount(moved));
            return stack.shrink(moved);
        }
        if (!existing.canStackWith(stack)) {
            return stack;
        }
        int space = existing.maxStackSize() - existing.count();
        if (space <= 0) {
            return stack;
        }
        int moved = Math.min(space, stack.count());
        target.setStack(slot, existing.grow(moved));
        return stack.shrink(moved);
    }
}
