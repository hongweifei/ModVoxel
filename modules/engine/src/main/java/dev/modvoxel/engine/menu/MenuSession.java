package dev.modvoxel.engine.menu;

import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.engine.inventory.Inventory;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * 一个玩家针对共享 {@link WorkstationMenu} 的会话：持有玩家库存、权威光标堆栈，
 * 并实现左/右/Shift 点击、拖拽分配、丢弃、快捷栏数字键交换以及关闭回写。
 *
 * <p>操作在修改任何状态前完成全部校验；失败返回带原因的结果且不产生部分变更。
 * 主菜单槽位和玩家库存的索引布局与网络协议一致：主槽位在前，随后是玩家 36 个库存槽位。</p>
 */
public final class MenuSession {

    /** 一次菜单操作的结果；{@code rejection} 非空表示未修改任何状态。 */
    public record Outcome(boolean changed, String rejection, List<ItemStack> drops) {
        public Outcome {
            drops = drops == null ? List.of() : List.copyOf(drops);
        }

        public boolean rejected() {
            return rejection != null;
        }

        public static Outcome reject(String reason) {
            return new Outcome(false, Objects.requireNonNull(reason, "reason"), List.of());
        }

        public static Outcome success() {
            return new Outcome(true, null, List.of());
        }

        public static Outcome success(List<ItemStack> drops) {
            return new Outcome(true, null, drops);
        }

        public static Outcome unchanged() {
            return new Outcome(false, null, List.of());
        }
    }

    public static final int MAX_DRAG_SLOTS = 64;

    private final WorkstationMenu menu;
    private final Inventory player;
    private final ExperienceAccount experience;
    private ItemStack cursor = ItemStack.EMPTY;

    public MenuSession(WorkstationMenu menu, Inventory player) {
        this(menu, player, ExperienceAccount.unlimited());
    }

    public MenuSession(WorkstationMenu menu, Inventory player, ExperienceAccount experience) {
        this.menu = Objects.requireNonNull(menu, "menu");
        this.player = Objects.requireNonNull(player, "player");
        this.experience = Objects.requireNonNull(experience, "experience");
        syncEnchantingLevel();
    }

    public ExperienceAccount experienceAccount() {
        return experience;
    }

    private void syncEnchantingLevel() {
        if (menu.type() == WorkstationType.ENCHANTING_TABLE) {
            menu.setEnchantingLevel(experience.level());
        }
    }

    public WorkstationMenu menu() {
        return menu;
    }

    public Inventory playerInventory() {
        return player;
    }

    public ItemStack cursor() {
        return cursor;
    }

    public int totalSlots() {
        return menu.size() + player.size();
    }

    public ItemStack slotStack(int slotIndex) {
        requireSlot(slotIndex);
        if (slotIndex < menu.size()) {
            return menu.inventory().getStack(slotIndex);
        }
        return player.getStack(slotIndex - menu.size());
    }

    public Outcome selectEnchantOffer(int index) {
        syncEnchantingLevel();
        if (menu.type() != WorkstationType.ENCHANTING_TABLE) {
            return Outcome.reject("Menu is not an enchanting table");
        }
        if (!menu.selectEnchantOffer(index)) {
            return Outcome.reject("Invalid enchanting offer");
        }
        return Outcome.success();
    }

    private void setSlot(int slotIndex, ItemStack stack) {
        requireSlot(slotIndex);
        Objects.requireNonNull(stack, "stack");
        if (slotIndex < menu.size()) {
            menu.inventory().setStack(slotIndex, stack);
            menu.refresh();
        } else {
            player.setStack(slotIndex - menu.size(), stack);
        }
    }

    private void requireSlot(int slotIndex) {
        if (slotIndex < 0 || slotIndex >= totalSlots()) {
            throw new IndexOutOfBoundsException(
                    "Menu slot " + slotIndex + " outside [0, " + totalSlots() + ")");
        }
    }

    public Outcome click(int slotIndex, boolean rightClick, boolean shift) {
        syncEnchantingLevel();
        menu.refresh();
        if (slotIndex < 0 || slotIndex >= totalSlots()) {
            return Outcome.reject("Slot index out of range");
        }
        if (shift) {
            return shiftClick(slotIndex);
        }
        boolean primary = slotIndex < menu.size();
        if (primary && menu.role(slotIndex).isOutput()) {
            return clickResult(slotIndex, rightClick);
        }
        return rightClick ? clickRight(slotIndex) : clickLeft(slotIndex);
    }

    private Outcome clickResult(int slotIndex, boolean rightClick) {
        boolean virtual = menu.isVirtualResultSlot(slotIndex);
        if (!virtual && !cursor.isEmpty()) {
            return Outcome.reject("Slot does not accept this item");
        }
        ItemStack result = slotStack(slotIndex);
        if (result.isEmpty()) {
            return Outcome.reject("Slot is empty");
        }
        if (virtual) {
            int experienceCost = menu.resultExperienceCost(slotIndex);
            if (cursor.isEmpty()) {
                if (experienceCost > 0 && !experience.spendLevels(experienceCost)) {
                    return Outcome.reject("Not enough experience");
                }
                cursor = result;
                menu.consumeVirtualResult(slotIndex);
                return Outcome.success();
            }
            if (!cursor.canStackWith(result)) {
                return Outcome.reject("Cursor cannot hold crafted result");
            }
            int capacity = cursor.maxStackSize() - cursor.count();
            if (capacity < result.count()) {
                return Outcome.reject("Cursor cannot hold crafted result");
            }
            if (experienceCost > 0 && !experience.spendLevels(experienceCost)) {
                return Outcome.reject("Not enough experience");
            }
            cursor = cursor.grow(result.count());
            menu.consumeVirtualResult(slotIndex);
            return Outcome.success();
        }
        if (!cursor.isEmpty()) {
            return Outcome.reject("Slot does not accept this item");
        }
        setSlot(slotIndex, ItemStack.EMPTY);
        cursor = result;
        return Outcome.success();
    }

    private Outcome clickLeft(int slotIndex) {
        ItemStack target = slotStack(slotIndex);
        boolean primary = slotIndex < menu.size();
        if (cursor.isEmpty()) {
            if (target.isEmpty()) {
                return Outcome.reject("Slot is empty");
            }
            setSlot(slotIndex, ItemStack.EMPTY);
            cursor = target;
            return Outcome.success();
        }
        if (target.isEmpty()) {
            if (primary && !menu.canPlace(slotIndex, cursor)) {
                return Outcome.reject("Slot does not accept this item");
            }
            setSlot(slotIndex, cursor);
            cursor = ItemStack.EMPTY;
            return Outcome.success();
        }
        if (target.canStackWith(cursor)) {
            if (primary && !menu.canPlace(slotIndex, cursor)) {
                return Outcome.reject("Slot does not accept this item");
            }
            int space = target.maxStackSize() - target.count();
            if (space <= 0) {
                return Outcome.reject("Slot is full");
            }
            int moved = Math.min(space, cursor.count());
            setSlot(slotIndex, target.grow(moved));
            cursor = cursor.shrink(moved);
            return Outcome.success();
        }
        if (primary && !menu.canPlace(slotIndex, cursor)) {
            return Outcome.reject("Slot does not accept this item");
        }
        setSlot(slotIndex, cursor);
        cursor = target;
        return Outcome.success();
    }

    private Outcome clickRight(int slotIndex) {
        ItemStack target = slotStack(slotIndex);
        boolean primary = slotIndex < menu.size();
        if (cursor.isEmpty()) {
            if (target.isEmpty()) {
                return Outcome.reject("Slot is empty");
            }
            int take = (target.count() + 1) / 2;
            setSlot(slotIndex, target.shrink(take));
            cursor = target.withCount(take);
            return Outcome.success();
        }
        if (target.isEmpty()) {
            if (primary && !menu.canPlace(slotIndex, cursor)) {
                return Outcome.reject("Slot does not accept this item");
            }
            setSlot(slotIndex, cursor.withCount(1));
            cursor = cursor.shrink(1);
            return Outcome.success();
        }
        if (target.canStackWith(cursor)) {
            if (primary && !menu.canPlace(slotIndex, cursor)) {
                return Outcome.reject("Slot does not accept this item");
            }
            if (target.count() >= target.maxStackSize()) {
                return Outcome.reject("Slot is full");
            }
            setSlot(slotIndex, target.grow(1));
            cursor = cursor.shrink(1);
            return Outcome.success();
        }
        return Outcome.reject("Cannot place item in slot");
    }

    private Outcome shiftClick(int slotIndex) {
        boolean primary = slotIndex < menu.size();
        if (primary && menu.role(slotIndex).isOutput()) {
            if (menu.isVirtualResultSlot(slotIndex)) {
                return craftBatchToPlayer(slotIndex);
            }
            ItemStack output = slotStack(slotIndex);
            if (output.isEmpty()) {
                return Outcome.reject("Slot is empty");
            }
            ItemStack remainder = player.insert(output);
            if (remainder.count() == output.count()) {
                return Outcome.reject("Player inventory is full");
            }
            setSlot(slotIndex, remainder);
            return Outcome.success();
        }
        if (primary) {
            ItemStack stack = slotStack(slotIndex);
            if (stack.isEmpty()) {
                return Outcome.reject("Slot is empty");
            }
            ItemStack remainder = player.insert(stack);
            if (remainder.count() == stack.count()) {
                return Outcome.reject("Player inventory is full");
            }
            setSlot(slotIndex, remainder);
            return Outcome.success();
        }
        int playerSlot = slotIndex - menu.size();
        ItemStack stack = player.getStack(playerSlot);
        if (stack.isEmpty()) {
            return Outcome.reject("Slot is empty");
        }
        ItemStack remainder = quickMoveFromPlayer(stack);
        if (remainder.count() == stack.count()) {
            return Outcome.reject("Container does not accept this item");
        }
        player.setStack(playerSlot, remainder);
        menu.refresh();
        return Outcome.success();
    }

    private Outcome craftBatchToPlayer(int resultSlot) {
        int crafted = 0;
        for (int batch = 0; batch < 64; batch++) {
            menu.refresh();
            ItemStack result = menu.inventory().getStack(resultSlot);
            if (result.isEmpty()) {
                break;
            }
            Inventory preview = new Inventory(player.size());
            List<ItemStack> snapshot = player.snapshot();
            for (int index = 0; index < snapshot.size(); index++) {
                preview.setStack(index, snapshot.get(index));
            }
            if (!preview.insert(result).isEmpty()) {
                break;
            }
            player.insert(result);
            menu.consumeVirtualResult(resultSlot);
            crafted++;
        }
        if (crafted == 0) {
            return Outcome.reject("Player inventory is full");
        }
        return Outcome.success();
    }

    private ItemStack quickMoveFromPlayer(ItemStack stack) {
        switch (menu.type()) {
            case CHEST, GENERIC_CONTAINER:
                return insertIntoPrimary(0, menu.size(), stack, false);
            case FURNACE, BLAST_FURNACE, SMOKER: {
                ItemStack remainder = stack;
                int preferred = stack.item().settings().fuelTicks() > 0 ? 1 : 0;
                int other = preferred == 0 ? 1 : 0;
                if (menu.canPlace(preferred, remainder)) {
                    remainder = insertIntoPrimary(preferred, preferred + 1, remainder, false);
                }
                if (!remainder.isEmpty() && menu.canPlace(other, remainder)) {
                    remainder = insertIntoPrimary(other, other + 1, remainder, false);
                }
                return remainder;
            }
            case CRAFTING_TABLE:
                return insertIntoPrimary(0, 9, stack, true);
            case STONECUTTER:
                return insertIntoPrimary(0, 1, stack, false);
            case GRINDSTONE:
                return insertIntoPrimary(0, 2, stack, false);
            case ANVIL:
                return insertIntoPrimary(0, 2, stack, false);
            case SMITHING_TABLE:
                return quickMoveSmithing(stack);
            case LOOM:
                return quickMoveLoom(stack);
            case CARTOGRAPHY_TABLE:
                return quickMoveCartography(stack);
            case FLETCHING_TABLE:
                return quickMoveFletching(stack);
            case LECTERN:
                return insertIntoPrimary(0, 1, stack, false);
            default:
                return stack;
        }
    }

    private ItemStack quickMoveSmithing(ItemStack stack) {
        int slot;
        String path = itemPath(stack);
        if (path.endsWith("_smithing_template")) {
            slot = 0;
        } else if (stack.item().settings().maxDamage() > 0
                || stack.item().settings().hasEquipmentSlot()) {
            slot = 1;
        } else {
            slot = 2;
        }
        if (!menu.canPlace(slot, stack)) {
            return stack;
        }
        return insertIntoPrimary(slot, slot + 1, stack, false);
    }

    private ItemStack quickMoveLoom(ItemStack stack) {
        String path = itemPath(stack);
        int slot;
        if (path.endsWith("_banner") || path.equals("banner")) {
            slot = 0;
        } else if (path.endsWith("_banner_pattern")) {
            slot = 2;
        } else if (menu.canPlace(1, stack)) {
            slot = 1;
        } else {
            return stack;
        }
        if (!menu.canPlace(slot, stack)) {
            return stack;
        }
        return insertIntoPrimary(slot, slot + 1, stack, false);
    }

    private ItemStack quickMoveCartography(ItemStack stack) {
        int slot = menu.canPlace(0, stack) ? 0 : (menu.canPlace(1, stack) ? 1 : -1);
        if (slot < 0) {
            return stack;
        }
        return insertIntoPrimary(slot, slot + 1, stack, false);
    }

    private ItemStack quickMoveFletching(ItemStack stack) {
        String path = itemPath(stack);
        int slot;
        if (path.equals("flint")) {
            slot = 0;
        } else if (path.equals("stick")) {
            slot = 1;
        } else if (path.equals("feather")) {
            slot = 2;
        } else {
            return stack;
        }
        if (!menu.canPlace(slot, stack)) {
            return stack;
        }
        return insertIntoPrimary(slot, slot + 1, stack, false);
    }

    private ItemStack insertIntoPrimary(
            int startInclusive, int endExclusive, ItemStack stack, boolean allowMerge) {
        ItemStack remainder = stack;
        int end = Math.min(menu.size(), endExclusive);
        for (int slot = Math.max(0, startInclusive); slot < end && !remainder.isEmpty(); slot++) {
            if (!menu.canPlace(slot, remainder)) {
                continue;
            }
            ItemStack existing = menu.inventory().getStack(slot);
            if (existing.isEmpty()) {
                continue;
            }
            if (!allowMerge && !existing.canStackWith(remainder)) {
                continue;
            }
            if (!existing.canStackWith(remainder)) {
                continue;
            }
            int capacity = existing.maxStackSize() - existing.count();
            if (capacity <= 0) {
                continue;
            }
            int moved = Math.min(capacity, remainder.count());
            menu.inventory().setStack(slot, existing.grow(moved));
            remainder = remainder.shrink(moved);
        }
        for (int slot = Math.max(0, startInclusive); slot < end && !remainder.isEmpty(); slot++) {
            if (!menu.inventory().getStack(slot).isEmpty()) {
                continue;
            }
            if (!menu.canPlace(slot, remainder)) {
                continue;
            }
            int moved = Math.min(remainder.maxStackSize(), remainder.count());
            menu.inventory().setStack(slot, remainder.withCount(moved));
            remainder = remainder.shrink(moved);
        }
        menu.refresh();
        return remainder;
    }

    private String itemPath(ItemStack stack) {
        return menu.world().registries().registry(dev.modvoxel.api.registry.Registries.ITEM)
                .keyOf(stack.item())
                .map(key -> key.location().path())
                .orElse("");
    }

    /** 将光标当前堆栈按拖拽手势分配到一组槽位。 */
    public Outcome drag(List<Integer> slots, boolean rightClick) {
        menu.refresh();
        Objects.requireNonNull(slots, "slots");
        if (cursor.isEmpty()) {
            return Outcome.reject("Cursor is empty");
        }
        if (slots.isEmpty() || slots.size() > MAX_DRAG_SLOTS) {
            return Outcome.reject("Invalid drag slot count");
        }
        Set<Integer> distinct = new HashSet<>();
        List<Integer> validated = new ArrayList<>(slots.size());
        for (Integer raw : slots) {
            if (raw == null) {
                return Outcome.reject("Invalid drag slot");
            }
            int slot = raw;
            if (slot < 0 || slot >= totalSlots()) {
                return Outcome.reject("Slot index out of range");
            }
            if (!distinct.add(slot)) {
                return Outcome.reject("Duplicate drag slot");
            }
            if (slot < menu.size()) {
                if (menu.role(slot).isOutput()) {
                    return Outcome.reject("Slot does not accept this item");
                }
                if (!menu.canPlace(slot, cursor)) {
                    return Outcome.reject("Slot does not accept this item");
                }
            }
            ItemStack existing = slotStack(slot);
            if (!existing.isEmpty()) {
                if (!existing.canStackWith(cursor)) {
                    return Outcome.reject("Slot does not accept this item");
                }
                if (existing.count() >= existing.maxStackSize()) {
                    return Outcome.reject("Slot is full");
                }
            }
            validated.add(slot);
        }
        int remaining = cursor.count();
        boolean primaryChanged = false;
        if (rightClick) {
            for (int slot : validated) {
                if (remaining <= 0) {
                    break;
                }
                remaining = placeOne(slot, remaining);
                if (slot < menu.size()) {
                    primaryChanged = true;
                }
            }
        } else {
            int count = validated.size();
            int base = remaining / count;
            int remainder = remaining % count;
            for (int index = 0; index < count && remaining > 0; index++) {
                int want = base + (index < remainder ? 1 : 0);
                if (want <= 0) {
                    continue;
                }
                int slot = validated.get(index);
                ItemStack existing = slotStack(slot);
                int capacity = existing.isEmpty()
                        ? Math.min(cursor.maxStackSize(), cursor.count())
                        : existing.maxStackSize() - existing.count();
                int move = Math.min(want, Math.min(capacity, remaining));
                if (move <= 0) {
                    continue;
                }
                if (existing.isEmpty()) {
                    setSlot(slot, cursor.withCount(move));
                } else {
                    setSlot(slot, existing.grow(move));
                }
                remaining -= move;
                if (slot < menu.size()) {
                    primaryChanged = true;
                }
            }
        }
        if (primaryChanged) {
            menu.refresh();
        }
        cursor = remaining == 0 ? ItemStack.EMPTY : cursor.withCount(remaining);
        return Outcome.success();
    }

    private int placeOne(int slot, int remaining) {
        ItemStack existing = slotStack(slot);
        if (existing.isEmpty()) {
            setSlot(slot, cursor.withCount(1));
        } else {
            setSlot(slot, existing.grow(1));
        }
        return remaining - 1;
    }

    /** 丢弃光标或某个槽位中的物品；返回应生成到世界中的掉落堆栈。 */
    public Outcome drop(int slotIndex, boolean all) {
        menu.refresh();
        List<ItemStack> drops = new ArrayList<>();
        if (slotIndex == -1) {
            if (cursor.isEmpty()) {
                return Outcome.reject("Cursor is empty");
            }
            int take = all ? cursor.count() : 1;
            drops.add(cursor.withCount(take));
            cursor = cursor.shrink(take);
            return Outcome.success(drops);
        }
        if (slotIndex < 0 || slotIndex >= totalSlots()) {
            return Outcome.reject("Slot index out of range");
        }
        if (!cursor.isEmpty()) {
            return Outcome.reject("Cursor must be empty to drop from a slot");
        }
        ItemStack stack = slotStack(slotIndex);
        if (stack.isEmpty()) {
            return Outcome.reject("Slot is empty");
        }
        if (slotIndex < menu.size() && menu.role(slotIndex).isOutput()) {
            if (menu.isVirtualResultSlot(slotIndex)) {
                drops.add(stack);
                menu.consumeVirtualResult(slotIndex);
                return Outcome.success(drops);
            }
            int take = all ? stack.count() : 1;
            drops.add(stack.withCount(take));
            setSlot(slotIndex, stack.shrink(take));
            return Outcome.success(drops);
        }
        int take = all ? stack.count() : 1;
        drops.add(stack.withCount(take));
        setSlot(slotIndex, stack.shrink(take));
        return Outcome.success(drops);
    }

    /** 数字键交换：将悬停槽位与玩家快捷栏（玩家库存索引 0..8）交换。 */
    public Outcome swapHotbar(int slotIndex, int hotbarSlot) {
        menu.refresh();
        if (hotbarSlot < 0 || hotbarSlot >= 9 || hotbarSlot >= player.size()) {
            return Outcome.reject("Invalid hotbar slot");
        }
        if (slotIndex < 0 || slotIndex >= totalSlots()) {
            return Outcome.reject("Slot index out of range");
        }
        if (!cursor.isEmpty()) {
            return Outcome.reject("Cursor must be empty to swap hotbar");
        }
        boolean primary = slotIndex < menu.size();
        if (primary && menu.role(slotIndex).isOutput()) {
            return Outcome.reject("Cannot swap output slot");
        }
        if (!primary) {
            int playerSlot = slotIndex - menu.size();
            if (playerSlot == hotbarSlot) {
                return Outcome.unchanged();
            }
            ItemStack first = player.getStack(playerSlot);
            ItemStack second = player.getStack(hotbarSlot);
            player.setStack(playerSlot, second);
            player.setStack(hotbarSlot, first);
            return Outcome.success();
        }
        ItemStack slotStack = menu.inventory().getStack(slotIndex);
        ItemStack hotbarStack = player.getStack(hotbarSlot);
        if (!menu.canPlace(slotIndex, hotbarStack)) {
            return Outcome.reject("Slot does not accept this item");
        }
        player.setStack(hotbarSlot, slotStack);
        menu.inventory().setStack(slotIndex, hotbarStack);
        menu.refresh();
        return Outcome.success();
    }

    /** 将光标返回玩家库存；无法放入的剩余部分保持为光标并返回。 */
    public ItemStack returnCursorToInventory() {
        if (cursor.isEmpty()) {
            return ItemStack.EMPTY;
        }
        ItemStack remainder = player.insert(cursor);
        cursor = ItemStack.EMPTY;
        return remainder;
    }

    /**
     * 关闭会话：先回写光标，再回写虚拟菜单的未消耗输入；返回无法放入玩家库存、
     * 应由调用方生成到世界的溢出堆栈。持久方块实体内容保留在原位。
     */
    public List<ItemStack> closeAndCollectDrops() {
        List<ItemStack> drops = new ArrayList<>();
        ItemStack cursorRemainder = returnCursorToInventory();
        if (!cursorRemainder.isEmpty()) {
            drops.add(cursorRemainder);
        }
        drops.addAll(menu.drainTransientContents(player));
        return List.copyOf(drops);
    }

    /** 断开连接时的静默关闭：只尽力回写光标，不生成掉落。 */
    public void detach() {
        returnCursorToInventory();
        menu.drainTransientContents(player);
        cursor = ItemStack.EMPTY;
    }
}
