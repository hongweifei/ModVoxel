package dev.modvoxel.client.ui.internal.inventory;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.EquipmentSlot;
import dev.modvoxel.api.content.Item;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.client.ui.InventoryScreen;
import dev.modvoxel.client.ui.InventoryScreen.SlotTarget;
import dev.modvoxel.client.ui.UiItemIcons;
import dev.modvoxel.client.ui.UiNames;
import dev.modvoxel.client.ui.UiStrings;

import java.util.Locale;

/** 本地化的物品名称、工具提示、描述和库存界面的稳定槽位 ID。 */
public final class InventoryItemSupport {

    private InventoryItemSupport() {
    }

    public static String itemName(InventoryScreen model, Item item, UiStrings strings) {
        return UiNames.display(model.itemId(item), strings.languageCode());
    }

    public static String tooltip(InventoryScreen model, ItemStack stack, UiStrings strings) {
        return tooltip(stack, model.itemId(stack.item()), strings);
    }

    public static String tooltip(ItemStack stack, ResourceLocation itemId, UiStrings strings) {
        Item item = stack.item();
        StringBuilder builder = new StringBuilder();
        UiItemIcons.Rarity rarity = UiItemIcons.rarity(stack, itemId);
        builder.append(strings.text("rarity." + rarity.name().toLowerCase(Locale.ROOT))).append("\n");
        builder.append(strings.format("inv.tooltip.count", stack.count(), stack.maxStackSize()));
        if (item.isDamageable() && item.maxDamage() > 0) {
            builder.append(" \u00b7 ")
                    .append(strings.format("inv.tooltip.durability", item.maxDamage() - stack.damage(),
                            item.maxDamage()));
        }
        String description = description(item, strings);
        if (!description.isEmpty()) {
            builder.append("\n").append(description);
        }
        ResourceLocation placeable = item.settings().placeableBlock().orElse(null);
        if (placeable != null) {
            builder.append("\n").append(strings.format("inv.tooltip.placeable",
                    UiNames.display(placeable, strings.languageCode())));
        }
        return builder.toString();
    }

    public static String description(Item item, UiStrings strings) {
        if (item.settings().armorPoints() > 0) {
            return strings.format("inv.desc.armor", item.settings().armorPoints(),
                    String.format(Locale.ROOT, "%.1f", item.settings().armorToughness()));
        }
        if (item.isDamageable()) {
            return strings.format("inv.desc.tool", item.maxDamage());
        }
        if (item.settings().fuelTicks() > 0) {
            return strings.format("inv.desc.fuel", item.settings().fuelTicks());
        }
        if (item.settings().nutrition() > 0) {
            return strings.format("inv.desc.food", item.settings().nutrition());
        }
        if (item.settings().placeableBlock().isPresent()) {
            return strings.text("inv.desc.block");
        }
        return "";
    }

    public static String slotId(SlotTarget target) {
        return "slot." + target.kind().name().toLowerCase(Locale.ROOT) + "." + target.index();
    }

    public static String equipmentKey(EquipmentSlot slot) {
        return switch (slot) {
            case HEAD -> "inv.equipment.head";
            case CHEST -> "inv.equipment.chest";
            case LEGS -> "inv.equipment.legs";
            case FEET -> "inv.equipment.feet";
            case OFF_HAND -> "inv.equipment.offhand";
            default -> "inv.equipment.offhand";
        };
    }

    public static String equipmentGlyph(EquipmentSlot slot) {
        return switch (slot) {
            case HEAD -> "H";
            case CHEST -> "C";
            case LEGS -> "L";
            case FEET -> "F";
            default -> "O";
        };
    }
}
