package dev.modvoxel.client.ui.internal.inventory;

import dev.modvoxel.api.content.EquipmentSlot;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.client.text.TextAlignment;
import dev.modvoxel.client.ui.InventoryScreen;
import dev.modvoxel.client.ui.InventoryScreen.SlotTarget;
import dev.modvoxel.client.ui.UiAlign;
import dev.modvoxel.client.ui.UiColumn;
import dev.modvoxel.client.ui.UiGlyph;
import dev.modvoxel.client.ui.UiGrid;
import dev.modvoxel.client.ui.UiIcon;
import dev.modvoxel.client.ui.UiItemIcons;
import dev.modvoxel.client.ui.UiLabel;
import dev.modvoxel.client.ui.UiNode;
import dev.modvoxel.client.ui.UiPanel;
import dev.modvoxel.client.ui.UiRow;
import dev.modvoxel.client.ui.UiStrings;
import dev.modvoxel.client.ui.UiTextRole;
import dev.modvoxel.client.ui.UiTheme;
import dev.modvoxel.client.ui.UiTone;
import dev.modvoxel.client.ui.widget.UiGlyphNode;
import dev.modvoxel.client.world.ProceduralAtlas;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** 装备选项卡：装备好的纸娃娃、盔甲/副手槽位、统计卡和存储/快捷栏网格。 */
public final class InventoryEquipmentTab {

    private InventoryEquipmentTab() {
    }

    public static void build(UiColumn content, InventoryScreen model, ProceduralAtlas atlas, UiStrings strings,
            UiTheme theme, boolean compact, float contentWidth, InventorySlotFactory slots) {
        float equipmentSlot = compact ? 44.0f : 48.0f;
        List<UiIcon> armorIcons = new ArrayList<>(InventoryScreen.EQUIPMENT_ORDER.size());
        int armorPoints = 0;
        double toughness = 0.0;
        int equipped = 0;
        for (int index = 0; index < InventoryScreen.EQUIPMENT_ORDER.size(); index++) {
            ItemStack stack = model.slotStack(SlotTarget.equipment(index));
            UiIcon icon = stack.isEmpty() ? null : UiItemIcons.icon(stack, atlas, model.itemId(stack.item()));
            armorIcons.add(icon);
            if (!stack.isEmpty()) {
                equipped++;
                armorPoints += stack.item().settings().armorPoints();
                toughness += stack.item().settings().armorToughness();
            }
        }
        float topGap = compact ? theme.spacing().xs() : theme.spacing().sm();
        UiRow top = new UiRow(topGap).crossAlign(UiAlign.START).wrap(true);
        UiPanel previewCard = new UiPanel(UiPanel.Surface.SUNKEN).border(true).radius(UiPanel.Radius.MD)
                .padding(theme.spacing().sm()).gap(theme.spacing().xs()).crossAlign(UiAlign.CENTER);
        previewCard.width(compact ? 124.0f : 170.0f);
        previewCard.add(new UiLabel(strings.text("inv.preview.title"), UiTextRole.CAPTION).tone(UiTone.ACCENT)
                .singleLine());
        InventoryCharacterPreview preview = new InventoryCharacterPreview(armorIcons);
        preview.size(compact ? 104.0f : 136.0f, compact ? 112.0f : 160.0f);
        previewCard.add(preview);
        top.add(previewCard);

        float tileWidth = compact ? 64.0f : 76.0f;
        float tileGap = compact ? theme.spacing().xs() : theme.spacing().sm();
        float equipmentCardWidth = tileWidth * InventoryScreen.EQUIPMENT_ORDER.size()
                + tileGap * (InventoryScreen.EQUIPMENT_ORDER.size() - 1) + theme.spacing().sm() * 2.0f;
        UiPanel equipmentCard = new UiPanel(UiPanel.Surface.SUNKEN).border(true).radius(UiPanel.Radius.MD)
                .padding(theme.spacing().sm()).gap(theme.spacing().xs()).crossAlign(UiAlign.START);
        equipmentCard.width(equipmentCardWidth);
        equipmentCard.add(new UiLabel(strings.text("inv.equipment"), UiTextRole.CAPTION).tone(UiTone.ACCENT)
                .singleLine());
        UiRow tiles = new UiRow(tileGap).crossAlign(UiAlign.START);
        for (int index = 0; index < InventoryScreen.EQUIPMENT_ORDER.size(); index++) {
            EquipmentSlot slot = InventoryScreen.EQUIPMENT_ORDER.get(index);
            String label = strings.text(InventoryItemSupport.equipmentKey(slot));
            SlotTarget target = SlotTarget.equipment(index);
            UiPanel tile = new UiPanel(UiPanel.Surface.SUNKEN).border(false).radius(UiPanel.Radius.SM)
                    .padding(theme.spacing().xs()).gap(theme.spacing().xxs()).crossAlign(UiAlign.CENTER);
            tile.width(tileWidth);
            tile.add(slots.slotWidget(strings, target, equipmentSlot, InventoryItemSupport.equipmentGlyph(slot)));
            UiLabel slotLabel = new UiLabel(label, UiTextRole.CAPTION).tone(UiTone.MUTED).singleLine();
            slotLabel.align(TextAlignment.CENTER);
            tile.add(slotLabel);
            tiles.add(tile);
        }
        equipmentCard.add(tiles);
        top.add(equipmentCard);

        UiPanel statsCard = new UiPanel(UiPanel.Surface.SUNKEN).border(true).radius(UiPanel.Radius.MD)
                .padding(theme.spacing().sm()).gap(theme.spacing().xs());
        statsCard.width(compact ? 210.0f : 196.0f);
        statsCard.add(new UiLabel(strings.text("inv.stats.title"), UiTextRole.CAPTION).tone(UiTone.ACCENT)
                .singleLine());
        UiGrid statsGrid = new UiGrid(2, theme.spacing().xs());
        statsGrid.add(statTile(strings.text("inv.stats.armor"), Integer.toString(armorPoints), UiGlyph.ARMOR));
        statsGrid.add(statTile(strings.text("inv.stats.toughness"),
                String.format(Locale.ROOT, "%.1f", toughness), UiGlyph.STAR));
        statsGrid.add(statTile(strings.text("inv.stats.equipped"),
                equipped + " / " + InventoryScreen.EQUIPMENT_ORDER.size(), UiGlyph.EQUIPMENT));
        statsGrid.add(statTile(strings.text("inv.stats.slots"),
                Integer.toString(InventoryScreen.STORAGE_SLOTS + InventoryScreen.HOTBAR_SLOTS), UiGlyph.CHEST));
        statsCard.add(statsGrid);
        top.add(statsCard);
        content.add(top);
        if (!compact) {
            content.add(UiLabel.caption(strings.text("inv.stats.hint")).wrap(true));
        }
        float gridGap = compact ? theme.spacing().xs() : theme.spacing().sm();
        float storageSlot = Math.max(44.0f, Math.min(compact ? 44.0f : 52.0f,
                (contentWidth - gridGap * 8.0f) / 9.0f));
        UiColumn storageColumn = new UiColumn(gridGap).crossAlign(UiAlign.START);
        storageColumn.width(storageSlot * 9.0f + gridGap * 8.0f);
        InventoryTabLayout.addStorageSection(storageColumn, strings, theme, storageSlot, gridGap, slots);
        UiRow storageRow = new UiRow().mainAlign(UiAlign.CENTER).crossAlign(UiAlign.START);
        storageRow.add(storageColumn);
        content.add(storageRow);
    }

    private static UiNode statTile(String label, String value, UiGlyph glyph) {
        UiRow row = new UiRow(8.0f).crossAlign(UiAlign.CENTER);
        row.add(new UiGlyphNode(glyph, 18.0f, 18.0f, UiTone.ACCENT));
        UiColumn text = new UiColumn(0.0f);
        text.grow(1.0f);
        text.add(new UiLabel(label, UiTextRole.CAPTION).tone(UiTone.MUTED).singleLine());
        text.add(new UiLabel(value, UiTextRole.LABEL).singleLine());
        row.add(text);
        return row;
    }
}
