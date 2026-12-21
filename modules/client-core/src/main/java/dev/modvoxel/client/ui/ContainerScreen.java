package dev.modvoxel.client.ui;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Item;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.client.ui.internal.inventory.InventoryItemSupport;
import dev.modvoxel.client.ui.widget.UiGlyphNode;
import dev.modvoxel.client.ui.widget.UiItemCursorOverlay;
import dev.modvoxel.client.world.ProceduralAtlas;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * 容器箱子、熔炉和通用方块实体库存的外壳，由真实的 {@link ContainerModel} 支持。箱子/通用库存呈现为槽位网格；熔炉提供输入、燃料和输出槽位，并从方块实体进行实时燃烧/烹饪。当方块实体未公开任何库存（或者平台无法提供模型）时，界面显示禁用的只读外壳，并给出明确原因，不伪造内容。
 */
public final class ContainerScreen extends UiScreen {

    private record SlotKey(boolean primary, int index) {
    }

    private record SlotBinding(SlotKey key, UiInventorySlot widget) {
    }

    private final String titleKey;
    private final String subtitle;
    private final ContainerModel model;
    private final ProceduralAtlas atlas;
    private final Runnable onClosed;
    private UiScrollView scrollView;
    private final UiSlotDrag<SlotKey> drag = new UiSlotDrag<>();
    private final List<SlotBinding> bindings = new ArrayList<>();
    private final UiSlotDrag.Handler<SlotKey> dragHandler = new UiSlotDrag.Handler<>() {
        @Override
        public boolean click(SlotKey target, boolean rightButton, boolean shift) {
            return target.primary()
                    ? model.clickPrimary(target.index(), rightButton, shift)
                    : model.clickPlayer(target.index(), rightButton, shift);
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

    /** 当目标方块没有可用的容器 API 时，不支持/只读 shell。 */
    public ContainerScreen(String titleKey, String subtitle, Runnable onClosed) {
        super("container");
        this.titleKey = titleKey == null ? "container.title" : titleKey;
        this.subtitle = subtitle == null ? "" : subtitle;
        this.model = null;
        this.atlas = null;
        this.onClosed = onClosed;
    }

    public ContainerScreen(String titleKey, String subtitle, ContainerModel model,
            ProceduralAtlas atlas, Runnable onClosed) {
        super("container");
        this.titleKey = titleKey == null ? "container.title" : titleKey;
        this.subtitle = subtitle == null ? "" : subtitle;
        this.model = Objects.requireNonNull(model, "model");
        this.atlas = atlas;
        this.onClosed = onClosed;
    }

    public ContainerModel model() {
        return model;
    }

    @Override
    public String initialFocusId() {
        return model != null && model.primarySize() > 0 ? "cslot.primary.0" : "container.close";
    }

    @Override
    public void drawBackdrop(UiPainter painter) {
        drawScrim(painter, 1.0f);
    }

    @Override
    public void onClose() {
        if (model != null) {
            List<ItemStack> overflow = model.closeAndCollectDrops();
            if (!overflow.isEmpty() && host() != null) {
                host().toast(host().strings().text("inv.cursor_remaining"), UiTheme.Status.WARNING);
            }
        }
        if (onClosed != null) {
            onClosed.run();
        }
    }

    @Override
    protected UiNode build() {
        UiHost host = host();
        UiStrings strings = host.strings();
        UiTheme theme = host.theme();
        UiViewport viewport = host.viewport();
        float preservedScroll = scrollView == null ? 0.0f : scrollView.scrollOffset();
        bindings.clear();
        float margin = theme.spacing().md();
        float panelWidth = Math.min(viewport.virtualWidth() - margin * 2.0f, 780.0f);
        float panelHeight = Math.min(viewport.virtualHeight() - margin * 2.0f, 660.0f);
        boolean compact = viewport.virtualHeight() < 620.0f;
        float padding = compact ? theme.spacing().md() : theme.spacing().lg();
        float gap = theme.spacing().sm();
        float scrollReserve = theme.controls().scrollbarWidth() + theme.spacing().xs();
        float contentWidth = panelWidth - padding * 2.0f - scrollReserve;
        float heightFit = (panelHeight - padding * 2.0f - 124.0f) / 7.6f;
        float slotSize = Math.max(44.0f, Math.min(64.0f, Math.min((contentWidth - gap * 8.0f) / 9.0f, heightFit)));

        UiStack root = new UiStack();
        UiPanel panel = new UiPanel(UiPanel.Surface.RAISED);
        panel.radius(UiPanel.Radius.LG).shadow(true).padding(padding)
                .gap(compact ? theme.spacing().xs() : theme.spacing().sm());
        panel.width(panelWidth).height(Math.max(240.0f, panelHeight));
        panel.id("container.panel");

        UiRow header = new UiRow(theme.spacing().sm()).crossAlign(UiAlign.CENTER);
        UiGlyph headerGlyph = model == null ? UiGlyph.WARNING
                : (model.kind() == ContainerModel.Kind.FURNACE ? UiGlyph.FURNACE
                : (model.kind() == ContainerModel.Kind.CHEST ? UiGlyph.CHEST : UiGlyph.INVENTORY));
        UiRow titleRow = new UiRow(theme.spacing().xs()).crossAlign(UiAlign.CENTER);
        titleRow.add(new UiGlyphNode(headerGlyph, 20.0f, 20.0f, UiTone.ACCENT));
        titleRow.add(new UiLabel(strings.text(titleKey), UiTextRole.HEADING).singleLine());
        header.add(titleRow);
        if (!subtitle.isEmpty()) {
            header.add(new UiLabel(subtitle, UiTextRole.CAPTION).tone(UiTone.MUTED).singleLine().grow(1.0f));
        }
        header.add(UiSpacer.flexible());
        UiButton close = UiButton.icon("", strings.text("common.close"), this::close).glyph(UiGlyph.CLOSE);
        close.id("container.close");
        header.add(close);
        panel.add(header);
        panel.add(UiSeparator.horizontal());

        if (model == null) {
            UiPanel notice = new UiPanel(UiPanel.Surface.SUNKEN).border(true).borderTone(UiTone.WARNING)
                    .radius(UiPanel.Radius.MD).padding(theme.spacing().lg()).gap(theme.spacing().xs());
            notice.add(new UiLabel(strings.text("container.unavailable"), UiTextRole.HEADING)
                    .tone(UiTone.WARNING).singleLine());
            notice.add(new UiLabel(strings.text("container.unavailable.reason"), UiTextRole.BODY)
                    .tone(UiTone.MUTED).wrap(true));
            panel.add(notice);
            panel.add(UiSpacer.flexible());
            root.add(panel);
            return root;
        }

        UiScrollView scroll = new UiScrollView();
        scroll.grow(1.0f);
        UiColumn content = new UiColumn(compact ? theme.spacing().sm() : theme.spacing().md())
                .crossAlign(UiAlign.STRETCH);
        if (model.kind() == ContainerModel.Kind.FURNACE) {
            content.add(buildFurnace(strings, theme, slotSize));
        } else {
            UiGrid grid = new UiGrid(model.primaryColumns(), gap);
            for (int index = 0; index < model.primarySize(); index++) {
                String placeholder = model.isOutputSlot(index) ? "?" : "";
                grid.add(slotWidget(strings, index, true, slotSize, placeholder));
            }
            content.add(grid);
            if (model.kind() == ContainerModel.Kind.STONECUTTER
                    && !model.stonecuttingOptions().isEmpty()) {
                content.add(buildStonecutterOptions(strings, theme));
            }
            if (model.kind() == ContainerModel.Kind.ENCHANTING_TABLE
                    && !model.enchantingOffers().isEmpty()) {
                content.add(buildEnchantingOptions(strings, theme));
            }
            if (model.kind() == ContainerModel.Kind.BREWING_STAND) {
                content.add(new UiLabel("Brewing progress: " + model.brewingProgress().cookProgress()
                        + " / " + model.brewingProgress().cookTotal(), UiTextRole.CAPTION)
                        .tone(UiTone.MUTED));
            }
        }
        content.add(UiSeparator.horizontal());
        content.add(new UiLabel(strings.text("container.inventory"), UiTextRole.LABEL).tone(UiTone.MUTED));
        content.add(playerGrid(9, gap, slotSize, 9, 27, strings));
        content.add(new UiLabel(strings.text("inv.hotbar"), UiTextRole.LABEL).tone(UiTone.MUTED));
        content.add(playerGrid(9, gap, slotSize, 0, 9, strings));
        scroll.setContent(content);
        if (preservedScroll > 0.0f) {
            scroll.scrollToPending(preservedScroll);
        }
        scrollView = scroll;
        panel.add(scroll);
        root.add(panel);
        if (!model.cursorStack().isEmpty()) {
            ItemStack cursor = model.cursorStack();
            UiIcon icon = UiItemIcons.icon(cursor, atlas, model.itemId(cursor.item()));
            root.add(new UiItemCursorOverlay(icon, cursor.count(), drag.active()));
        }
        return root;
    }

    private UiNode buildEnchantingOptions(UiStrings strings, UiTheme theme) {
        UiColumn column = new UiColumn(theme.spacing().xs()).crossAlign(UiAlign.STRETCH);
        column.add(new UiLabel("Enchantments", UiTextRole.CAPTION).tone(UiTone.MUTED));
        UiRow row = new UiRow(theme.spacing().xs()).wrap(true);
        List<dev.modvoxel.engine.enchant.EnchantmentOffer> offers = model.enchantingOffers();
        for (int index = 0; index < offers.size(); index++) {
            var offer = offers.get(index);
            boolean selected = model.selectedEnchantOffer() == index;
            String label = offer.enchantment().path() + " " + toRoman(offer.level())
                    + " (" + offer.cost() + " levels)";
            final int offerIndex = index;
            UiButton button = new UiButton(label,
                    selected ? UiButton.Variant.PRIMARY : UiButton.Variant.SECONDARY,
                    () -> {
                        if (model.selectEnchantOffer(offerIndex)) {
                            rebuild();
                        }
                    });
            row.add(button);
        }
        column.add(row);
        return column;
    }

    private static String toRoman(int value) {
        int clamped = Math.max(1, value);
        String[] numerals = {"M", "CM", "D", "CD", "C", "XC", "L", "XL", "X", "IX", "V", "IV", "I"};
        int[] numbers = {1000, 900, 500, 400, 100, 90, 50, 40, 10, 9, 5, 4, 1};
        StringBuilder builder = new StringBuilder();
        for (int index = 0; index < numbers.length; index++) {
            while (clamped >= numbers[index]) {
                builder.append(numerals[index]);
                clamped -= numbers[index];
            }
        }
        return builder.toString();
    }

    private UiNode buildStonecutterOptions(UiStrings strings, UiTheme theme) {
        UiColumn column = new UiColumn(theme.spacing().xs()).crossAlign(UiAlign.STRETCH);
        column.add(new UiLabel(strings.text("container.output"), UiTextRole.CAPTION).tone(UiTone.MUTED));
        UiRow row = new UiRow(theme.spacing().xs()).wrap(true);
        for (dev.modvoxel.engine.crafting.StonecuttingResult option : model.stonecuttingOptions()) {
            ItemStack result = option.result();
            ResourceLocation resultId = model.itemId(result.item());
            boolean selected = model.workstationMenu() != null
                    && model.workstationMenu().selectedStonecuttingResult().map(resultId::equals).orElse(false);
            String label = model.displayName(result.item()) + " x" + result.count();
            UiButton button = new UiButton(
                    label,
                    selected ? UiButton.Variant.PRIMARY : UiButton.Variant.SECONDARY,
                    () -> {
                        if (model.selectStonecuttingResult(resultId)) {
                            rebuild();
                        }
                    });
            row.add(button);
        }
        column.add(row);
        return column;
    }

    private UiNode buildFurnace(UiStrings strings, UiTheme theme, float slotSize) {
        float furnaceSlot = Math.max(44.0f, Math.min(64.0f, slotSize));
        UiRow row = new UiRow(theme.spacing().lg()).crossAlign(UiAlign.CENTER).wrap(true);
        UiColumn input = new UiColumn(theme.spacing().xs()).crossAlign(UiAlign.CENTER);
        input.add(new UiLabel(strings.text("container.input"), UiTextRole.CAPTION).tone(UiTone.MUTED).singleLine());
        input.add(slotWidget(strings, 0, true, furnaceSlot, ""));
        row.add(input);

        UiColumn fuel = new UiColumn(theme.spacing().xs()).crossAlign(UiAlign.CENTER);
        fuel.add(new UiLabel(strings.text("container.fuel"), UiTextRole.CAPTION).tone(UiTone.MUTED).singleLine());
        fuel.add(slotWidget(strings, 1, true, furnaceSlot, ""));
        row.add(fuel);

        UiColumn progressColumn = new UiColumn(theme.spacing().xs());
        progressColumn.width(170.0f);
        ContainerModel.FurnaceProgress progress = model.progress();
        if (progress.burnTotal() > 0) {
            UiProgressBar burn = new UiProgressBar();
            burn.width(170.0f);
            burn.maximum(progress.burnTotal()).value(progress.burnRemaining()).tone(UiTone.WARNING)
                    .label(strings.text("container.fuel"))
                    .valueText(progress.burnRemaining() + " / " + progress.burnTotal());
            progressColumn.add(burn);
        }
        if (progress.cookTotal() > 0) {
            UiProgressBar cook = new UiProgressBar();
            cook.width(170.0f);
            cook.maximum(progress.cookTotal()).value(progress.cookProgress()).tone(UiTone.ACCENT)
                    .label(strings.text("container.progress"))
                    .valueText(progress.cookProgress() + " / " + progress.cookTotal());
            progressColumn.add(cook);
        } else {
            progressColumn.add(new UiLabel(strings.text("container.progress") + ": "
                    + progress.cookProgress(), UiTextRole.CAPTION).tone(UiTone.MUTED).singleLine());
        }
        row.add(progressColumn);

        UiColumn output = new UiColumn(theme.spacing().xs()).crossAlign(UiAlign.CENTER);
        output.add(new UiLabel(strings.text("container.output"), UiTextRole.CAPTION).tone(UiTone.MUTED).singleLine());
        output.add(slotWidget(strings, 2, true, furnaceSlot, "?"));
        row.add(output);
        return row;
    }

    private UiGrid playerGrid(int columns, float gap, float slotSize, int from, int count, UiStrings strings) {
        UiGrid grid = new UiGrid(columns, gap);
        for (int offset = 0; offset < count; offset++) {
            grid.add(slotWidget(strings, from + offset, false, slotSize, ""));
        }
        return grid;
    }

    private void close() {
        if (host() != null) {
            host().pop();
        }
    }

    private UiInventorySlot slotWidget(UiStrings strings, int index, boolean primarySide, float size, String placeholder) {
        ItemStack stack = model.slotStack(primarySide, index);
        SlotKey key = new SlotKey(primarySide, index);
        UiInventorySlot widget = new UiInventorySlot();
        widget.size(size, size);
        widget.id("cslot." + (primarySide ? "primary" : "player") + "." + index);
        widget.placeholder(placeholder);
        widget.selected(key.equals(drag.source()));
        widget.dropTarget(drag.active() && key.equals(drag.target()) && !key.equals(drag.source()));
        UiIcon icon = null;
        if (!stack.isEmpty()) {
            Item item = stack.item();
            icon = UiItemIcons.icon(stack, atlas, model.itemId(item));
            float durability = -1.0f;
            if (item.isDamageable() && item.maxDamage() > 0 && stack.damage() > 0) {
                durability = Math.max(0.0f, 1.0f - stack.damage() / (float) item.maxDamage());
            }
            String itemName = UiNames.display(model.itemId(item), strings.languageCode());
            widget.icon(icon, Integer.toString(stack.count()), durability, true);
            widget.tooltipTitle(itemName);
            widget.tooltipIcon(icon);
            widget.tooltip(InventoryItemSupport.tooltip(stack, model.itemId(item), strings));
            widget.accessibility("button", itemName);
        } else {
            widget.accessibility("button", strings.text("inv.slot.empty"));
        }
        bindings.add(new SlotBinding(key, widget));
        widget.onPress(event -> handlePress(key, event));
        widget.onDragMove(event -> {
            if (!drag.active()) {
                return false;
            }
            SlotKey hovered = slotAt(event.x(), event.y());
            if (drag.move(hovered, dragHandler)) {
                rebuild();
            }
            return true;
        });
        widget.onDragEnd(event -> {
            if (!drag.active()) {
                return false;
            }
            SlotKey hovered = slotAt(event.x(), event.y());
            drag.release(hovered, dragHandler);
            rebuild();
            return true;
        });
        widget.onLeft(() -> click(index, primarySide, false, false));
        widget.onRight(() -> click(index, primarySide, true, host() != null && host().shiftDown()));
        widget.onDouble(() -> click(index, primarySide, false, true));
        return widget;
    }

    private boolean handlePress(SlotKey key, UiPointerEvent event) {
        UiHost host = host();
        boolean shift = host != null && host.shiftDown();
        if (event.button() == UiPointerEvent.Button.RIGHT) {
            if (shift) {
                return false;
            }
            boolean changed = dragHandler.click(key, true, false);
            if (changed) {
                if (!model.cursorStack().isEmpty()) {
                    drag.beginDistribute(key, dragHandler);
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
        boolean started = drag.press(key, false, shift, dragHandler);
        if (started) {
            rebuild();
        }
        return started;
    }

    private SlotKey slotAt(float x, float y) {
        for (SlotBinding binding : bindings) {
            UiRect bounds = binding.widget().bounds();
            if (binding.widget().visible() && binding.widget().enabled() && bounds.contains(x, y)) {
                return binding.key();
            }
        }
        return null;
    }

    private void click(int index, boolean primarySide, boolean right, boolean quickMove) {
        if (drag.active()) {
            return;
        }
        boolean shift = quickMove || (host() != null && host().shiftDown());
        boolean changed = primarySide
                ? model.clickPrimary(index, right, shift)
                : model.clickPlayer(index, right, shift);
        if (changed) {
            rebuild();
        }
    }

}
