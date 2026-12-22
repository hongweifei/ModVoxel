package dev.modvoxel.engine.block;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.CookingMethod;
import dev.modvoxel.api.content.DataComponents;
import dev.modvoxel.api.content.Item;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.engine.alchemy.PotionRuntime;
import dev.modvoxel.engine.alchemy.Potions;
import dev.modvoxel.engine.crafting.RecipeManager;
import dev.modvoxel.engine.crafting.StonecuttingResult;
import dev.modvoxel.engine.inventory.Container;
import dev.modvoxel.engine.inventory.Inventory;

import java.util.List;
import java.util.Map;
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
        if (blockEntity instanceof CauldronBlockEntity cauldron) {
            return handleCauldron(event, cauldron);
        }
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

    private static final Map<String, Integer> DYE_COLORS = Map.ofEntries(
            Map.entry("white_dye", 0xF9FFFE),
            Map.entry("orange_dye", 0xF9801D),
            Map.entry("magenta_dye", 0xC74EBD),
            Map.entry("light_blue_dye", 0x3AB3DA),
            Map.entry("yellow_dye", 0xFED83D),
            Map.entry("lime_dye", 0x80C71F),
            Map.entry("pink_dye", 0xF38BAA),
            Map.entry("gray_dye", 0x474F52),
            Map.entry("light_gray_dye", 0x9D9D97),
            Map.entry("cyan_dye", 0x169C9C),
            Map.entry("purple_dye", 0x8932B8),
            Map.entry("blue_dye", 0x3C44AA),
            Map.entry("brown_dye", 0x835432),
            Map.entry("green_dye", 0x5E7C16),
            Map.entry("red_dye", 0xB02E26),
            Map.entry("black_dye", 0x1D1D21));

    /**
     * 炼药锅交互：桶装/倒空、瓶装/倒回药水、药箭、染料混色与洗去皮革颜色。
     * 只在一个物品堆栈被完整消耗时替换交互槽位，避免复制多件物品。
     */
    private static boolean handleCauldron(BlockUseEvent event, CauldronBlockEntity cauldron) {
        Container container = event.container();
        int slot = event.slot();
        if (container == null || slot < 0) {
            return false;
        }
        ItemStack held = container.getStack(slot);
        if (held.isEmpty()) {
            return false;
        }
        String path = itemPath(event.world(), held.item());
        CauldronBlockEntity.Kind kind = cauldron.kind();
        if (kind == CauldronBlockEntity.Kind.EMPTY || cauldron.level() <= 0) {
            if (path.equals("water_bucket") && held.count() == 1) {
                cauldron.fill(CauldronBlockEntity.Kind.WATER, CauldronBlockEntity.MAX_LEVEL, null, -1);
                container.setStack(slot, itemStack(event.world(), "bucket", 1));
                return true;
            }
            if (path.equals("lava_bucket") && held.count() == 1) {
                cauldron.fill(CauldronBlockEntity.Kind.LAVA, CauldronBlockEntity.MAX_LEVEL, null, -1);
                container.setStack(slot, itemStack(event.world(), "bucket", 1));
                return true;
            }
            if (path.equals("powder_snow_bucket") && held.count() == 1) {
                cauldron.fill(CauldronBlockEntity.Kind.POWDER_SNOW,
                        CauldronBlockEntity.MAX_LEVEL, null, -1);
                container.setStack(slot, itemStack(event.world(), "bucket", 1));
                return true;
            }
            if (path.equals("potion") && held.count() == 1) {
                ResourceLocation potion = PotionRuntime.potionId(held);
                int color = Potions.find(potion).map(definition -> definition.color()).orElse(0x385DC6);
                if (potion.equals(Potions.water())) {
                    cauldron.fill(CauldronBlockEntity.Kind.WATER, 1, null, -1);
                } else {
                    cauldron.fill(CauldronBlockEntity.Kind.POTION, 1, potion, color);
                }
                container.setStack(slot, itemStack(event.world(), "glass_bottle", 1));
                return true;
            }
            return false;
        }
        if (path.equals("bucket") && held.count() == 1) {
            String result = switch (kind) {
                case WATER -> "water_bucket";
                case LAVA -> "lava_bucket";
                case POWDER_SNOW -> "powder_snow_bucket";
                default -> null;
            };
            if (result == null) {
                return false;
            }
            cauldron.clear();
            container.setStack(slot, itemStack(event.world(), result, 1));
            return true;
        }
        if (path.equals("glass_bottle") && held.count() == 1) {
            ItemStack potion;
            if (kind == CauldronBlockEntity.Kind.WATER) {
                potion = itemStack(event.world(), "potion", 1)
                        .withComponent(DataComponents.POTION, Potions.water());
            } else if (kind == CauldronBlockEntity.Kind.POTION) {
                potion = itemStack(event.world(), "potion", 1)
                        .withComponent(DataComponents.POTION, cauldron.potion());
            } else {
                return false;
            }
            cauldron.consumeLevel();
            container.setStack(slot, potion);
            return true;
        }
        if (path.equals("potion") && held.count() == 1
                && kind == CauldronBlockEntity.Kind.WATER
                && PotionRuntime.potionId(held).equals(Potions.water())) {
            if (cauldron.level() >= CauldronBlockEntity.MAX_LEVEL) {
                return false;
            }
            cauldron.addLevel();
            container.setStack(slot, itemStack(event.world(), "glass_bottle", 1));
            return true;
        }
        if (path.equals("potion") && held.count() == 1
                && kind == CauldronBlockEntity.Kind.POTION
                && PotionRuntime.potionId(held).equals(cauldron.potion())) {
            if (cauldron.level() >= CauldronBlockEntity.MAX_LEVEL) {
                return false;
            }
            cauldron.addLevel();
            container.setStack(slot, itemStack(event.world(), "glass_bottle", 1));
            return true;
        }
        if (path.equals("arrow") && held.count() == 1
                && kind == CauldronBlockEntity.Kind.POTION) {
            ItemStack tipped = itemStack(event.world(), "tipped_arrow", 1)
                    .withComponent(DataComponents.POTION, cauldron.potion());
            cauldron.consumeLevel();
            container.setStack(slot, tipped);
            return true;
        }
        Integer dye = DYE_COLORS.get(path);
        if (dye != null && held.count() == 1 && kind == CauldronBlockEntity.Kind.WATER) {
            int mixed = blendColor(cauldron.color(), dye);
            cauldron.fill(CauldronBlockEntity.Kind.WATER, cauldron.level(), null, mixed);
            container.setStack(slot, ItemStack.EMPTY);
            return true;
        }
        if (path.startsWith("leather_") && held.count() == 1
                && kind == CauldronBlockEntity.Kind.WATER
                && held.hasComponent(DataComponents.DYED_COLOR)) {
            container.setStack(slot, held.withoutComponent(DataComponents.DYED_COLOR));
            cauldron.consumeLevel();
            return true;
        }
        return false;
    }

    private static int blendColor(int base, int dye) {
        int red = (((base >> 16) & 0xFF) + ((dye >> 16) & 0xFF)) / 2;
        int green = (((base >> 8) & 0xFF) + ((dye >> 8) & 0xFF)) / 2;
        int blue = ((base & 0xFF) + (dye & 0xFF)) / 2;
        return (red << 16) | (green << 8) | blue;
    }

    private static String itemPath(dev.modvoxel.engine.world.World world, Item item) {
        Registry<Item> items = world.registries().registry(Registries.ITEM);
        return items.keyOf(item).map(key -> key.location().path()).orElse("");
    }

    private static ItemStack itemStack(dev.modvoxel.engine.world.World world, String path, int count) {
        Registry<Item> items = world.registries().registry(Registries.ITEM);
        Item item = items.locations().stream()
                .filter(location -> location.path().equals(path))
                .sorted()
                .findFirst()
                .flatMap(items::get)
                .orElse(null);
        return item == null ? ItemStack.EMPTY : ItemStack.of(item, count);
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

    // 站交互继续 ... 保留炼药锅辅助函数后的既有逻辑。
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
