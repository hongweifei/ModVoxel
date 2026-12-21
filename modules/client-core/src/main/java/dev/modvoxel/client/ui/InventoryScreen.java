package dev.modvoxel.client.ui;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.EquipmentSlot;
import dev.modvoxel.api.content.Ingredient;
import dev.modvoxel.api.content.Item;
import dev.modvoxel.api.content.ItemIngredient;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.content.Recipe;
import dev.modvoxel.api.content.ShapedRecipe;
import dev.modvoxel.api.content.ShapelessRecipe;
import dev.modvoxel.api.content.TagIngredient;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.api.registry.RegistryAccess;
import dev.modvoxel.api.registry.RegistryKey;
import dev.modvoxel.client.ui.internal.inventory.InventoryCursorState;
import dev.modvoxel.client.ui.internal.inventory.InventoryRecipeCatalog;
import dev.modvoxel.client.ui.internal.inventory.InventorySlotOperations;
import dev.modvoxel.engine.crafting.CraftingGrid;
import dev.modvoxel.engine.crafting.CraftingResult;
import dev.modvoxel.engine.crafting.RecipeManager;
import dev.modvoxel.engine.inventory.Inventory;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * 平台中立的库存和 3x3 制作界面模型，由真实引擎 {@link Inventory}、{@link CraftingGrid} 和 {@link RecipeManager} 支持。
 *
 * <p>槽位：0-8 个热键、9-35 个存储空间、3x3 制作网格、1 个制作输出，加上可选的盔甲（头/胸/腿/脚）和副手装备槽位。点击永远不会重复或删除物品：不支持的操作将被拒绝不变。关闭界面会将保持的光标物品插入到库存中；任何余数都保留在 {@link #cursorStack()} 中，因此不会丢失物品。</p>
 */
public final class InventoryScreen {

    public static final int INVENTORY_SIZE = 36;
    public static final int HOTBAR_SLOTS = 9;
    public static final int STORAGE_SLOTS = 27;
    public static final int CRAFTING_SIZE = 3;
    public static final List<EquipmentSlot> EQUIPMENT_ORDER = List.of(
            EquipmentSlot.HEAD,
            EquipmentSlot.CHEST,
            EquipmentSlot.LEGS,
            EquipmentSlot.FEET,
            EquipmentSlot.OFF_HAND);

    /** 有点像通过界面点击来解决槽位。 */
    public enum SlotKind {
        INVENTORY,
        CRAFTING,
        OUTPUT,
        EQUIPMENT
    }

    /** 库存界面内可点击槽位地址。 */
    public record SlotTarget(SlotKind kind, int index) {
        public SlotTarget {
            Objects.requireNonNull(kind, "kind");
            int limit = switch (kind) {
                case INVENTORY -> INVENTORY_SIZE;
                case CRAFTING -> CRAFTING_SIZE * CRAFTING_SIZE;
                case OUTPUT -> 1;
                case EQUIPMENT -> EQUIPMENT_ORDER.size();
            };
            if (index < 0 || index >= limit) {
                throw new IndexOutOfBoundsException(
                        kind + " slot index " + index + " outside [0, " + limit + ")");
            }
        }

        public static SlotTarget inventory(int index) {
            return new SlotTarget(SlotKind.INVENTORY, index);
        }

        public static SlotTarget crafting(int index) {
            return new SlotTarget(SlotKind.CRAFTING, index);
        }

        public static SlotTarget output() {
            return new SlotTarget(SlotKind.OUTPUT, 0);
        }

        public static SlotTarget equipment(int index) {
            return new SlotTarget(SlotKind.EQUIPMENT, index);
        }
    }

    /** 槽位交互的鼠标按钮语义。 */
    public enum ClickButton {
        LEFT,
        RIGHT
    }

    private final Inventory inventory;
    private final RecipeManager recipes;
    private final Registry<Item> items;
    private final EquipmentHolder equipment;
    private final RegistryAccess registryAccess;
    private final CraftingGrid craftingGrid = new CraftingGrid(CRAFTING_SIZE, CRAFTING_SIZE);
    private final InventoryCursorState cursor = new InventoryCursorState();
    private final InventorySlotOperations slotOperations;

    /**
     * @param inventory 玩家库存至少有 36 槽位（0-8 快捷栏，9-35 存储）
     * @param recipes 真正的配方管理器用于制作预览和消费
     * @param items 物品注册表用于显示标识符
     * @param equipment 可选装备支架（装甲/副手槽位）；null 隐藏装备
     */
    public InventoryScreen(
            Inventory inventory,
            RecipeManager recipes,
            Registry<Item> items,
            EquipmentHolder equipment) {
        this(inventory, recipes, items, equipment, null);
    }

    /**
     * 具有注册表访问权限的完整构造函数，因此配方书可以枚举真正的配方注册表（有形/无形条目和标签成分）。冻结运行时通行证 {@code runtime.registries()} 的平台；4 参数构造函数将配方书保持为空。
     */
    public InventoryScreen(
            Inventory inventory,
            RecipeManager recipes,
            Registry<Item> items,
            EquipmentHolder equipment,
            RegistryAccess registryAccess) {
        this.inventory = Objects.requireNonNull(inventory, "inventory");
        this.recipes = Objects.requireNonNull(recipes, "recipes");
        this.items = Objects.requireNonNull(items, "items");
        this.equipment = equipment;
        this.registryAccess = registryAccess;
        if (inventory.size() < INVENTORY_SIZE) {
            throw new IllegalArgumentException(
                    "Inventory screen requires at least " + INVENTORY_SIZE + " slots, got " + inventory.size());
        }
        this.slotOperations = new InventorySlotOperations(inventory, recipes, equipment, craftingGrid, cursor);
    }

    public Inventory inventory() {
        return inventory;
    }

    public RecipeManager recipes() {
        return recipes;
    }

    public CraftingGrid craftingGrid() {
        return craftingGrid;
    }

    public EquipmentHolder equipment() {
        return equipment;
    }

    public ItemStack cursorStack() {
        return cursor.stack;
    }

    public int craftedCount() {
        return cursor.craftedCount;
    }

    /** 从真实的配方注册表解析出一个配方书条目。 */
    public record RecipeEntry(
            ResourceLocation id,
            ItemStack result,
            String displayName,
            boolean shapeless,
            List<ItemStack> pattern) {
        public RecipeEntry {
            Objects.requireNonNull(id, "id");
            pattern = pattern == null ? List.of() : List.copyOf(pattern);
            displayName = displayName == null ? "" : displayName;
        }
    }

    private List<RecipeEntry> recipeBookCache;

    /** 配方书的所有制作配方（有形+无形）均按结果名称排序，然后按 ID 排序。 */
    public List<RecipeEntry> recipeBook() {
        if (recipeBookCache != null) {
            return recipeBookCache;
        }
        recipeBookCache = InventoryRecipeCatalog.recipeBook(registryAccess, items);
        return recipeBookCache;
    }

    /**
     * 使用可用库存物品从配方书籍条目填充 3x3 制作网格。
     *
     * @return true 当网格改变时
     */
    public boolean fillRecipe(RecipeEntry entry) {
        Objects.requireNonNull(entry, "entry");
        return InventoryRecipeCatalog.fillRecipe(inventory, craftingGrid, registryAccess, items, entry);
    }

    /** 将制作网格清除回库存中；任何剩余部分都保留在网格中。 */
    public boolean clearCraftingGrid() {
        if (craftingGrid.isEmpty()) {
            return false;
        }
        boolean changed = false;
        for (int row = 0; row < CRAFTING_SIZE; row++) {
            for (int column = 0; column < CRAFTING_SIZE; column++) {
                ItemStack stack = craftingGrid.get(row, column);
                if (stack.isEmpty()) {
                    continue;
                }
                ItemStack remainder = inventory.insert(stack);
                craftingGrid.set(row, column, remainder);
                changed = true;
            }
        }
        return changed;
    }

    /** 工艺-将当前网格中的所有物品放入库存中；返回已完成的工艺品数量。 */
    public int craftAll() {
        int crafted = 0;
        for (int guard = 0; guard < 64; guard++) {
            Optional<ItemStack> preview = craftingPreview();
            if (preview.isEmpty() || !slotOperations.canInsertIntoInventory(preview.get())) {
                break;
            }
            Optional<CraftingResult> result = recipes.craft(craftingGrid);
            if (result.isEmpty()) {
                break;
            }
            inventory.insert(result.get().result());
            cursor.craftedCount++;
            crafted++;
        }
        return crafted;
    }

    /** 当前 3x3 制作网格的预览结果，通过真实的配方管理器解析。 */
    public Optional<ItemStack> craftingPreview() {
        Optional<CraftingResult> result = recipes.find(craftingGrid);
        return result.map(CraftingResult::result);
    }

    /** 堆栈显示在槽位中，无需修改任何内容。 */
    public ItemStack slotStack(SlotTarget target) {
        Objects.requireNonNull(target, "target");
        return switch (target.kind()) {
            case INVENTORY -> inventory.getStack(target.index());
            case CRAFTING -> craftingGrid.get(target.index() / CRAFTING_SIZE, target.index() % CRAFTING_SIZE);
            case OUTPUT -> craftingPreview().orElse(ItemStack.EMPTY);
            case EQUIPMENT -> equipment == null
                    ? ItemStack.EMPTY
                    : equipment.get(EQUIPMENT_ORDER.get(target.index()));
        };
    }

    /** 物品的注册表 id，用于显示名称/工具提示。 */
    public ResourceLocation itemId(Item item) {
        Objects.requireNonNull(item, "item");
        return items.keyOf(item)
                .map(key -> key.location())
                .orElse(ResourceLocation.of("modvoxel", "unknown"));
    }

    /** 物品的显示名称（绝不是原始 {@code namespace:path} id）。 */
    public String displayName(Item item) {
        return UiNames.display(itemId(item), UiStrings.ENGLISH);
    }

    /** 当库存当前具有填充 {@code entry} 所需的物品时为真。 */
    public boolean canFillRecipe(RecipeEntry entry) {
        Objects.requireNonNull(entry, "entry");
        return InventoryRecipeCatalog.canFillRecipe(inventory, craftingGrid, registryAccess, items, entry);
    }

    /**
     * 对槽位应用一次鼠标单击。
     *
     * @return true 当点击改变库存、网格、设备或光标时状态
     */
    public boolean click(SlotTarget target, ClickButton button, boolean shift) {
        return slotOperations.click(target, button, shift);
    }

    /**
     * 双击收集：拾取单击的堆栈，并将库存中匹配的物品收集到光标处，直至堆栈限制。对于非空光标，其行为类似于正常的左键单击（放置/合并/交换）。
     */
    public boolean collectMatching(SlotTarget target) {
        return slotOperations.collectMatching(target);
    }

    /** 尝试将保留的游标堆栈返回到清单中；任何剩余部分仍被保留。 */
    public ItemStack returnCursorToInventory() {
        return slotOperations.returnCursorToInventory();
    }
}
