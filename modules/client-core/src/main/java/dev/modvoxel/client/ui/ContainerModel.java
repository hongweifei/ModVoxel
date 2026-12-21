package dev.modvoxel.client.ui;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Item;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.engine.inventory.Container;
import dev.modvoxel.engine.inventory.Inventory;
import dev.modvoxel.engine.crafting.StonecuttingResult;
import dev.modvoxel.engine.menu.MenuSession;
import dev.modvoxel.engine.menu.WorkstationMenu;
import dev.modvoxel.engine.menu.WorkstationType;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * 由真实引擎 {@link Container} 实例支持的平台中立容器交互模型（箱子/熔炉方块实体库存加上玩家的 36-槽位库存）。点击语义与库存界面匹配：左拾取/放置/交换/合并，右拆分/合一，Shift 在容器和玩家之间快速移动。熔炉输出槽位仅取用。没有点击可以复制或删除物品；关闭将光标堆栈返回给玩家，并保留光标上的任何剩余部分。
 */
public final class ContainerModel {

    public enum Kind {
        CHEST,
        FURNACE,
        GENERIC,
        CRAFTING_TABLE,
        STONECUTTER,
        GRINDSTONE,
        ANVIL,
        SMITHING_TABLE,
        LOOM,
        CARTOGRAPHY_TABLE,
        FLETCHING_TABLE,
        BREWING_STAND,
        ENCHANTING_TABLE,
        LECTERN
    }

    /** 活炉定时快照；总数为零意味着“不可用”。 */
    public record FurnaceProgress(int burnRemaining, int burnTotal, int cookProgress, int cookTotal) {
        public FurnaceProgress {
            burnRemaining = Math.max(0, burnRemaining);
            burnTotal = Math.max(0, burnTotal);
            cookProgress = Math.max(0, cookProgress);
            cookTotal = Math.max(0, cookTotal);
        }

        public float burnFraction() {
            return burnTotal > 0 ? Math.max(0.0f, Math.min(1.0f, burnRemaining / (float) burnTotal)) : 0.0f;
        }

        public float cookFraction() {
            return cookTotal > 0 ? Math.max(0.0f, Math.min(1.0f, cookProgress / (float) cookTotal)) : 0.0f;
        }
    }

    private final Kind kind;
    private final Container primary;
    private final Container player;
    private final Registry<Item> items;
    private final Supplier<FurnaceProgress> progress;
    private final WorkstationMenu menu;
    private final MenuSession session;
    private ItemStack cursorStack = ItemStack.EMPTY;

    public ContainerModel(
            Kind kind,
            Container primary,
            Container player,
            Registry<Item> items,
            Supplier<FurnaceProgress> progress) {
        this.kind = Objects.requireNonNull(kind, "kind");
        this.primary = Objects.requireNonNull(primary, "primary");
        this.player = Objects.requireNonNull(player, "player");
        this.items = items;
        this.progress = progress;
        this.menu = null;
        this.session = null;
    }

    /** 由真实引擎工作站菜单支持的交互模型；所有点击与结果计算复用服务端同一套规则。 */
    public ContainerModel(WorkstationMenu menu, Inventory player, Registry<Item> items) {
        this.menu = Objects.requireNonNull(menu, "menu");
        this.session = new MenuSession(menu, Objects.requireNonNull(player, "player"));
        this.kind = kindFor(menu.type());
        this.primary = menu.inventory();
        this.player = player;
        this.items = items;
        this.progress = null;
    }

    private static Kind kindFor(WorkstationType type) {
        return switch (type) {
            case CHEST, GENERIC_CONTAINER -> type == WorkstationType.CHEST ? Kind.CHEST : Kind.GENERIC;
            case FURNACE, BLAST_FURNACE, SMOKER -> Kind.FURNACE;
            case CRAFTING_TABLE -> Kind.CRAFTING_TABLE;
            case STONECUTTER -> Kind.STONECUTTER;
            case GRINDSTONE -> Kind.GRINDSTONE;
            case ANVIL -> Kind.ANVIL;
            case SMITHING_TABLE -> Kind.SMITHING_TABLE;
            case LOOM -> Kind.LOOM;
            case CARTOGRAPHY_TABLE -> Kind.CARTOGRAPHY_TABLE;
            case FLETCHING_TABLE -> Kind.FLETCHING_TABLE;
            case BREWING_STAND -> Kind.BREWING_STAND;
            case ENCHANTING_TABLE -> Kind.ENCHANTING_TABLE;
            case LECTERN -> Kind.LECTERN;
            default -> Kind.GENERIC;
        };
    }

    public boolean hasWorkstationMenu() {
        return menu != null;
    }

    public WorkstationMenu workstationMenu() {
        return menu;
    }

    public MenuSession menuSession() {
        return session;
    }

    public int primaryColumns() {
        return switch (kind) {
            case CHEST, FURNACE, GENERIC -> 9;
            case CRAFTING_TABLE -> 3;
            case SMITHING_TABLE, LOOM, FLETCHING_TABLE -> 4;
            case BREWING_STAND -> Math.min(5, Math.max(1, primarySize()));
            case ENCHANTING_TABLE -> Math.min(3, Math.max(1, primarySize()));
            default -> Math.min(3, Math.max(1, primarySize()));
        };
    }

    public List<dev.modvoxel.engine.enchant.EnchantmentOffer> enchantingOffers() {
        return menu == null ? List.of() : menu.enchantingOffers();
    }

    public int selectedEnchantOffer() {
        return menu == null ? -1 : menu.selectedEnchantOffer();
    }

    public boolean selectEnchantOffer(int index) {
        return session != null && !session.selectEnchantOffer(index).rejected();
    }

    public int enchantingCost() {
        return menu == null ? 0 : menu.enchantingCost();
    }

    public WorkstationMenu.Progress brewingProgress() {
        return menu == null ? new WorkstationMenu.Progress(0, 0, 0, 0)
                : menu.brewingProgress();
    }

    public boolean isOutputSlot(int primaryIndex) {
        if (menu != null && primaryIndex >= 0 && primaryIndex < menu.size()) {
            return menu.isOutputSlot(primaryIndex);
        }
        return kind == Kind.FURNACE && primaryIndex == 2;
    }

    public Kind kind() {
        return kind;
    }

    public int primarySize() {
        return primary.size();
    }

    public int playerSize() {
        return player.size();
    }

    public FurnaceProgress progress() {
        if (menu != null) {
            WorkstationMenu.Progress value = menu.progress();
            return new FurnaceProgress(
                    value.burnRemaining(), value.burnTotal(), value.cookProgress(), value.cookTotal());
        }
        return progress == null ? new FurnaceProgress(0, 0, 0, 0) : progress.get();
    }

    public ItemStack slotStack(boolean primarySide, int index) {
        if (session != null) {
            int totalIndex = primarySide ? index : menu.size() + index;
            if (index < 0 || index >= (primarySide ? menu.size() : player.size())) {
                throw new IndexOutOfBoundsException("Slot " + index + " outside container");
            }
            return session.slotStack(totalIndex);
        }
        Container container = primarySide ? primary : player;
        if (index < 0 || index >= container.size()) {
            throw new IndexOutOfBoundsException("Slot " + index + " outside [0, " + container.size() + ")");
        }
        return container.getStack(index);
    }

    public ItemStack cursorStack() {
        return session != null ? session.cursor() : cursorStack;
    }

    public ResourceLocation itemId(Item item) {
        Objects.requireNonNull(item, "item");
        if (items == null) {
            return ResourceLocation.of("modvoxel", "unknown");
        }
        return items.keyOf(item).map(key -> key.location()).orElse(ResourceLocation.of("modvoxel", "unknown"));
    }

    /** 物品的显示名称（绝不是原始 {@code namespace:path} id）。 */
    public String displayName(Item item) {
        return UiNames.display(itemId(item), UiStrings.ENGLISH);
    }

    /** 单击主要（容器）槽位。 */
    public boolean clickPrimary(int index, boolean rightButton, boolean shift) {
        return clickSlot(true, index, rightButton, shift);
    }

    /** 单击玩家库存槽位（0-8 快捷栏，9-35 存储）。 */
    public boolean clickPlayer(int index, boolean rightButton, boolean shift) {
        return clickSlot(false, index, rightButton, shift);
    }

    private boolean clickSlot(boolean primarySide, int index, boolean rightButton, boolean shift) {
        Container container = primarySide ? primary : player;
        if (index < 0 || index >= container.size()) {
            return false;
        }
        if (session != null) {
            int totalIndex = primarySide ? index : menu.size() + index;
            MenuSession.Outcome outcome = session.click(totalIndex, rightButton, shift);
            return !outcome.rejected() && outcome.changed();
        }
        boolean outputOnly = primarySide && kind == Kind.FURNACE && index == 2;
        if (shift) {
            return quickMove(container, index, primarySide, outputOnly);
        }
        ItemStack slot = container.getStack(index);
        if (!rightButton) {
            if (cursorStack.isEmpty()) {
                if (slot.isEmpty()) {
                    return false;
                }
                cursorStack = slot;
                container.setStack(index, ItemStack.EMPTY);
                return true;
            }
            if (outputOnly) {
                return false;
            }
            if (slot.isEmpty()) {
                container.setStack(index, cursorStack);
                cursorStack = ItemStack.EMPTY;
                return true;
            }
            if (slot.canStackWith(cursorStack)) {
                int capacity = slot.maxStackSize() - slot.count();
                if (capacity > 0) {
                    int moved = Math.min(capacity, cursorStack.count());
                    container.setStack(index, slot.grow(moved));
                    cursorStack = cursorStack.shrink(moved);
                    return true;
                }
            }
            container.setStack(index, cursorStack);
            cursorStack = slot;
            return true;
        }
        // 右键单击：拆分/放置一个。
        if (cursorStack.isEmpty()) {
            if (slot.isEmpty()) {
                return false;
            }
            int take = (slot.count() + 1) / 2;
            cursorStack = slot.withCount(take);
            container.setStack(index, slot.shrink(take));
            return true;
        }
        if (outputOnly) {
            return false;
        }
        if (slot.isEmpty()) {
            container.setStack(index, cursorStack.withCount(1));
            cursorStack = cursorStack.shrink(1);
            return true;
        }
        if (slot.canStackWith(cursorStack) && slot.count() < slot.maxStackSize()) {
            container.setStack(index, slot.grow(1));
            cursorStack = cursorStack.shrink(1);
            return true;
        }
        return false;
    }

    private boolean quickMove(Container source, int index, boolean fromPrimary, boolean outputOnly) {
        ItemStack stack = source.getStack(index);
        if (stack.isEmpty()) {
            return false;
        }
        if (outputOnly && !fromPrimary) {
            return false;
        }
        ItemStack remainder;
        if (fromPrimary) {
            remainder = insertInto(player, 0, player.size(), stack, true);
        } else if (kind == Kind.FURNACE) {
            // 熔炉：无燃料首选输入槽位，否则燃料槽位；输出从不接受。
            int preferred = stack.item().settings().fuelTicks() > 0 ? 1 : 0;
            int other = preferred == 0 ? 1 : 0;
            remainder = insertInto(primary, preferred, preferred + 1, stack, false);
            if (!remainder.equals(stack)) {
                // 插入至少一部分；尝试在另一个槽位中求余数。
                remainder = insertInto(primary, other, other + 1, remainder, false);
            } else {
                remainder = insertInto(primary, other, other + 1, stack, false);
            }
        } else {
            remainder = insertInto(primary, 0, primary.size(), stack, false);
        }
        if (remainder.equals(stack)) {
            return false;
        }
        source.setStack(index, remainder);
        return true;
    }

    private static ItemStack insertInto(Container target, int startInclusive, int endExclusive,
            ItemStack stack, boolean allowOutputGuard) {
        ItemStack remainder = stack;
        int end = Math.min(target.size(), endExclusive);
        for (int slot = Math.max(0, startInclusive); slot < end && !remainder.isEmpty(); slot++) {
            ItemStack existing = target.getStack(slot);
            if (existing.isEmpty() || !existing.canStackWith(remainder)) {
                continue;
            }
            int capacity = existing.maxStackSize() - existing.count();
            if (capacity <= 0) {
                continue;
            }
            int moved = Math.min(capacity, remainder.count());
            target.setStack(slot, existing.grow(moved));
            remainder = remainder.shrink(moved);
        }
        for (int slot = Math.max(0, startInclusive); slot < end && !remainder.isEmpty(); slot++) {
            if (!target.getStack(slot).isEmpty()) {
                continue;
            }
            int moved = Math.min(remainder.maxStackSize(), remainder.count());
            target.setStack(slot, remainder.withCount(moved));
            remainder = remainder.shrink(moved);
        }
        return remainder;
    }

    /** 将持有的光标堆栈返回到玩家库存中；任何剩余部分仍保留。 */
    public ItemStack returnCursorToInventory() {
        if (session != null) {
            ItemStack before = session.cursor();
            ItemStack remainder = session.returnCursorToInventory();
            return before.isEmpty() ? ItemStack.EMPTY : remainder;
        }
        if (cursorStack.isEmpty()) {
            return ItemStack.EMPTY;
        }
        cursorStack = insertInto(player, 0, player.size(), cursorStack, true);
        return cursorStack;
    }

    /** 切石结果选项；非切石机菜单为空列表。 */
    public List<StonecuttingResult> stonecuttingOptions() {
        return menu == null ? List.of() : menu.stonecuttingOptions();
    }

    public boolean selectStonecuttingResult(ResourceLocation resultItem) {
        if (menu == null) {
            return false;
        }
        return menu.selectStonecuttingResult(resultItem);
    }

    /** 拖拽分配；直接委托给引擎会话。 */
    public boolean drag(List<Integer> totalSlots, boolean rightButton) {
        if (session == null) {
            return false;
        }
        MenuSession.Outcome outcome = session.drag(totalSlots, rightButton);
        return !outcome.rejected() && outcome.changed();
    }

    /** 数字键与快捷栏交换。 */
    public boolean swapHotbar(boolean primarySide, int index, int hotbarSlot) {
        if (session == null) {
            return false;
        }
        int totalIndex = primarySide ? index : menu.size() + index;
        MenuSession.Outcome outcome = session.swapHotbar(totalIndex, hotbarSlot);
        return !outcome.rejected() && outcome.changed();
    }

    /** 丢弃当前光标/槽位物品；返回需要生成的掉落列表，本地界面通常只做警告/丢弃。 */
    public List<ItemStack> drop(boolean primarySide, int index, boolean all) {
        if (session == null) {
            return List.of();
        }
        int totalIndex = index < 0 ? -1
                : (primarySide ? index : menu.size() + index);
        MenuSession.Outcome outcome = session.drop(totalIndex, all);
        return outcome.drops();
    }

    /** 关闭菜单：回写光标与临时输入；返回溢出物品列表。 */
    public List<ItemStack> closeAndCollectDrops() {
        if (session != null) {
            return session.closeAndCollectDrops();
        }
        ItemStack remainder = returnCursorToInventory();
        return remainder.isEmpty() ? List.of() : List.of(remainder);
    }

    /** 工具提示/测试的可选呈现。 */
    public Optional<Registry<Item>> items() {
        return Optional.ofNullable(items);
    }
}
