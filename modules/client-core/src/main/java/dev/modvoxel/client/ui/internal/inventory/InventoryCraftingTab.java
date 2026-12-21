package dev.modvoxel.client.ui.internal.inventory;

import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.client.text.TextAlignment;
import dev.modvoxel.client.text.TextField;
import dev.modvoxel.client.ui.InventoryScreen;
import dev.modvoxel.client.ui.InventoryScreen.RecipeEntry;
import dev.modvoxel.client.ui.InventoryScreen.SlotTarget;
import dev.modvoxel.client.ui.InventoryScreenView;
import dev.modvoxel.client.ui.UiAlign;
import dev.modvoxel.client.ui.UiButton;
import dev.modvoxel.client.ui.UiColumn;
import dev.modvoxel.client.ui.UiDropdown;
import dev.modvoxel.client.ui.UiGlyph;
import dev.modvoxel.client.ui.UiGrid;
import dev.modvoxel.client.ui.UiIcon;
import dev.modvoxel.client.ui.UiItemIcons;
import dev.modvoxel.client.ui.UiLabel;
import dev.modvoxel.client.ui.UiPanel;
import dev.modvoxel.client.ui.UiRow;
import dev.modvoxel.client.ui.UiStrings;
import dev.modvoxel.client.ui.UiTextRole;
import dev.modvoxel.client.ui.UiTextFieldWidget;
import dev.modvoxel.client.ui.UiTheme;
import dev.modvoxel.client.ui.UiTone;
import dev.modvoxel.client.world.ProceduralAtlas;

import java.util.List;

/** 制作选项卡：3x3 网格、输出预览、操作、配方书籍和存储/快捷栏访问。 */
public final class InventoryCraftingTab {

    public interface Context {
        InventoryScreen model();

        ProceduralAtlas atlas();

        TextField recipeSearchField();

        InventoryScreenView.RecipeCategory recipeCategory();

        int recipePage();

        void setRecipePage(int page);

        void setRecipeCategory(InventoryScreenView.RecipeCategory category);

        void setRecipeFocusFallback(String focusId);

        void revealRecipePager();

        void rebuild();

        InventorySlotFactory slots();

        void clearCraftingGrid();

        void craftAll();

        void applyRecipe(RecipeEntry entry, boolean alsoCraftAll);
    }

    private InventoryCraftingTab() {
    }

    public static void build(UiColumn content, Context ctx, UiStrings strings, UiTheme theme, float slotSize,
            boolean compact, boolean narrow, float contentWidth) {
        InventoryScreen model = ctx.model();
        ProceduralAtlas atlas = ctx.atlas();
        TextField recipeSearchField = ctx.recipeSearchField();
        InventoryScreenView.RecipeCategory recipeCategory = ctx.recipeCategory();
        int requestedPage = ctx.recipePage();

        float craftSlot = compact ? 44.0f : Math.max(44.0f, Math.min(52.0f, slotSize));
        float topGap = compact ? theme.spacing().xs() : theme.spacing().sm();
        boolean sideBySide = !narrow && contentWidth >= 860.0f;
        float bookWidth = sideBySide
                ? Math.min(380.0f, Math.max(300.0f, contentWidth * 0.36f)) : contentWidth;
        float craftWidth = sideBySide
                ? Math.max(280.0f, contentWidth - bookWidth - topGap - 2.0f) : contentWidth;
        float gridGap = compact ? theme.spacing().xs() : theme.spacing().sm();
        float storageWidth = sideBySide ? craftWidth : contentWidth;
        float storageSlot = Math.max(44.0f, Math.min(compact ? 44.0f : 56.0f,
                (storageWidth - gridGap * 8.0f) / 9.0f));

        UiPanel craftCard = new UiPanel(UiPanel.Surface.SUNKEN).border(true).borderTone(UiTone.BORDER_STRONG)
                .radius(UiPanel.Radius.MD).padding(theme.spacing().sm())
                .gap(compact ? theme.spacing().xs() : theme.spacing().sm());
        craftCard.width(craftWidth);
        craftCard.id("inv.craft_card");
        UiRow row = new UiRow(compact ? theme.spacing().xs() : theme.spacing().sm()).crossAlign(UiAlign.CENTER);
        UiGrid grid = new UiGrid(3, theme.spacing().xs());
        grid.width(craftSlot * 3.0f + theme.spacing().xs() * 2.0f);
        for (int index = 0; index < 9; index++) {
            grid.add(ctx.slots().slotWidget(strings, SlotTarget.crafting(index), craftSlot, ""));
        }
        row.add(grid);
        row.add(new UiLabel("\u2192", UiTextRole.TITLE).tone(UiTone.MUTED).wrap(false));
        UiColumn resultColumn = new UiColumn(theme.spacing().xs()).crossAlign(UiAlign.CENTER);
        resultColumn.add(new UiLabel(strings.text("inv.result"), UiTextRole.LABEL).tone(UiTone.MUTED).singleLine());
        resultColumn.add(ctx.slots().slotWidget(strings, SlotTarget.output(), craftSlot, "?"));
        row.add(resultColumn);
        UiColumn notes = new UiColumn(theme.spacing().xs());
        notes.grow(1.0f);
        notes.add(new UiLabel(strings.text("inv.recipe_hint"), UiTextRole.CAPTION).tone(UiTone.MUTED).wrap(true));
        ItemStack preview = model.slotStack(SlotTarget.output());
        if (preview.isEmpty() && model.craftingGrid().isEmpty()) {
            notes.add(new UiLabel(strings.text("inv.no_recipe"), UiTextRole.CAPTION).tone(UiTone.MUTED).wrap(true));
        } else if (!preview.isEmpty()) {
            notes.add(new UiLabel(strings.format("inv.preview",
                    InventoryItemSupport.itemName(model, preview.item(), strings), preview.count()),
                    UiTextRole.CAPTION).tone(UiTone.SUCCESS).wrap(true));
        }
        if (model.craftedCount() > 0) {
            notes.add(new UiLabel(strings.format("inv.crafted", model.craftedCount()), UiTextRole.CAPTION)
                    .tone(UiTone.SUCCESS).singleLine());
        }
        UiRow actions = new UiRow(theme.spacing().xs()).wrap(true).crossAlign(UiAlign.CENTER);
        UiButton clear = UiButton.secondary(strings.text("inv.clear_grid"), ctx::clearCraftingGrid)
                .glyph(UiGlyph.TRASH);
        clear.id("inv.clear_grid");
        clear.enabled(!model.craftingGrid().isEmpty());
        actions.add(clear);
        UiButton craftAll = UiButton.primary(strings.text("inv.craft_all"), ctx::craftAll).glyph(UiGlyph.CRAFTING);
        craftAll.id("inv.craft_all");
        craftAll.enabled(!preview.isEmpty());
        actions.add(craftAll);
        notes.add(actions);
        row.add(notes);
        craftCard.add(row);

        UiPanel book = new UiPanel(UiPanel.Surface.SURFACE).border(true).borderTone(UiTone.BORDER_STRONG)
                .radius(UiPanel.Radius.MD).padding(theme.spacing().sm())
                .gap(compact ? theme.spacing().xs() : theme.spacing().sm());
        book.width(bookWidth);
        book.id("inv.recipe_panel");
        List<RecipeEntry> allRecipes = model.recipeBook();
        UiRow bookHeader = new UiRow(theme.spacing().xs()).crossAlign(UiAlign.CENTER);
        UiLabel bookTitle = new UiLabel(strings.format("inv.recipe_book", allRecipes.size()), UiTextRole.LABEL)
                .tone(UiTone.MUTED).singleLine();
        bookTitle.grow(1.0f);
        bookHeader.add(bookTitle);
        book.add(bookHeader);

        UiTextFieldWidget recipeSearch = new UiTextFieldWidget(recipeSearchField);
        recipeSearch.id("inv.recipe.search");
        recipeSearch.onValueChanged(() -> {
            ctx.setRecipePage(0);
            ctx.setRecipeFocusFallback("");
            ctx.rebuild();
        });
        recipeSearch.grow(1.0f);
        UiRow searchRow = new UiRow(theme.spacing().xs()).crossAlign(UiAlign.CENTER);
        searchRow.add(recipeSearch);
        if (!recipeSearchField.value().isEmpty()) {
            UiButton clearSearch = UiButton.icon("", strings.text("inv.recipe.search.clear"), () -> {
                recipeSearchField.editor().setText("");
                ctx.setRecipePage(0);
                ctx.setRecipeFocusFallback("");
                ctx.rebuild();
            }).glyph(UiGlyph.CLOSE);
            clearSearch.id("inv.recipe.search.clear");
            searchRow.add(clearSearch);
        }
        book.add(searchRow);

        String[] categoryLabels = {
                strings.text("inv.recipe.category.all"), strings.text("inv.recipe.category.building"),
                strings.text("inv.recipe.category.decoration"), strings.text("inv.recipe.category.equipment"),
                strings.text("inv.recipe.category.misc"), strings.text("inv.recipe.category.craftable")
        };
        UiRow filterRow = new UiRow(theme.spacing().xs()).crossAlign(UiAlign.CENTER);
        UiDropdown category = new UiDropdown(strings.text("inv.recipe.category"),
                List.of(categoryLabels), recipeCategory.ordinal(), index -> {
                    ctx.setRecipeCategory(InventoryScreenView.RecipeCategory.values()[index]);
                    ctx.setRecipePage(0);
                    ctx.setRecipeFocusFallback("");
                    ctx.rebuild();
                });
        category.id("inv.recipe.category").width(Math.min(220.0f, bookWidth - theme.spacing().sm() * 2.0f));
        filterRow.add(category);
        book.add(filterRow);
        if (!compact) {
            book.add(new UiLabel(strings.text("inv.recipe_book.tooltip"), UiTextRole.CAPTION).tone(UiTone.MUTED)
                    .wrap(true));
        }

        List<RecipeEntry> filtered = InventoryRecipeSupport.filtered(model, strings, recipeCategory,
                recipeSearchField == null ? "" : recipeSearchField.value());
        int pageSize = compact ? 4 : InventoryScreenView.RECIPE_PAGE_SIZE;
        int totalPages = Math.max(1, (filtered.size() + pageSize - 1) / pageSize);
        int recipePage = Math.max(0, Math.min(totalPages - 1, requestedPage));
        if (recipePage != requestedPage) {
            ctx.setRecipePage(recipePage);
        }
        if (filtered.isEmpty()) {
            book.add(new UiLabel(allRecipes.isEmpty() ? strings.text("inv.recipe_book.empty")
                    : strings.text("inv.recipe.empty_filtered"), UiTextRole.CAPTION)
                    .tone(UiTone.MUTED).wrap(true));
        } else {
            UiColumn rows = new UiColumn(theme.spacing().xxs()).crossAlign(UiAlign.STRETCH);
            int from = recipePage * pageSize;
            int to = Math.min(filtered.size(), from + pageSize);
            for (int index = from; index < to; index++) {
                RecipeEntry entry = filtered.get(index);
                UiIcon icon = UiItemIcons.icon(entry.result(), atlas, model.itemId(entry.result().item()));
                String name = InventoryItemSupport.itemName(model, entry.result().item(), strings);
                boolean craftable = model.canFillRecipe(entry);
                String recipeDetails = InventoryRecipeSupport.tooltip(model, entry, strings);
                InventoryRecipeRow recipeRow = new InventoryRecipeRow(icon, name, entry.result().count(), craftable,
                        craftable ? "" : strings.text("inv.recipe.missing_ingredients") + "\n" + recipeDetails,
                        () -> ctx.applyRecipe(entry, false), () -> ctx.applyRecipe(entry, true));
                recipeRow.id("recipe." + entry.id());
                recipeRow.tooltipTitle(name + "  x" + entry.result().count());
                recipeRow.tooltipIcon(icon);
                recipeRow.tooltip(recipeDetails);
                rows.add(recipeRow);
            }
            book.add(rows);
            UiRow pager = new UiRow(theme.spacing().xs()).crossAlign(UiAlign.CENTER);
            pager.id("inv.recipe.pager");
            UiButton prev = UiButton.secondary(strings.text("inv.recipe.prev"), () -> {
                if (recipePage > 0) {
                    int targetPage = recipePage - 1;
                    ctx.setRecipePage(targetPage);
                    ctx.setRecipeFocusFallback(targetPage == 0 ? "inv.recipe.next" : "");
                    ctx.revealRecipePager();
                    ctx.rebuild();
                }
            });
            prev.id("inv.recipe.prev");
            prev.enabled(recipePage > 0);
            pager.add(prev);
            UiLabel pageLabel = new UiLabel(strings.format("inv.recipe.page", recipePage + 1, totalPages),
                    UiTextRole.CAPTION).tone(UiTone.MUTED).singleLine();
            pageLabel.id("inv.recipe.page");
            pageLabel.grow(1.0f);
            pageLabel.align(TextAlignment.CENTER);
            pager.add(pageLabel);
            UiButton next = UiButton.secondary(strings.text("inv.recipe.next"), () -> {
                if (recipePage + 1 < totalPages) {
                    int targetPage = recipePage + 1;
                    ctx.setRecipePage(targetPage);
                    ctx.setRecipeFocusFallback(targetPage >= totalPages - 1 ? "inv.recipe.prev" : "");
                    ctx.revealRecipePager();
                    ctx.rebuild();
                }
            });
            next.id("inv.recipe.next");
            next.enabled(recipePage + 1 < totalPages);
            pager.add(next);
            book.add(pager);
        }

        if (sideBySide) {
            UiColumn left = new UiColumn(compact ? theme.spacing().xs() : theme.spacing().sm())
                    .crossAlign(UiAlign.START);
            left.width(craftWidth);
            left.add(craftCard);
            InventoryTabLayout.addStorageSection(left, strings, theme, storageSlot, gridGap, ctx.slots());
            UiRow top = new UiRow(topGap).crossAlign(UiAlign.START).wrap(true);
            top.add(left);
            top.add(book);
            content.add(top);
        } else {
            content.add(craftCard);
            content.add(book);
            InventoryTabLayout.addStorageSection(content, strings, theme, storageSlot, gridGap, ctx.slots());
        }
    }
}
