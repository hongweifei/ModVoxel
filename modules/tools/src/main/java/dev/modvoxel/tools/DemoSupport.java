package dev.modvoxel.tools;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.content.Item;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.engine.crafting.CraftingGrid;
import dev.modvoxel.engine.crafting.CraftingResult;
import dev.modvoxel.engine.inventory.Inventory;
import dev.modvoxel.engine.world.World;

/**
 * 捆绑内容演示的共享标识符和确定性断言。
 */
final class DemoSupport {

    static final String BASE = "modvoxel.base";
    static final String WOOD = "modvoxel.wood";
    static final String STONE = "modvoxel.stone";
    static final String EQUIPMENT = "modvoxel.equipment";

    private DemoSupport() {
    }

    static ResourceLocation id(String namespace, String path) {
        return ResourceLocation.of(namespace, path);
    }

    static BlockPos below(BlockPos position, int distance) {
        return position.offset(0, -distance, 0);
    }

    static void expectRecipe(CraftingResult result, ResourceLocation expected) {
        if (!result.recipeId().equals(expected)) {
            throw new IllegalStateException(
                    "Expected recipe " + expected + " but matched " + result.recipeId());
        }
    }

    static void insertAll(Inventory inventory, ItemStack stack) {
        ItemStack remainder = inventory.insert(stack);
        if (!remainder.isEmpty()) {
            throw new IllegalStateException("Demo inventory could not hold " + remainder);
        }
    }

    static void placeFromInventory(
            Inventory inventory, CraftingGrid grid, int row, int column, Item item, int amount) {
        int found = inventory.findSlot(ItemStack.of(item, 1));
        if (found < 0) {
            throw new IllegalStateException("Demo inventory is missing required crafting item");
        }
        ItemStack taken = inventory.split(found, amount);
        grid.set(row, column, taken);
    }

    static int totalCount(Inventory inventory, Item item) {
        int total = 0;
        for (int slot = 0; slot < inventory.size(); slot++) {
            ItemStack stack = inventory.getStack(slot);
            if (!stack.isEmpty() && stack.item() == item) {
                total += stack.count();
            }
        }
        return total;
    }

    static void requireBlock(World world, BlockPos position, Block expected) {
        BlockState state = world.getBlockState(position);
        if (state.block() != expected) {
            throw new IllegalStateException(
                    "Expected block at " + position + " to be restored as expected type, but found " + state.block());
        }
    }
}
