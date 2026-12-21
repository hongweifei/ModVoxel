package dev.modvoxel.client.ui.internal.inventory;

import dev.modvoxel.client.text.TextField;
import dev.modvoxel.client.ui.InventoryScreen;
import dev.modvoxel.client.ui.InventoryScreen.SlotTarget;
import dev.modvoxel.client.ui.InventoryScreenView;
import dev.modvoxel.client.ui.UiAlign;
import dev.modvoxel.client.ui.UiButton;
import dev.modvoxel.client.ui.UiColumn;
import dev.modvoxel.client.ui.UiDropdown;
import dev.modvoxel.client.ui.UiGlyph;
import dev.modvoxel.client.ui.UiGrid;
import dev.modvoxel.client.ui.UiLabel;
import dev.modvoxel.client.ui.UiPanel;
import dev.modvoxel.client.ui.UiRow;
import dev.modvoxel.client.ui.UiStrings;
import dev.modvoxel.client.ui.UiTextRole;
import dev.modvoxel.client.ui.UiTextFieldWidget;
import dev.modvoxel.client.ui.UiTheme;
import dev.modvoxel.client.ui.UiTone;

import java.util.List;

/** 库存选项卡：固定搜索/排序/过滤工具栏以及过滤存储和热栏网格。 */
public final class InventoryInventoryTab {

    public interface Context {
        InventoryScreen model();

        TextField searchField();

        InventoryScreenView.SortMode sortMode();

        InventoryScreenView.FilterMode filterMode();

        void setSortMode(InventoryScreenView.SortMode mode);

        void setFilterMode(InventoryScreenView.FilterMode mode);

        void rebuild();

        InventorySlotFactory slots();
    }

    private InventoryInventoryTab() {
    }

    public static UiRow buildToolbar(Context ctx, UiStrings strings, UiTheme theme, boolean compact) {
        UiRow toolbar = new UiRow(theme.spacing().sm()).crossAlign(UiAlign.CENTER);
        TextField searchField = ctx.searchField();
        UiTextFieldWidget search = new UiTextFieldWidget(searchField);
        search.id("inv.search");
        search.grow(1.0f);
        search.onValueChanged(ctx::rebuild);
        UiRow searchRow = new UiRow(theme.spacing().xs()).crossAlign(UiAlign.CENTER);
        searchRow.grow(1.0f);
        searchRow.add(search);
        if (!searchField.value().isEmpty()) {
            UiButton clear = UiButton.icon("", strings.text("inv.search.clear"), () -> {
                searchField.editor().setText("");
                ctx.rebuild();
            }).glyph(UiGlyph.CLOSE);
            clear.id("inv.search.clear");
            searchRow.add(clear);
        }
        toolbar.add(searchRow);

        String[] sortLabels = {
                strings.text("inv.sort.slot"), strings.text("inv.sort.name"), strings.text("inv.sort.count")
        };
        UiDropdown sort = new UiDropdown(strings.text("inv.sort"), List.of(sortLabels), ctx.sortMode().ordinal(),
                index -> ctx.setSortMode(InventoryScreenView.SortMode.values()[index]));
        sort.id("inv.sort").width(Math.min(190.0f, compact ? 150.0f : 190.0f));
        toolbar.add(sort);
        String[] filterLabels = {
                strings.text("inv.filter.all"), strings.text("inv.filter.blocks"), strings.text("inv.filter.items")
        };
        UiDropdown filter = new UiDropdown(strings.text("inv.filter"), List.of(filterLabels),
                ctx.filterMode().ordinal(), index -> ctx.setFilterMode(InventoryScreenView.FilterMode.values()[index]));
        filter.id("inv.filter").width(Math.min(160.0f, compact ? 130.0f : 160.0f));
        toolbar.add(filter);
        return toolbar;
    }

    public static void buildContent(UiColumn content, Context ctx, UiStrings strings, UiTheme theme,
            float slotSize, float gap) {
        List<SlotTarget> storage = InventoryBrowseSupport.filteredStorage(ctx.model(), strings,
                ctx.searchField().value(), ctx.filterMode(), ctx.sortMode());
        String storageLabel = ctx.searchField().value().isBlank()
                && ctx.filterMode() == InventoryScreenView.FilterMode.ALL
                ? strings.text("inv.storage")
                : strings.format("inv.storage.filtered", storage.size(), InventoryScreen.STORAGE_SLOTS);
        content.add(new UiLabel(storageLabel, UiTextRole.LABEL).tone(UiTone.MUTED).singleLine());
        if (storage.isEmpty()) {
            UiPanel empty = new UiPanel(UiPanel.Surface.SUNKEN).border(false).radius(UiPanel.Radius.SM)
                    .padding(theme.spacing().md());
            empty.add(new UiLabel(strings.text("inv.no_matches"), UiTextRole.CAPTION).tone(UiTone.MUTED));
            content.add(empty);
        } else {
            UiGrid grid = new UiGrid(Math.min(9, storage.size()), gap);
            for (SlotTarget target : storage) {
                grid.add(ctx.slots().slotWidget(strings, target, slotSize, ""));
            }
            content.add(grid);
        }
        content.add(new UiLabel(strings.text("inv.hotbar"), UiTextRole.LABEL).tone(UiTone.MUTED).singleLine());
        content.add(InventoryTabLayout.inventoryGrid(9, gap, slotSize, strings, 0,
                InventoryScreen.HOTBAR_SLOTS, ctx.slots()));
    }
}
