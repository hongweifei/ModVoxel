package dev.modvoxel.engine.menu;

import dev.modvoxel.api.content.CookingMethod;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * 可通过方块路径解析出的工作站菜单类型。工作站的槽位布局与配方处理均按确定性顺序定义，
 * 不依赖命名空间，因此任何模组使用相同方块路径都能获得一致的菜单行为。
 */
public enum WorkstationType {
    CHEST("container.chest", 0, true, null, List.of()),
    FURNACE("container.furnace", 3, true, CookingMethod.SMELTING, List.of(
            MenuSlotRole.FURNACE_INPUT, MenuSlotRole.FURNACE_FUEL, MenuSlotRole.FURNACE_OUTPUT)),
    BLAST_FURNACE("container.furnace", 3, true, CookingMethod.BLASTING, List.of(
            MenuSlotRole.FURNACE_INPUT, MenuSlotRole.FURNACE_FUEL, MenuSlotRole.FURNACE_OUTPUT)),
    SMOKER("container.furnace", 3, true, CookingMethod.SMOKING, List.of(
            MenuSlotRole.FURNACE_INPUT, MenuSlotRole.FURNACE_FUEL, MenuSlotRole.FURNACE_OUTPUT)),
    CRAFTING_TABLE("container.title", 10, false, null, List.of(
            MenuSlotRole.CRAFT_GRID, MenuSlotRole.CRAFT_GRID, MenuSlotRole.CRAFT_GRID,
            MenuSlotRole.CRAFT_GRID, MenuSlotRole.CRAFT_GRID, MenuSlotRole.CRAFT_GRID,
            MenuSlotRole.CRAFT_GRID, MenuSlotRole.CRAFT_GRID, MenuSlotRole.CRAFT_GRID,
            MenuSlotRole.CRAFT_RESULT)),
    STONECUTTER("container.title", 2, false, null, List.of(
            MenuSlotRole.STONECUTTER_INPUT, MenuSlotRole.STONECUTTER_RESULT)),
    GRINDSTONE("container.title", 3, false, null, List.of(
            MenuSlotRole.GRINDSTONE_INPUT, MenuSlotRole.GRINDSTONE_INPUT,
            MenuSlotRole.GRINDSTONE_RESULT)),
    ANVIL("container.title", 3, false, null, List.of(
            MenuSlotRole.ANVIL_INPUT, MenuSlotRole.ANVIL_MATERIAL, MenuSlotRole.ANVIL_RESULT)),
    SMITHING_TABLE("container.title", 4, false, null, List.of(
            MenuSlotRole.SMITHING_TEMPLATE, MenuSlotRole.SMITHING_BASE,
            MenuSlotRole.SMITHING_ADDITION, MenuSlotRole.SMITHING_RESULT)),
    LOOM("container.title", 4, false, null, List.of(
            MenuSlotRole.LOOM_BANNER, MenuSlotRole.LOOM_DYE,
            MenuSlotRole.LOOM_PATTERN, MenuSlotRole.LOOM_RESULT)),
    CARTOGRAPHY_TABLE("container.title", 3, false, null, List.of(
            MenuSlotRole.CARTOGRAPHY_MAP, MenuSlotRole.CARTOGRAPHY_MATERIAL,
            MenuSlotRole.CARTOGRAPHY_RESULT)),
    FLETCHING_TABLE("container.title", 4, false, null, List.of(
            MenuSlotRole.FLETCHING_INPUT, MenuSlotRole.FLETCHING_INPUT,
            MenuSlotRole.FLETCHING_INPUT, MenuSlotRole.FLETCHING_RESULT)),
    BREWING_STAND("container.title", 5, true, null, List.of(
            MenuSlotRole.BREWING_INGREDIENT, MenuSlotRole.BREWING_POTION,
            MenuSlotRole.BREWING_POTION, MenuSlotRole.BREWING_POTION, MenuSlotRole.BREWING_FUEL)),
    ENCHANTING_TABLE("container.title", 3, false, null, List.of(
            MenuSlotRole.ENCHANT_ITEM, MenuSlotRole.ENCHANT_CATALYST,
            MenuSlotRole.ENCHANT_RESULT)),
    LECTERN("container.title", 1, false, null, List.of(MenuSlotRole.LECTERN_BOOK)),
    GENERIC_CONTAINER("container.title", 0, true, null, List.of());

    private final String titleKey;
    private final int primarySlots;
    private final boolean persistentBlockEntity;
    private final CookingMethod cookingMethod;
    private final List<MenuSlotRole> roles;

    WorkstationType(
            String titleKey,
            int primarySlots,
            boolean persistentBlockEntity,
            CookingMethod cookingMethod,
            List<MenuSlotRole> roles) {
        this.titleKey = titleKey;
        this.primarySlots = primarySlots;
        this.persistentBlockEntity = persistentBlockEntity;
        this.cookingMethod = cookingMethod;
        this.roles = Collections.unmodifiableList(new ArrayList<>(roles));
    }

    public String titleKey() {
        return titleKey;
    }

    /** 主菜单槽位数量；动态槽位类型由方块实体库存大小决定。 */
    public int primarySlots() {
        return primarySlots;
    }

    public boolean hasDynamicSlots() {
        return primarySlots == 0;
    }

    public boolean persistentBlockEntity() {
        return persistentBlockEntity;
    }

    public Optional<CookingMethod> cookingMethod() {
        return Optional.ofNullable(cookingMethod);
    }

    public List<MenuSlotRole> roles() {
        return roles;
    }

    public boolean isFurnaceLike() {
        return cookingMethod != null;
    }

    public boolean isUnsupportedWorkstation() {
        return false;
    }

    /**
     * 按方块路径解析菜单类型。箱子/木桶/潜影盒/末影箱等容器统一映射为 {@link #CHEST}；
     * 未识别的路径返回空，由调用方判断是否回退为通用方块实体容器。
     */
    public static Optional<WorkstationType> fromPath(String path) {
        if (path == null || path.isEmpty()) {
            return Optional.empty();
        }
        String normalized = path.toLowerCase(Locale.ROOT);
        if (normalized.equals("blast_furnace") || normalized.endsWith("_blast_furnace")) {
            return Optional.of(BLAST_FURNACE);
        }
        if (normalized.equals("smoker") || normalized.endsWith("_smoker")) {
            return Optional.of(SMOKER);
        }
        if (normalized.equals("furnace") || normalized.endsWith("_furnace")) {
            return Optional.of(FURNACE);
        }
        if (normalized.equals("crafting_table") || normalized.endsWith("_crafting_table")
                || normalized.equals("crafter") || normalized.equals("crafter_3x3")) {
            return Optional.of(CRAFTING_TABLE);
        }
        if (normalized.equals("stonecutter") || normalized.endsWith("_stonecutter")) {
            return Optional.of(STONECUTTER);
        }
        if (normalized.equals("grindstone") || normalized.endsWith("_grindstone")) {
            return Optional.of(GRINDSTONE);
        }
        if (normalized.equals("anvil") || normalized.equals("chipped_anvil")
                || normalized.equals("damaged_anvil") || normalized.endsWith("_anvil")) {
            return Optional.of(ANVIL);
        }
        if (normalized.equals("smithing_table") || normalized.endsWith("_smithing_table")) {
            return Optional.of(SMITHING_TABLE);
        }
        if (normalized.equals("loom") || normalized.endsWith("_loom")) {
            return Optional.of(LOOM);
        }
        if (normalized.equals("cartography_table") || normalized.endsWith("_cartography_table")) {
            return Optional.of(CARTOGRAPHY_TABLE);
        }
        if (normalized.equals("fletching_table") || normalized.endsWith("_fletching_table")) {
            return Optional.of(FLETCHING_TABLE);
        }
        if (normalized.equals("brewing_stand") || normalized.endsWith("_brewing_stand")) {
            return Optional.of(BREWING_STAND);
        }
        if (normalized.equals("enchanting_table") || normalized.endsWith("_enchanting_table")) {
            return Optional.of(ENCHANTING_TABLE);
        }
        if (normalized.equals("lectern") || normalized.endsWith("_lectern")) {
            return Optional.of(LECTERN);
        }
        if (normalized.contains("chest") || normalized.equals("barrel")
                || normalized.contains("shulker_box")) {
            return Optional.of(CHEST);
        }
        return Optional.empty();
    }

    /** 菜单槽位角色列表；动态库存类型返回指定大小的通用槽位。 */
    public List<MenuSlotRole> rolesForSize(int size) {
        if (!hasDynamicSlots()) {
            if (size != roles.size()) {
                throw new IllegalArgumentException(
                        "Menu " + name() + " requires " + roles.size() + " primary slots, got " + size);
            }
            return roles;
        }
        if (size < 1 || size > 256) {
            throw new IllegalArgumentException("Container slot count must be in [1, 256], got " + size);
        }
        List<MenuSlotRole> dynamic = new ArrayList<>(size);
        for (int index = 0; index < size; index++) {
            dynamic.add(MenuSlotRole.GENERIC);
        }
        return Collections.unmodifiableList(dynamic);
    }
}
