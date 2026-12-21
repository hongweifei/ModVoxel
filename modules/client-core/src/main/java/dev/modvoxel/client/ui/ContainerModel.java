package dev.modvoxel.client.ui;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Item;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.engine.inventory.Container;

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
        GENERIC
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
        return progress == null ? new FurnaceProgress(0, 0, 0, 0) : progress.get();
    }

    public ItemStack slotStack(boolean primarySide, int index) {
        Container container = primarySide ? primary : player;
        if (index < 0 || index >= container.size()) {
            throw new IndexOutOfBoundsException("Slot " + index + " outside [0, " + container.size() + ")");
        }
        return container.getStack(index);
    }

    public ItemStack cursorStack() {
        return cursorStack;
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
        if (cursorStack.isEmpty()) {
            return ItemStack.EMPTY;
        }
        cursorStack = insertInto(player, 0, player.size(), cursorStack, true);
        return cursorStack;
    }

    /** 工具提示/测试的可选呈现。 */
    public Optional<Registry<Item>> items() {
        return Optional.ofNullable(items);
    }
}
