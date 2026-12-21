package dev.modvoxel.engine.menu;

/**
 * 工作站菜单主槽位的语义角色。角色决定物品能否放入、是否作为输出只读槽位，
 * 以及快速移动和关闭回写时的处理方式。
 */
public enum MenuSlotRole {
    GENERIC(false, false),
    FURNACE_INPUT(false, false),
    FURNACE_FUEL(false, false),
    FURNACE_OUTPUT(true, false),
    CRAFT_GRID(false, false),
    CRAFT_RESULT(true, true),
    STONECUTTER_INPUT(false, false),
    STONECUTTER_RESULT(true, true),
    GRINDSTONE_INPUT(false, false),
    GRINDSTONE_RESULT(true, true),
    ANVIL_INPUT(false, false),
    ANVIL_MATERIAL(false, false),
    ANVIL_RESULT(true, true),
    SMITHING_TEMPLATE(false, false),
    SMITHING_BASE(false, false),
    SMITHING_ADDITION(false, false),
    SMITHING_RESULT(true, true),
    LOOM_BANNER(false, false),
    LOOM_DYE(false, false),
    LOOM_PATTERN(false, false),
    LOOM_RESULT(true, true),
    CARTOGRAPHY_MAP(false, false),
    CARTOGRAPHY_MATERIAL(false, false),
    CARTOGRAPHY_RESULT(true, true),
    FLETCHING_INPUT(false, false),
    FLETCHING_RESULT(true, true),
    BREWING_INGREDIENT(false, false),
    BREWING_POTION(false, false),
    BREWING_FUEL(false, false),
    ENCHANT_ITEM(false, false),
    ENCHANT_CATALYST(false, false),
    ENCHANT_RESULT(true, true),
    LECTERN_BOOK(false, false);

    private final boolean output;
    private final boolean virtualResult;

    MenuSlotRole(boolean output, boolean virtualResult) {
        this.output = output;
        this.virtualResult = virtualResult;
    }

    /** 该角色是否是不允许放入物品的结果/输出槽位。 */
    public boolean isOutput() {
        return output;
    }

    /** 该角色是否是由配方/菜单计算出的虚拟结果槽位，取走时需要消耗输入。 */
    public boolean isVirtualResult() {
        return virtualResult;
    }
}
