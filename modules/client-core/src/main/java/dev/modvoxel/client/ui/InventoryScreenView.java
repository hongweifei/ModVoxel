package dev.modvoxel.client.ui;

import dev.modvoxel.api.content.EquipmentSlot;
import dev.modvoxel.api.content.Item;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.client.text.TextAlignment;
import dev.modvoxel.client.text.TextField;
import dev.modvoxel.client.ui.InventoryScreen.ClickButton;
import dev.modvoxel.client.ui.InventoryScreen.RecipeEntry;
import dev.modvoxel.client.ui.InventoryScreen.SlotTarget;
import dev.modvoxel.client.ui.internal.inventory.InventoryCraftingTab;
import dev.modvoxel.client.ui.internal.inventory.InventoryEquipmentTab;
import dev.modvoxel.client.ui.internal.inventory.InventoryInventoryTab;
import dev.modvoxel.client.ui.internal.inventory.InventoryItemSupport;
import dev.modvoxel.client.ui.internal.inventory.InventoryRecipeRow;
import dev.modvoxel.client.ui.internal.inventory.InventoryRecipeSupport;
import dev.modvoxel.client.ui.internal.inventory.InventorySlotFactory;
import dev.modvoxel.client.ui.widget.UiGlyphNode;
import dev.modvoxel.client.ui.widget.UiItemCursorOverlay;
import dev.modvoxel.client.world.ProceduralAtlas;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * 共享 UI 框架上的库存界面：库存（搜索/排序/过滤，27 个存储+
 * 9 个热键），制作（3x3 网格，结果，清除/制作全部和点击填充配方书）和装备（角色预览，盔甲/副手槽位，盔甲/韧性统计）。物品堆栈通过缓存的程序 {@link UiIcon} 进行渲染；拖放会在按下时拾取堆栈，用真正的幽灵物品跟随指针，突出显示放置目标，释放时放置/合并，并在右键拖动期间为每个槽位分配一个物品。右键单击拆分/放置一、按住
 * Shift 键单击快速移动、双击收集和关闭时光标返回都连接到真实的 {@link InventoryScreen} 模型，因此物品永远不会重复或消失。
 */
public final class InventoryScreenView extends UiScreen {

    public enum SortMode {
        SLOT,
        NAME,
        COUNT
    }

    public enum FilterMode {
        ALL,
        BLOCKS,
        ITEMS
    }

    /** 配方-书籍类别过滤器源自真实的配方/物品元数据。 */
    public enum RecipeCategory {
        ALL,
        BUILDING,
        DECORATION,
        EQUIPMENT,
        MISC,
        CRAFTABLE
    }

    public static final int RECIPE_PAGE_SIZE = 6;

    public static final int TAB_INVENTORY = 0;
    public static final int TAB_CRAFTING = 1;
    public static final int TAB_EQUIPMENT = 2;
    private static final String[] TAB_KEYS = {"inv.tab.inventory", "inv.tab.crafting", "inv.tab.equipment"};

    private record SlotBinding(SlotTarget target, UiInventorySlot widget) {
    }

    private final InventoryScreen model;
    private final ProceduralAtlas atlas;
    private final Runnable onClosed;
    private final UiSlotDrag<SlotTarget> drag = new UiSlotDrag<>();
    private final List<SlotBinding> bindings = new ArrayList<>();
    private final UiSlotDrag.Handler<SlotTarget> dragHandler = new UiSlotDrag.Handler<>() {
        @Override
        public boolean click(SlotTarget target, boolean rightButton, boolean shift) {
            return model.click(target, rightButton ? ClickButton.RIGHT : ClickButton.LEFT, shift);
        }

        @Override
        public boolean cursorEmpty() {
            return model.cursorStack().isEmpty();
        }

        @Override
        public boolean returnCursor() {
            ItemStack before = model.cursorStack();
            model.returnCursorToInventory();
            return !before.equals(model.cursorStack());
        }
    };
    private UiScrollView scrollView;
    private int builtTab = -1;
    private String recipeFocusFallback = "";
    private boolean revealRecipePager;
    private int selectedTab;
    private int selectedHotbarSlot = -1;
    private SortMode sortMode = SortMode.SLOT;
    private FilterMode filterMode = FilterMode.ALL;
    private TextField searchField;
    private String searchLanguage = "";
    private TextField recipeSearchField;
    private String recipeSearchLanguage = "";
    private int recipePage;
    private RecipeCategory recipeCategory = RecipeCategory.ALL;
    private final InventorySlotFactory slotFactory = this::slotWidget;
    private final InventoryInventoryTab.Context browseContext = new InventoryInventoryTab.Context() {
        @Override
        public InventoryScreen model() {
            return InventoryScreenView.this.model;
        }

        @Override
        public TextField searchField() {
            return searchField;
        }

        @Override
        public SortMode sortMode() {
            return sortMode;
        }

        @Override
        public FilterMode filterMode() {
            return filterMode;
        }

        @Override
        public void setSortMode(SortMode mode) {
            InventoryScreenView.this.setSortMode(mode);
        }

        @Override
        public void setFilterMode(FilterMode mode) {
            InventoryScreenView.this.setFilterMode(mode);
        }

        @Override
        public void rebuild() {
            InventoryScreenView.this.rebuild();
        }

        @Override
        public InventorySlotFactory slots() {
            return slotFactory;
        }
    };
    private final InventoryCraftingTab.Context craftingContext = new InventoryCraftingTab.Context() {
        @Override
        public InventoryScreen model() {
            return InventoryScreenView.this.model;
        }

        @Override
        public ProceduralAtlas atlas() {
            return InventoryScreenView.this.atlas;
        }

        @Override
        public TextField recipeSearchField() {
            return recipeSearchField;
        }

        @Override
        public RecipeCategory recipeCategory() {
            return recipeCategory;
        }

        @Override
        public int recipePage() {
            return recipePage;
        }

        @Override
        public void setRecipePage(int page) {
            InventoryScreenView.this.recipePage = page;
        }

        @Override
        public void setRecipeCategory(RecipeCategory category) {
            InventoryScreenView.this.recipeCategory = category;
        }

        @Override
        public void setRecipeFocusFallback(String focusId) {
            InventoryScreenView.this.recipeFocusFallback = focusId == null ? "" : focusId;
        }

        @Override
        public void revealRecipePager() {
            InventoryScreenView.this.revealRecipePager = true;
        }

        @Override
        public void rebuild() {
            InventoryScreenView.this.rebuild();
        }

        @Override
        public InventorySlotFactory slots() {
            return slotFactory;
        }

        @Override
        public void clearCraftingGrid() {
            InventoryScreenView.this.clearCraftingGrid();
        }

        @Override
        public void craftAll() {
            InventoryScreenView.this.craftAll();
        }

        @Override
        public void applyRecipe(RecipeEntry entry, boolean alsoCraftAll) {
            InventoryScreenView.this.applyRecipe(entry, alsoCraftAll);
        }
    };

    public InventoryScreenView(InventoryScreen model, ProceduralAtlas atlas, Runnable onClosed) {
        super("inventory");
        this.model = Objects.requireNonNull(model, "model");
        this.atlas = atlas;
        this.onClosed = onClosed;
    }

    public InventoryScreen model() {
        return model;
    }

    public int selectedTab() {
        return selectedTab;
    }

    /** 滚动当前标签页容器；由布局测试用来验证内容是否合适。 */
    UiScrollView scrollView() {
        return scrollView;
    }

    public SortMode sortMode() {
        return sortMode;
    }

    public FilterMode filterMode() {
        return filterMode;
    }

    public UiSlotDrag<SlotTarget> dragState() {
        return drag;
    }

    public InventoryScreenView selectedHotbarSlot(int slot) {
        this.selectedHotbarSlot = slot;
        return this;
    }

    public String searchText() {
        return searchField == null ? "" : searchField.value();
    }

    public void setSearchText(String text) {
        ensureSearchField(host() == null ? UiStrings.english() : host().strings());
        searchField.editor().setText(text == null ? "" : text);
        rebuild();
    }

    public void setSortMode(SortMode mode) {
        this.sortMode = Objects.requireNonNull(mode, "mode");
        rebuild();
    }

    public void setFilterMode(FilterMode mode) {
        this.filterMode = Objects.requireNonNull(mode, "mode");
        rebuild();
    }

    public String recipeSearchText() {
        return recipeSearchField == null ? "" : recipeSearchField.value();
    }

    public void setRecipeSearchText(String text) {
        ensureRecipeSearchField(host() == null ? UiStrings.english() : host().strings());
        recipeSearchField.editor().setText(text == null ? "" : text);
        recipePage = 0;
        recipeFocusFallback = "";
        rebuild();
    }

    public int recipePage() {
        return recipePage;
    }

    public RecipeCategory recipeCategory() {
        return recipeCategory;
    }

    public void setRecipeCategory(RecipeCategory category) {
        this.recipeCategory = category == null ? RecipeCategory.ALL : category;
        this.recipePage = 0;
        recipeFocusFallback = "";
        rebuild();
    }

    public void nextRecipePage() {
        recipePage++;
        recipeFocusFallback = "";
        rebuild();
    }

    public void previousRecipePage() {
        recipePage = Math.max(0, recipePage - 1);
        recipeFocusFallback = "";
        rebuild();
    }

    public void selectTab(int index) {
        int clamped = Math.max(0, Math.min(TAB_EQUIPMENT, index));
        if (clamped != selectedTab) {
            selectedTab = clamped;
            recipeFocusFallback = "";
            rebuild();
        }
    }

    @Override
    public String initialFocusId() {
        String fallback = recipeFocusFallback;
        recipeFocusFallback = "";
        return fallback.isEmpty() ? "inv.tabs" : fallback;
    }

    @Override
    public void drawBackdrop(UiPainter painter) {
        drawScrim(painter, 1.0f);
    }

    @Override
    public void onClose() {
        ItemStack remainder = model.returnCursorToInventory();
        if (!remainder.isEmpty() && host() != null) {
            host().toast(host().strings().text("inv.cursor_remaining"), UiTheme.Status.WARNING);
        }
        if (onClosed != null) {
            onClosed.run();
        }
    }

    private void ensureSearchField(UiStrings strings) {
        if (searchField == null || !searchLanguage.equals(strings.languageCode())) {
            String previous = searchField == null ? "" : searchField.value();
            searchField = new TextField("inv.search", previous, strings.text("inv.search.placeholder"), 256);
            searchLanguage = strings.languageCode();
        }
    }

    private void ensureRecipeSearchField(UiStrings strings) {
        if (recipeSearchField == null || !recipeSearchLanguage.equals(strings.languageCode())) {
            String previous = recipeSearchField == null ? "" : recipeSearchField.value();
            recipeSearchField = new TextField("inv.recipe.search", previous,
                    strings.text("inv.recipe.search.placeholder"), 256);
            recipeSearchLanguage = strings.languageCode();
        }
    }

    private String itemName(Item item, UiStrings strings) {
        return InventoryItemSupport.itemName(model, item, strings);
    }

    @Override
    protected UiNode build() {
        UiHost host = host();
        UiStrings strings = host.strings();
        UiTheme theme = host.theme();
        UiViewport viewport = host.viewport();
        float preservedScroll = scrollView != null && builtTab == selectedTab ? scrollView.scrollOffset() : 0.0f;
        boolean revealPager = revealRecipePager;
        revealRecipePager = false;
        ensureSearchField(strings);
        ensureRecipeSearchField(strings);
        bindings.clear();
        boolean shortViewport = viewport.virtualHeight() < 640.0f;
        boolean narrow = viewport.virtualWidth() < 860.0f;
        boolean compact = shortViewport || narrow;
        float margin = shortViewport ? theme.spacing().xs() : theme.spacing().md();
        float maxPanelWidth = selectedTab == TAB_CRAFTING ? 1040.0f : 860.0f;
        float panelWidth = Math.min(viewport.virtualWidth() - margin * 2.0f, maxPanelWidth);
        float panelHeight = Math.min(viewport.virtualHeight() - margin * 2.0f, 700.0f);
        float padding = compact ? theme.spacing().sm() : theme.spacing().lg();
        float gap = compact ? theme.spacing().xs() : theme.spacing().sm();
        float contentWidth = panelWidth - padding * 2.0f - (theme.controls().scrollbarWidth() + theme.spacing().xs());
        float slotSize = Math.max(44.0f, Math.min(64.0f, (contentWidth - gap * 8.0f) / 9.0f));

        UiStack root = new UiStack();
        root.align(UiAlign.CENTER, UiAlign.CENTER);
        UiPanel panel = new UiPanel(UiPanel.Surface.RAISED);
        panel.radius(UiPanel.Radius.LG).shadow(true).padding(padding)
                .gap(compact ? theme.spacing().xs() : theme.spacing().sm())
                .borderTone(UiTone.BORDER_STRONG);
        panel.width(panelWidth).height(Math.max(280.0f, panelHeight));
        panel.id("inv.panel");

        UiRow header = new UiRow(theme.spacing().sm()).crossAlign(UiAlign.CENTER);
        UiGlyph titleGlyph = switch (selectedTab) {
            case TAB_CRAFTING -> UiGlyph.CRAFTING;
            case TAB_EQUIPMENT -> UiGlyph.EQUIPMENT;
            default -> UiGlyph.INVENTORY;
        };
        UiRow titleRow = new UiRow(theme.spacing().xs()).crossAlign(UiAlign.CENTER);
        UiRect headerIcon = new UiRect(0.0f, 0.0f, 20.0f, 20.0f);
        titleRow.add(new UiGlyphNode(titleGlyph, headerIcon.width(), headerIcon.height(), UiTone.ACCENT));
        titleRow.add(new UiLabel(strings.text("inv.title"), UiTextRole.HEADING).singleLine());
        header.add(titleRow);
        if (model.craftedCount() > 0) {
            header.add(new UiLabel(strings.format("inv.crafted", model.craftedCount()), UiTextRole.CAPTION)
                    .tone(UiTone.SUCCESS).singleLine());
        }
        header.add(UiSpacer.flexible());
        UiLabel itemSummary = new UiLabel(strings.format("inv.item_count", occupiedCount()), UiTextRole.CAPTION)
                .tone(UiTone.MUTED).singleLine();
        header.add(itemSummary);
        UiButton close = UiButton.icon("", strings.text("common.close"), this::close).glyph(UiGlyph.CLOSE);
        close.id("inv.close");
        header.add(close);
        panel.add(header);

        String[] tabLabels = new String[TAB_KEYS.length];
        for (int index = 0; index < TAB_KEYS.length; index++) {
            tabLabels[index] = strings.text(TAB_KEYS[index]);
        }
        UiTabBar tabs = new UiTabBar(java.util.List.of(tabLabels), selectedTab, this::selectTab);
        tabs.id("inv.tabs");
        panel.add(tabs);
        if (selectedTab == TAB_INVENTORY) {
            panel.add(InventoryInventoryTab.buildToolbar(browseContext, strings, theme, compact));
        }

        UiScrollView scroll = new UiScrollView();
        scroll.grow(1.0f);
        scroll.id("inv.scroll");
        this.scrollView = scroll;
        UiColumn content = new UiColumn(gap).crossAlign(UiAlign.STRETCH);
        switch (selectedTab) {
            case TAB_CRAFTING -> InventoryCraftingTab.build(content, craftingContext, strings, theme, slotSize,
                    compact, narrow, contentWidth);
            case TAB_EQUIPMENT -> InventoryEquipmentTab.build(content, model, atlas, strings, theme, compact,
                    contentWidth, slotFactory);
            default -> InventoryInventoryTab.buildContent(content, browseContext, strings, theme, slotSize, gap);
        }
        scroll.setContent(content);
        if (preservedScroll > 0.0f) {
            scroll.scrollToPending(preservedScroll);
        }
        if (revealPager) {
            scroll.revealPending("inv.recipe.pager");
        }
        builtTab = selectedTab;
        panel.add(scroll);

        if (!shortViewport && !narrow) {
            UiRow footer = new UiRow(theme.spacing().sm()).crossAlign(UiAlign.CENTER);
            UiLabel hint = new UiLabel(strings.text("inv.hint"), UiTextRole.CAPTION).tone(UiTone.MUTED).singleLine();
            hint.grow(1.0f);
            footer.add(hint);
            footer.add(new UiLabel(strings.text("inv.footer.keys"), UiTextRole.CAPTION)
                    .tone(UiTone.MUTED).singleLine());
            panel.add(footer);
        }

        root.add(panel);
        ItemStack cursorStack = model.cursorStack();
        if (!cursorStack.isEmpty()) {
            UiIcon icon = UiItemIcons.icon(cursorStack, atlas, model.itemId(cursorStack.item()));
            root.add(new UiItemCursorOverlay(icon, cursorStack.count(), drag.active()));
        }
        return root;
    }

    private int occupiedCount() {
        int count = 0;
        for (int index = 0; index < InventoryScreen.INVENTORY_SIZE; index++) {
            if (!model.inventory().getStack(index).isEmpty()) {
                count++;
            }
        }
        return count;
    }

    private void close() {
        if (host() != null) {
            host().pop();
        }
    }

    private void clearCraftingGrid() {
        if (model.clearCraftingGrid()) {
            rebuild();
        }
    }

    private void craftAll() {
        int crafted = model.craftAll();
        if (crafted > 0) {
            if (host() != null) {
                host().toast(host().strings().format("inv.crafted", crafted), UiTheme.Status.SUCCESS);
            }
            rebuild();
        }
    }

    private void applyRecipe(RecipeEntry entry, boolean alsoCraftAll) {
        boolean changed = false;
        if (!model.craftingGrid().isEmpty()) {
            changed |= model.clearCraftingGrid();
        }
        if (model.craftingGrid().isEmpty()) {
            changed |= model.fillRecipe(entry);
        }
        if (changed && alsoCraftAll) {
            int crafted = model.craftAll();
            if (crafted > 0 && host() != null) {
                host().toast(host().strings().format("inv.crafted", crafted), UiTheme.Status.SUCCESS);
            }
        }
        if (changed) {
            rebuild();
        }
    }

    // ------------------------------------------------------------------ 槽位 & 拖/放

    private UiInventorySlot slotWidget(UiStrings strings, SlotTarget target, float size, String placeholder) {
        ItemStack stack = model.slotStack(target);
        UiInventorySlot widget = new UiInventorySlot();
        widget.size(size, size);
        widget.id(InventoryItemSupport.slotId(target));
        widget.placeholder(placeholder);
        boolean isSelected = (target.kind() == InventoryScreen.SlotKind.INVENTORY
                && target.index() == selectedHotbarSlot) || target.equals(drag.source());
        boolean isDropTarget = drag.active() && target.equals(drag.target()) && !target.equals(drag.source());
        widget.selected(isSelected).dropTarget(isDropTarget);
        UiIcon icon = null;
        if (!stack.isEmpty()) {
            Item item = stack.item();
            icon = UiItemIcons.icon(stack, atlas, model.itemId(item));
            float durability = -1.0f;
            if (item.isDamageable() && item.maxDamage() > 0 && stack.damage() > 0) {
                durability = Math.max(0.0f, 1.0f - stack.damage() / (float) item.maxDamage());
            }
            String displayName = itemName(item, strings);
            widget.icon(icon, Integer.toString(stack.count()), durability, true);
            widget.tooltipTitle(displayName);
            widget.tooltipIcon(icon);
            widget.tooltip(InventoryItemSupport.tooltip(model, stack, strings));
            widget.accessibility("button", displayName);
        } else {
            widget.accessibility("button", strings.text("inv.slot.empty"));
        }
        bindings.add(new SlotBinding(target, widget));
        widget.onPress(event -> handlePress(target, event));
        widget.onDragMove(event -> {
            if (!drag.active()) {
                return false;
            }
            SlotTarget hovered = slotAt(event.x(), event.y());
            boolean changed = drag.move(hovered, dragHandler);
            if (changed) {
                rebuild();
            }
            return true;
        });
        widget.onDragEnd(event -> {
            if (!drag.active()) {
                return false;
            }
            SlotTarget hovered = slotAt(event.x(), event.y());
            drag.release(hovered, dragHandler);
            rebuild();
            return true;
        });
        widget.onLeft(() -> click(target, ClickButton.LEFT, false));
        widget.onRight(() -> click(target, ClickButton.RIGHT, host() != null && host().shiftDown()));
        widget.onDouble(() -> doubleClick(target));
        return widget;
    }

    private boolean handlePress(SlotTarget target, UiPointerEvent event) {
        UiHost host = host();
        boolean shift = host != null && host.shiftDown();
        if (event.button() == UiPointerEvent.Button.RIGHT) {
            if (shift) {
                return false;
            }
            boolean changed = model.click(target, ClickButton.RIGHT, false);
            if (changed) {
                if (!model.cursorStack().isEmpty()) {
                    drag.beginDistribute(target, dragHandler);
                } else {
                    drag.cancel(dragHandler);
                }
                rebuild();
            }
            return changed;
        }
        if (event.button() != UiPointerEvent.Button.LEFT) {
            return false;
        }
        boolean started = drag.press(target, false, shift, dragHandler);
        if (started) {
            rebuild();
        }
        return started;
    }

    private void click(SlotTarget target, ClickButton button, boolean shift) {
        if (drag.active()) {
            return;
        }
        if (model.click(target, button, shift)) {
            rebuild();
        }
    }

    private void doubleClick(SlotTarget target) {
        if (model.collectMatching(target)) {
            rebuild();
            if (host() != null && !model.cursorStack().isEmpty()) {
                ItemStack held = model.cursorStack();
                host().toast(host().strings().format("inv.collected", itemName(held.item(), host().strings()), held.count()),
                        UiTheme.Status.INFO);
            }
        }
    }

    private SlotTarget slotAt(float x, float y) {
        for (SlotBinding binding : bindings) {
            UiRect bounds = binding.widget().bounds();
            if (binding.widget().visible() && binding.widget().enabled() && bounds.contains(x, y)) {
                return binding.target();
            }
        }
        return null;
    }

}
