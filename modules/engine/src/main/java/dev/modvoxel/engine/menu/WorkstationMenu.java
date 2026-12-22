package dev.modvoxel.engine.menu;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.content.CookingMethod;
import dev.modvoxel.api.content.DataComponentValue;
import dev.modvoxel.api.content.DataComponents;
import dev.modvoxel.api.content.EquipmentSlot;
import dev.modvoxel.api.content.Item;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.api.registry.RegistryKey;
import dev.modvoxel.api.registry.TagKey;
import dev.modvoxel.engine.block.BlockEntity;
import dev.modvoxel.engine.block.BrewingStandBlockEntity;
import dev.modvoxel.engine.block.FurnaceBlockEntity;
import dev.modvoxel.engine.crafting.CraftingGrid;
import dev.modvoxel.engine.crafting.CraftingResult;
import dev.modvoxel.engine.crafting.StonecuttingResult;
import dev.modvoxel.engine.enchant.EnchantmentOffer;
import dev.modvoxel.engine.enchant.EnchantmentRuntime;
import dev.modvoxel.engine.inventory.Inventory;
import dev.modvoxel.engine.world.World;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeMap;

/**
 * 一个已解析的工作站菜单实例：持有共享的主槽位库存、槽位角色和按需刷新的结果槽位。
 *
 * <p>箱子/木桶/潜影盒与熔炉系列直接包装方块实体库存，因此内容随世界存档持久化；
 * 工作台、切石机、砂轮、铁砧、锻造台、织布机、制图台、制箭台和讲台使用每次打开时创建的
 * 临时主槽位库存，关闭时由菜单会话把未消耗的输入退回玩家。</p>
 */
public final class WorkstationMenu {

    /** 烹饪进度快照；总数 0 表示当前没有可用配方。 */
    public record Progress(int burnRemaining, int burnTotal, int cookProgress, int cookTotal) {
        public Progress {
            burnRemaining = Math.max(0, burnRemaining);
            burnTotal = Math.max(0, burnTotal);
            cookProgress = Math.max(0, cookProgress);
            cookTotal = Math.max(0, cookTotal);
        }
    }

    private final World world;
    private final BlockPos position;
    private final Block block;
    private final WorkstationType type;
    private final Inventory primary;
    private final List<MenuSlotRole> roles;
    private final BlockEntity blockEntity;
    private final boolean persistent;
    private final Integer entityId;
    private ResourceLocation selectedStonecuttingResult;
    private int enchantingPlayerLevel;
    private List<EnchantmentOffer> enchantingOffers = List.of();
    private int selectedEnchantOffer = -1;
    private int anvilCost;

    private WorkstationMenu(
            World world,
            BlockPos position,
            Block block,
            WorkstationType type,
            Inventory primary,
            List<MenuSlotRole> roles,
            BlockEntity blockEntity,
            boolean persistent) {
        this(world, position, block, type, primary, roles, blockEntity, persistent, null);
    }

    private WorkstationMenu(
            World world,
            BlockPos position,
            Block block,
            WorkstationType type,
            Inventory primary,
            List<MenuSlotRole> roles,
            BlockEntity blockEntity,
            boolean persistent,
            Integer entityId) {
        this.world = world;
        this.position = position;
        this.block = block;
        this.type = type;
        this.primary = primary;
        this.roles = roles;
        this.blockEntity = blockEntity;
        this.persistent = persistent;
        this.entityId = entityId;
    }

    /** 包装一个实体的持久库存（箱子船、箱子矿车、箱子坐骑）。 */
    public static WorkstationMenu openEntity(
            World world, Inventory inventory, BlockPos position, int entityId) {
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(inventory, "inventory");
        Objects.requireNonNull(position, "position");
        if (entityId < 0) {
            throw new IllegalArgumentException("entityId must not be negative");
        }
        WorkstationType type = WorkstationType.GENERIC_CONTAINER;
        if (inventory.size() < 1 || inventory.size() > 256) {
            throw new MenuOpenException("Entity container is too large");
        }
        WorkstationMenu menu = new WorkstationMenu(
                world, position, null, type, inventory,
                type.rolesForSize(inventory.size()), null, true, entityId);
        menu.refresh();
        return menu;
    }

    public boolean isEntityContainer() {
        return entityId != null;
    }

    public int entityId() {
        return entityId == null ? -1 : entityId;
    }

    /** 该位置是否应打开工作站菜单（包括具有库存的通用方块实体容器）。 */
    public static boolean isWorkstationBlock(World world, BlockPos position) {
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(position, "position");
        BlockState state = world.getBlockState(position);
        ResourceLocation blockId = world.registries().registry(Registries.BLOCK)
                .keyOf(state.block())
                .map(RegistryKey::location)
                .orElse(null);
        if (blockId != null && WorkstationType.fromPath(blockId.path()).isPresent()) {
            return true;
        }
        BlockEntity blockEntity = world.getBlockEntity(position).orElse(null);
        return blockEntity != null && blockEntity.hasInventory();
    }

    /**
     * 解析并打开指定位置的菜单，不支持的工作站或缺少方块实体的容器会抛出
     * {@link MenuOpenException}，不会返回空菜单。
     */
    public static WorkstationMenu open(World world, BlockPos position) {
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(position, "position");
        BlockState state = world.getBlockState(position);
        Registry<Block> blocks = world.registries().registry(Registries.BLOCK);
        ResourceLocation blockId = blocks.keyOf(state.block()).map(RegistryKey::location).orElse(null);
        if (blockId == null) {
            throw new MenuOpenException("Block is not registered");
        }
        BlockEntity blockEntity = world.getBlockEntity(position).orElse(null);
        WorkstationType type = WorkstationType.fromPath(blockId.path()).orElse(null);
        if (type == null) {
            if (blockEntity != null && blockEntity.hasInventory()) {
                type = WorkstationType.GENERIC_CONTAINER;
            } else {
                throw new MenuOpenException("Block is not a workstation");
            }
        }
        Inventory primary;
        List<MenuSlotRole> roles;
        boolean persistent = type.persistentBlockEntity();
        if (type.hasDynamicSlots()) {
            if (blockEntity == null || !blockEntity.hasInventory()) {
                throw new MenuOpenException("Block entity is not a container");
            }
            Inventory inventory = blockEntity.inventoryOrThrow();
            if (inventory.size() < 1 || inventory.size() > 256) {
                throw new MenuOpenException("Container is too large");
            }
            primary = inventory;
            roles = type.rolesForSize(inventory.size());
        } else if (persistent) {
            if (blockEntity == null || !blockEntity.hasInventory()) {
                throw new MenuOpenException("Block entity is not a container");
            }
            Inventory inventory = blockEntity.inventoryOrThrow();
            if (inventory.size() != type.primarySlots()) {
                throw new MenuOpenException(
                        "Container has " + inventory.size() + " slots, expected " + type.primarySlots());
            }
            if (type.isFurnaceLike()) {
                if (!(blockEntity instanceof FurnaceBlockEntity furnace)) {
                    throw new MenuOpenException("Furnace block entity has an incompatible type");
                }
                type.cookingMethod().ifPresent(furnace::configureCookingMethod);
            }
            primary = inventory;
            roles = type.roles();
        } else {
            primary = new Inventory(type.primarySlots());
            roles = type.roles();
        }
        WorkstationMenu menu = new WorkstationMenu(
                world, position, state.block(), type, primary, roles, blockEntity, persistent);
        menu.refresh();
        return menu;
    }

    public World world() {
        return world;
    }

    public BlockPos position() {
        return position;
    }

    public WorkstationType type() {
        return type;
    }

    public Inventory inventory() {
        return primary;
    }

    public BlockEntity blockEntity() {
        return blockEntity;
    }

    public boolean persistent() {
        return persistent;
    }

    public int size() {
        return primary.size();
    }

    public List<MenuSlotRole> roles() {
        return roles;
    }

    public MenuSlotRole role(int slot) {
        return roles.get(slot);
    }

    public boolean isOutputSlot(int slot) {
        return roles.get(slot).isOutput();
    }

    public boolean isVirtualResultSlot(int slot) {
        return roles.get(slot).isVirtualResult();
    }

    /** 方块、方块实体或实体库存仍然是打开菜单时的对象。 */
    public boolean stillValid() {
        if (entityId != null) {
            return world.entity(entityId)
                    .filter(entity -> entity instanceof dev.modvoxel.engine.entity.EntityInventoryHolder holder
                            && holder.hasInventory() && holder.inventory() == primary)
                    .isPresent();
        }
        BlockState state = world.getBlockState(position);
        if (state.block() != block) {
            return false;
        }
        if (persistent && blockEntity != null) {
            return world.getBlockEntity(position).orElse(null) == blockEntity;
        }
        return true;
    }

    /** 输入槽位物品是否可以由菜单放置。 */
    public boolean canPlace(int slot, ItemStack stack) {
        Objects.requireNonNull(stack, "stack");
        if (slot < 0 || slot >= primary.size()) {
            return false;
        }
        if (stack.isEmpty()) {
            return true;
        }
        MenuSlotRole role = roles.get(slot);
        if (role.isOutput()) {
            return false;
        }
        return switch (role) {
            case FURNACE_INPUT -> world.recipes()
                    .findCooking(stack, type.cookingMethod().orElse(CookingMethod.SMELTING))
                    .isPresent();
            case FURNACE_FUEL -> stack.item().settings().fuelTicks() > 0;
            case STONECUTTER_INPUT -> !world.recipes().findStonecutting(stack).isEmpty();
            case GRINDSTONE_INPUT -> isGrindstoneInput(stack);
            case ANVIL_INPUT, ANVIL_MATERIAL -> isAnvilInput(stack);
            case SMITHING_TEMPLATE -> isSmithingTemplate(stack);
            case SMITHING_BASE -> !isSmithingTemplate(stack);
            case SMITHING_ADDITION -> !isSmithingTemplate(stack);
            case LOOM_BANNER -> isBanner(stack);
            case LOOM_DYE -> isDye(stack);
            case LOOM_PATTERN -> isBannerPattern(stack);
            case CARTOGRAPHY_MAP -> isMapItem(stack);
            case CARTOGRAPHY_MATERIAL -> isCartographyMaterial(stack);
            case FLETCHING_INPUT -> switch (slot) {
                case 0 -> pathOf(stack.item()).equals("flint");
                case 1 -> isStick(stack);
                case 2 -> pathOf(stack.item()).equals("feather");
                default -> false;
            };
            case LECTERN_BOOK -> pathOf(stack.item()).contains("book");
            case BREWING_INGREDIENT -> isBrewingIngredient(pathOf(stack.item()));
            case BREWING_POTION -> {
                String path = pathOf(stack.item());
                yield path.equals("potion") || path.equals("splash_potion")
                        || path.equals("lingering_potion");
            }
            case BREWING_FUEL -> pathOf(stack.item()).equals("blaze_powder");
            case ENCHANT_ITEM -> isEnchantable(stack);
            case ENCHANT_CATALYST -> pathOf(stack.item()).equals("lapis_lazuli");
            case CRAFT_GRID, GENERIC, CRAFT_RESULT, STONECUTTER_RESULT, GRINDSTONE_RESULT,
                    ANVIL_RESULT, SMITHING_RESULT, LOOM_RESULT, CARTOGRAPHY_RESULT,
                    FLETCHING_RESULT, FURNACE_OUTPUT, ENCHANT_RESULT -> true;
        };
    }

    /** 重新计算所有虚拟结果槽位；持久容器/熔炉输出由方块实体或点击逻辑维护。 */
    public void refresh() {
        switch (type) {
            case CRAFTING_TABLE -> refreshCrafting();
            case STONECUTTER -> refreshStonecutter();
            case GRINDSTONE -> refreshGrindstone();
            case ANVIL -> refreshAnvil();
            case SMITHING_TABLE -> refreshSmithing();
            case LOOM -> refreshLoom();
            case CARTOGRAPHY_TABLE -> refreshCartography();
            case FLETCHING_TABLE -> refreshFletching();
            case ENCHANTING_TABLE -> refreshEnchanting();
            default -> {
            }
        }
    }

    private void refreshCrafting() {
        CraftingGrid grid = new CraftingGrid(3, 3);
        for (int index = 0; index < 9; index++) {
            grid.set(index / 3, index % 3, primary.getStack(index));
        }
        CraftingResult result = world.recipes().find(grid).orElse(null);
        primary.setStack(9, result == null ? ItemStack.EMPTY : result.result());
    }

    private void refreshStonecutter() {
        ItemStack input = primary.getStack(0);
        List<StonecuttingResult> options = world.recipes().findStonecutting(input);
        if (options.isEmpty()) {
            selectedStonecuttingResult = null;
            primary.setStack(1, ItemStack.EMPTY);
            return;
        }
        boolean selectedStillValid = selectedStonecuttingResult != null
                && options.stream().anyMatch(option -> resultItemId(option).equals(selectedStonecuttingResult));
        if (!selectedStillValid) {
            selectedStonecuttingResult = resultItemId(options.get(0));
        }
        ItemStack result = options.stream()
                .filter(option -> resultItemId(option).equals(selectedStonecuttingResult))
                .map(StonecuttingResult::result)
                .findFirst()
                .orElse(ItemStack.EMPTY);
        primary.setStack(1, result);
    }

    private void refreshGrindstone() {
        ItemStack first = primary.getStack(0);
        ItemStack second = primary.getStack(1);
        ItemStack result = ItemStack.EMPTY;
        if (!first.isEmpty() && !second.isEmpty()) {
            if (first.item() == second.item() && first.item().maxDamage() > 0) {
                int max = first.item().maxDamage();
                int remaining = (max - first.damage()) + (max - second.damage()) + Math.max(1, max / 20);
                int damage = Math.max(0, max - remaining);
                result = stripEnchantments(first.withDamage(damage));
            }
        } else if (!first.isEmpty() || !second.isEmpty()) {
            ItemStack only = first.isEmpty() ? second : first;
            if (only.hasComponent(DataComponents.ENCHANTMENTS)) {
                result = only.withoutComponent(DataComponents.ENCHANTMENTS);
            }
        }
        primary.setStack(2, result);
    }

    private void refreshAnvil() {
        ItemStack target = primary.getStack(0);
        ItemStack material = primary.getStack(1);
        ItemStack result = ItemStack.EMPTY;
        anvilCost = 0;
        if (!target.isEmpty() && !material.isEmpty()) {
            EnchantmentRuntime.AnvilResult merged = EnchantmentRuntime.anvilMerge(
                    world, target, material);
            result = merged.result();
            if (!result.isEmpty()) {
                if (!result.hasComponent(DataComponents.CUSTOM_NAME)
                        && material.hasComponent(DataComponents.CUSTOM_NAME)) {
                    result = result.withComponent(DataComponents.CUSTOM_NAME,
                            material.getComponent(DataComponents.CUSTOM_NAME).orElseThrow());
                }
                anvilCost = merged.cost();
            }
        }
        primary.setStack(2, result);
    }

    private static final java.util.Set<String> BREWING_INGREDIENTS = java.util.Set.of(
            "nether_wart", "redstone", "glowstone_dust", "fermented_spider_eye", "gunpowder",
            "dragon_breath", "arrow", "sugar", "rabbit_foot", "glistering_melon_slice",
            "spider_eye", "ghast_tear", "blaze_powder", "magma_cream", "pufferfish",
            "golden_carrot", "turtle_helmet", "phantom_membrane", "breeze_rod", "cobweb",
            "slime_block", "stone", "ice_ball");

    private static boolean isBrewingIngredient(String path) {
        return BREWING_INGREDIENTS.contains(path);
    }

    private boolean isEnchantable(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        String path = pathOf(stack.item());
        return stack.item().maxDamage() > 0 || path.equals("book")
                || path.equals("enchanted_book");
    }

    /** 设置当前玩家的附魔等级并刷新附魔台候选。 */
    public void setEnchantingLevel(int level) {
        int clamped = Math.max(0, Math.min(255, level));
        if (clamped != enchantingPlayerLevel) {
            enchantingPlayerLevel = clamped;
            refresh();
        }
    }

    private void refreshEnchanting() {
        if (type != WorkstationType.ENCHANTING_TABLE) {
            return;
        }
        ItemStack item = primary.getStack(0);
        ItemStack lapis = primary.getStack(1);
        List<EnchantmentOffer> next = isEnchantable(item) && !lapis.isEmpty()
                && pathOf(lapis.item()).equals("lapis_lazuli")
                ? EnchantmentRuntime.offers(world, item, enchantingPlayerLevel)
                : List.of();
        enchantingOffers = next;
        if (selectedEnchantOffer < 0 || selectedEnchantOffer >= next.size()) {
            selectedEnchantOffer = -1;
        }
        ItemStack result = ItemStack.EMPTY;
        if (selectedEnchantOffer >= 0 && !item.isEmpty() && !lapis.isEmpty()) {
            EnchantmentOffer offer = next.get(selectedEnchantOffer);
            try {
                result = EnchantmentRuntime.withEnchantment(
                        world, item.withCount(1), offer.enchantment(), offer.level());
                if (pathOf(item.item()).equals("book")) {
                    Item enchantedBook = findItemByPath("enchanted_book").orElse(null);
                    if (enchantedBook != null) {
                        result = ItemStack.of(enchantedBook, 1, result.components());
                    }
                }
            } catch (IllegalArgumentException ignored) {
                result = ItemStack.EMPTY;
                selectedEnchantOffer = -1;
            }
        }
        primary.setStack(2, result);
    }

    public List<EnchantmentOffer> enchantingOffers() {
        return enchantingOffers;
    }

    public int selectedEnchantOffer() {
        return selectedEnchantOffer;
    }

    public int enchantingCost() {
        if (selectedEnchantOffer < 0 || selectedEnchantOffer >= enchantingOffers.size()) {
            return 0;
        }
        return enchantingOffers.get(selectedEnchantOffer).cost();
    }

    /** 选择附魔台候选；索引无效时返回 false 且不改变选择。 */
    public boolean selectEnchantOffer(int index) {
        if (type != WorkstationType.ENCHANTING_TABLE) {
            return false;
        }
        refresh();
        if (index < 0 || index >= enchantingOffers.size()) {
            return false;
        }
        selectedEnchantOffer = index;
        refresh();
        return selectedEnchantOffer == index;
    }

    /** 取走某个虚拟结果槽位需要扣除的玩家经验等级。 */
    public int resultExperienceCost(int slotIndex) {
        if (slotIndex < 0 || slotIndex >= primary.size()) {
            return 0;
        }
        if (type == WorkstationType.ENCHANTING_TABLE && slotIndex == 2
                && !primary.getStack(2).isEmpty()) {
            return enchantingCost();
        }
        if (type == WorkstationType.ANVIL && slotIndex == 2
                && !primary.getStack(2).isEmpty()) {
            return anvilCost;
        }
        return 0;
    }

    /** 酿造台当前进度；非酿造台返回零。 */
    public Progress brewingProgress() {
        if (blockEntity instanceof BrewingStandBlockEntity brewing) {
            return new Progress(0, 0, brewing.brewTimeRemaining(), brewing.brewTimeTotal());
        }
        return new Progress(0, 0, 0, 0);
    }

    private void refreshSmithing() {
        ItemStack template = primary.getStack(0);
        ItemStack base = primary.getStack(1);
        ItemStack addition = primary.getStack(2);
        ItemStack result = ItemStack.EMPTY;
        if (!template.isEmpty() && !base.isEmpty() && !addition.isEmpty()
                && isSmithingTemplate(template)) {
            String templatePath = pathOf(template.item());
            String basePath = pathOf(base.item());
            String additionPath = pathOf(addition.item());
            if (templatePath.equals("netherite_upgrade_smithing_template")) {
                if (additionPath.equals("netherite_ingot") && basePath.startsWith("diamond_")) {
                    String targetPath = "netherite_" + basePath.substring("diamond_".length());
                    Item targetItem = findItemByPath(targetPath).orElse(null);
                    if (targetItem != null) {
                        result = ItemStack.of(targetItem, 1, base.components());
                    }
                }
            } else {
                if (base.item().settings().equipmentSlot()
                        .map(EquipmentSlot::isArmorSlot).orElse(false)) {
                    String templateId = itemId(template.item()).toString();
                    String materialId = itemId(addition.item()).toString();
                    Map<String, DataComponentValue> custom = customDataEntries(base);
                    custom.put("trim_pattern", new DataComponentValue.StringValue(templateId));
                    custom.put("trim_material", new DataComponentValue.StringValue(materialId));
                    result = base.withCount(1).withComponent(
                            DataComponents.CUSTOM_DATA, new DataComponentValue.MapValue(custom));
                }
            }
        }
        primary.setStack(3, result);
    }

    private void refreshLoom() {
        ItemStack banner = primary.getStack(0);
        ItemStack dye = primary.getStack(1);
        ItemStack pattern = primary.getStack(2);
        ItemStack result = ItemStack.EMPTY;
        if (!banner.isEmpty() && !dye.isEmpty() && !pattern.isEmpty()
                && isBanner(banner) && isDye(dye) && isBannerPattern(pattern)) {
            Map<String, DataComponentValue> custom = customDataEntries(banner);
            List<DataComponentValue> patterns = new ArrayList<>();
            DataComponentValue existing = custom.get("patterns");
            if (existing instanceof DataComponentValue.ListValue list) {
                patterns.addAll(list.value());
            }
            if (patterns.size() < 20) {
                Map<String, DataComponentValue> entry = new LinkedHashMap<>();
                entry.put("pattern", new DataComponentValue.StringValue(itemId(pattern.item()).toString()));
                entry.put("color", new DataComponentValue.StringValue(itemId(dye.item()).toString()));
                patterns.add(new DataComponentValue.MapValue(entry));
                custom.put("patterns", new DataComponentValue.ListValue(patterns));
                result = banner.withCount(1).withComponent(
                        DataComponents.CUSTOM_DATA, new DataComponentValue.MapValue(custom));
            }
        }
        primary.setStack(3, result);
    }

    private void refreshCartography() {
        ItemStack map = primary.getStack(0);
        ItemStack material = primary.getStack(1);
        ItemStack result = ItemStack.EMPTY;
        if (!map.isEmpty() && !material.isEmpty() && isMapItem(map) && isCartographyMaterial(material)) {
            String materialPath = pathOf(material.item());
            Map<String, DataComponentValue> custom = customDataEntries(map);
            boolean changed = false;
            if (materialPath.contains("glass_pane")) {
                if (!custom.containsKey("locked")) {
                    custom.put("locked", new DataComponentValue.BooleanValue(true));
                    changed = true;
                }
            } else if (materialPath.equals("paper")) {
                int scale = custom.get("scale") instanceof DataComponentValue.IntValue value
                        ? value.value() : 0;
                if (scale < 4) {
                    custom.put("scale", new DataComponentValue.IntValue(scale + 1));
                    changed = true;
                }
            }
            if (changed) {
                ResourceLocation mapId = map.getComponent(DataComponents.MAP_ID)
                        .orElseGet(() -> itemId(map.item()));
                result = map.withCount(1)
                        .withComponent(DataComponents.MAP_ID, mapId)
                        .withComponent(DataComponents.CUSTOM_DATA,
                                new DataComponentValue.MapValue(custom));
            }
        }
        primary.setStack(2, result);
    }

    private void refreshFletching() {
        ItemStack flint = primary.getStack(0);
        ItemStack stick = primary.getStack(1);
        ItemStack feather = primary.getStack(2);
        ItemStack result = ItemStack.EMPTY;
        if (!flint.isEmpty() && !stick.isEmpty() && !feather.isEmpty()
                && pathOf(flint.item()).equals("flint")
                && isStick(stick)
                && pathOf(feather.item()).equals("feather")) {
            Item arrow = findItemByPath("arrow").orElse(null);
            if (arrow != null) {
                result = ItemStack.of(arrow, Math.min(4, arrow.maxStackSize()));
            }
        }
        primary.setStack(3, result);
    }

    /** 消耗一次虚拟结果所需的输入，并刷新结果槽位。 */
    public void consumeVirtualResult(int resultSlot) {
        switch (type) {
            case CRAFTING_TABLE -> {
                if (resultSlot != 9) {
                    return;
                }
                for (int slot = 0; slot < 9; slot++) {
                    consumeOne(slot);
                }
            }
            case STONECUTTER -> {
                if (resultSlot != 1) {
                    return;
                }
                consumeOne(0);
            }
            case GRINDSTONE -> {
                if (resultSlot != 2) {
                    return;
                }
                consumeOne(0);
                consumeOne(1);
            }
            case ANVIL -> {
                if (resultSlot != 2) {
                    return;
                }
                consumeOne(0);
                consumeOne(1);
            }
            case SMITHING_TABLE -> {
                if (resultSlot != 3) {
                    return;
                }
                consumeOne(0);
                consumeOne(1);
                consumeOne(2);
            }
            case LOOM -> {
                if (resultSlot != 3) {
                    return;
                }
                consumeOne(0);
                consumeOne(1);
                consumeOne(2);
            }
            case CARTOGRAPHY_TABLE -> {
                if (resultSlot != 2) {
                    return;
                }
                consumeOne(0);
                consumeOne(1);
            }
            case FLETCHING_TABLE -> {
                if (resultSlot != 3) {
                    return;
                }
                consumeOne(0);
                consumeOne(1);
                consumeOne(2);
            }
            case ENCHANTING_TABLE -> {
                if (resultSlot != 2) {
                    return;
                }
                consumeOne(0);
                if (!primary.getStack(1).isEmpty()
                        && pathOf(primary.getStack(1).item()).equals("lapis_lazuli")) {
                    consumeOne(1);
                }
                selectedEnchantOffer = -1;
            }
            default -> {
                return;
            }
        }
        refresh();
    }

    private void consumeOne(int slot) {
        ItemStack stack = primary.getStack(slot);
        if (!stack.isEmpty()) {
            primary.setStack(slot, stack.shrink(1));
        }
    }

    /** 关闭虚拟菜单时把非结果槽位退回玩家，返回无法放入的物品。 */
    public List<ItemStack> drainTransientContents(Inventory player) {
        Objects.requireNonNull(player, "player");
        if (persistent) {
            return List.of();
        }
        List<ItemStack> overflow = new ArrayList<>();
        for (int slot = 0; slot < primary.size(); slot++) {
            if (roles.get(slot).isOutput()) {
                continue;
            }
            ItemStack stack = primary.getStack(slot);
            if (stack.isEmpty()) {
                continue;
            }
            primary.setStack(slot, ItemStack.EMPTY);
            ItemStack remainder = player.insert(stack);
            if (!remainder.isEmpty()) {
                overflow.add(remainder);
            }
        }
        return List.copyOf(overflow);
    }

    /** 返回当前输入可选的切石结果，按配方 id 确定性排序。 */
    public List<StonecuttingResult> stonecuttingOptions() {
        return world.recipes().findStonecutting(primary.getStack(0));
    }

    public Optional<ResourceLocation> selectedStonecuttingResult() {
        return Optional.ofNullable(selectedStonecuttingResult);
    }

    /** 选择切石结果；只有当前输入实际支持的物品 id 才能被选中。 */
    public boolean selectStonecuttingResult(ResourceLocation resultItem) {
        Objects.requireNonNull(resultItem, "resultItem");
        if (type != WorkstationType.STONECUTTER) {
            return false;
        }
        if (world.recipes().findStonecutting(primary.getStack(0), resultItem).isEmpty()) {
            return false;
        }
        selectedStonecuttingResult = resultItem;
        refresh();
        return true;
    }

    /** 熔炉系列当前燃烧/烹饪进度；非熔炉菜单返回全零。 */
    public Progress progress() {
        if (!type.isFurnaceLike() || !(blockEntity instanceof FurnaceBlockEntity furnace)) {
            return new Progress(0, 0, 0, 0);
        }
        int cookTotal = furnace.cookTicks(world);
        return new Progress(
                furnace.burnTimeRemaining(), furnace.burnTimeTotal(),
                furnace.cookProgress(), cookTotal);
    }

    private Optional<Item> findItemByPath(String path) {
        Registry<Item> items = world.registries().registry(Registries.ITEM);
        return items.locations().stream()
                .sorted()
                .filter(location -> location.path().equals(path))
                .findFirst()
                .flatMap(items::get);
    }

    private ResourceLocation resultItemId(StonecuttingResult result) {
        return itemId(result.result().item());
    }

    private ResourceLocation itemId(Item item) {
        Registry<Item> items = world.registries().registry(Registries.ITEM);
        return items.keyOf(item)
                .map(key -> key.location())
                .orElseThrow(() -> new IllegalStateException("Unregistered item in workstation menu"));
    }

    private String pathOf(Item item) {
        return itemId(item).path();
    }

    private boolean isGrindstoneInput(ItemStack stack) {
        return stack.item().maxDamage() > 0 || stack.hasComponent(DataComponents.ENCHANTMENTS);
    }

    private boolean isAnvilInput(ItemStack stack) {
        return stack.item().maxDamage() > 0
                || stack.hasComponent(DataComponents.ENCHANTMENTS)
                || pathOf(stack.item()).contains("enchanted_book");
    }

    private boolean isSmithingTemplate(ItemStack stack) {
        return pathOf(stack.item()).endsWith("_smithing_template");
    }

    private boolean isBanner(ItemStack stack) {
        String path = pathOf(stack.item());
        return path.equals("banner") || path.endsWith("_banner");
    }

    private boolean isDye(ItemStack stack) {
        TagKey<Item> dyes = TagKey.of(Registries.ITEM, ResourceLocation.of("modvoxel.base", "dyes"));
        RegistryKey<Item> key = world.registries().registry(Registries.ITEM).keyOf(stack.item()).orElse(null);
        return pathOf(stack.item()).endsWith("_dye")
                || key != null && world.registries().tags().isTagged(dyes, key);
    }

    private boolean isBannerPattern(ItemStack stack) {
        return pathOf(stack.item()).endsWith("_banner_pattern");
    }

    private boolean isMapItem(ItemStack stack) {
        String path = pathOf(stack.item());
        return path.equals("map") || path.equals("filled_map") || path.endsWith("_map");
    }

    private boolean isCartographyMaterial(ItemStack stack) {
        String path = pathOf(stack.item());
        return path.equals("paper") || path.equals("map") || path.contains("glass_pane");
    }

    private boolean isStick(ItemStack stack) {
        TagKey<Item> sticks = TagKey.of(Registries.ITEM, ResourceLocation.of("modvoxel.base", "sticks"));
        RegistryKey<Item> key = world.registries().registry(Registries.ITEM).keyOf(stack.item()).orElse(null);
        return pathOf(stack.item()).equals("stick")
                || key != null && world.registries().tags().isTagged(sticks, key);
    }

    private ItemStack stripEnchantments(ItemStack stack) {
        return stack.hasComponent(DataComponents.ENCHANTMENTS)
                ? stack.withoutComponent(DataComponents.ENCHANTMENTS)
                : stack;
    }

    private Map<String, DataComponentValue> customDataEntries(ItemStack stack) {
        Map<String, DataComponentValue> entries = new LinkedHashMap<>();
        stack.getComponent(DataComponents.CUSTOM_DATA)
                .ifPresent(map -> entries.putAll(map.value()));
        return entries;
    }
}
