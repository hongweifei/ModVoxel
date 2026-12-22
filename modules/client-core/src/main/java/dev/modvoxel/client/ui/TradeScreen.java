package dev.modvoxel.client.ui;

import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.client.ui.widget.UiGlyphNode;
import dev.modvoxel.client.world.ProceduralAtlas;

import java.util.List;
import java.util.Objects;

/**
 * 商人交易界面：分页展示报价、当前价格（声望/需求计算后的输入数量）、可交易/库存不足/售罄状态、
 * 选中项与确认交易按钮，支持单次和 Shift/批量模式。
 */
public final class TradeScreen extends UiScreen {

    private static final int PAGE_SIZE = 4;
    private final TradeModel model;
    private final ProceduralAtlas atlas;
    private final Runnable onClosed;
    private int page;
    private boolean bulk;

    public TradeScreen(TradeModel model, ProceduralAtlas atlas, Runnable onClosed) {
        super("trade");
        this.model = Objects.requireNonNull(model, "model");
        this.atlas = atlas;
        this.onClosed = onClosed;
    }

    public TradeModel model() {
        return model;
    }

    public int page() {
        return page;
    }

    public boolean bulk() {
        return bulk;
    }

    @Override
    public String initialFocusId() {
        return "trade.confirm";
    }

    @Override
    public void drawBackdrop(UiPainter painter) {
        drawScrim(painter, 1.0f);
    }

    @Override
    public void onClose() {
        model.close();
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
        float margin = theme.spacing().md();
        float panelWidth = Math.min(viewport.virtualWidth() - margin * 2.0f, 760.0f);
        float panelHeight = Math.min(viewport.virtualHeight() - margin * 2.0f, 620.0f);

        UiStack root = new UiStack();
        UiPanel panel = new UiPanel(UiPanel.Surface.RAISED);
        panel.radius(UiPanel.Radius.LG).shadow(true).padding(theme.spacing().lg())
                .gap(theme.spacing().sm()).width(panelWidth).height(Math.max(280.0f, panelHeight));
        panel.id("trade.panel");

        UiRow header = new UiRow(theme.spacing().sm()).crossAlign(UiAlign.CENTER);
        UiRow title = new UiRow(theme.spacing().xs()).crossAlign(UiAlign.CENTER);
        title.add(new UiGlyphNode(UiGlyph.INVENTORY, 20.0f, 20.0f, UiTone.ACCENT));
        title.add(new UiLabel(strings.text("trade.title"), UiTextRole.HEADING).singleLine());
        header.add(title);
        header.add(UiSpacer.flexible());
        UiButton close = UiButton.icon("", strings.text("common.close"), this::close).glyph(UiGlyph.CLOSE);
        close.id("trade.close");
        header.add(close);
        panel.add(header);

        String profile = strings.format("trade.profile",
                model.profession().toString(), model.level(), model.xp(), model.reputation());
        panel.add(new UiLabel(profile, UiTextRole.CAPTION).tone(UiTone.MUTED).singleLine());
        panel.add(UiSeparator.horizontal());

        if (model.offers().isEmpty()) {
            panel.add(new UiLabel(strings.text("trade.no_offers"), UiTextRole.BODY)
                    .tone(UiTone.WARNING).wrap(true));
        } else {
            int pages = model.pageCount(PAGE_SIZE);
            page = Math.max(0, Math.min(page, pages - 1));
            List<Integer> indices = model.pageIndices(page, PAGE_SIZE);
            UiColumn rows = new UiColumn(theme.spacing().xs()).crossAlign(UiAlign.STRETCH);
            for (int index : indices) {
                TradeModel.Offer offer = model.offers().get(index);
                boolean selected = index == model.selectedIndex();
                String state = offer.outOfStock()
                        ? strings.text("trade.out_of_stock")
                        : (model.isTradable(index)
                        ? strings.text("trade.tradable") : strings.text("trade.unaffordable"));
                String label = strings.format("trade.offer",
                        display(strings, offer.inputA()), offer.costA(),
                        offer.hasSecondInput()
                                ? " + " + display(strings, offer.inputB()) + " x" + offer.costB()
                                : "",
                        display(strings, offer.output()), offer.output().count(), state);
                final int offerIndex = index;
                UiButton row = new UiButton(label,
                        selected ? UiButton.Variant.PRIMARY : UiButton.Variant.SECONDARY,
                        () -> {
                            model.selectOffer(offerIndex);
                            rebuild();
                        });
                row.id("trade.offer." + index);
                rows.add(row);
            }
            panel.add(rows);

            UiRow pager = new UiRow(theme.spacing().xs()).crossAlign(UiAlign.CENTER);
            UiButton previous = new UiButton(strings.text("trade.previous"),
                    UiButton.Variant.SECONDARY, () -> {
                        if (page > 0) {
                            page--;
                            rebuild();
                        }
                    });
            previous.id("trade.previous");
            previous.enabled(page > 0);
            pager.add(previous);
            pager.add(new UiLabel(strings.format("trade.page", page + 1, pages), UiTextRole.CAPTION)
                    .tone(UiTone.MUTED));
            UiButton next = new UiButton(strings.text("trade.next"),
                    UiButton.Variant.SECONDARY, () -> {
                        if (page + 1 < pages) {
                            page++;
                            rebuild();
                        }
                    });
            next.id("trade.next");
            next.enabled(page + 1 < pages);
            pager.add(next);
            pager.add(UiSpacer.flexible());
            pager.add(new UiButton(
                    bulk ? strings.text("trade.mode.bulk") : strings.text("trade.mode.single"),
                    bulk ? UiButton.Variant.PRIMARY : UiButton.Variant.SECONDARY,
                    () -> {
                        bulk = !bulk;
                        rebuild();
                    }).id("trade.mode"));
            panel.add(pager);
        }

        panel.add(UiSpacer.flexible());
        panel.add(UiSeparator.horizontal());
        UiRow actions = new UiRow(theme.spacing().sm()).crossAlign(UiAlign.CENTER);
        if (!model.lastRejection().isEmpty()) {
            actions.add(new UiLabel(model.lastRejection(), UiTextRole.CAPTION)
                    .tone(UiTone.WARNING).singleLine());
        } else {
            actions.add(new UiLabel(strings.text("trade.hint"), UiTextRole.CAPTION)
                    .tone(UiTone.MUTED).singleLine());
        }
        actions.add(UiSpacer.flexible());
        boolean canConfirm = model.selectedIndex() >= 0 && model.selectedOffer() != null
                && (model.isTradable(model.selectedIndex()) || !model.isLocal());
        UiButton confirm = new UiButton(
                bulk ? strings.text("trade.confirm.bulk") : strings.text("trade.confirm"),
                UiButton.Variant.PRIMARY,
                () -> {
                    model.confirmSelected(bulk);
                    rebuild();
                });
        confirm.id("trade.confirm");
        confirm.enabled(canConfirm);
        actions.add(confirm);
        panel.add(actions);
        root.add(panel);
        return root;
    }

    private String display(UiStrings strings, ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return "";
        }
        return UiNames.display(model.itemId(stack.item()), strings.languageCode());
    }

    private void close() {
        if (host() != null) {
            host().pop();
        }
    }
}
