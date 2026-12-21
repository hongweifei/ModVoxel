package dev.modvoxel.client.ui;

import dev.modvoxel.client.text.TextAlignment;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * 确定性图标库：使用本地化标签和系列标题呈现分页语义物品/方块图标。用于 {@code --screen icons} 烟雾捕获和测试，以一目了然地检查完整的图标管线。左/右（或 PageUp/PageDown）更改页面。
 */
public final class IconGalleryScreen extends UiScreen {

    /** 一块画廊瓷砖。 */
    public record Entry(UiIcon icon, String label, String caption) {
        public Entry {
            Objects.requireNonNull(icon, "icon");
            label = label == null ? "" : label;
            caption = caption == null ? "" : caption;
        }
    }

    public static final int PAGE_SIZE = 56;

    private final List<Entry> entries;
    private int page;

    public IconGalleryScreen(List<Entry> entries) {
        super("icons");
        this.entries = entries == null ? List.of() : List.copyOf(entries);
    }

    public List<Entry> entries() {
        return entries;
    }

    public int page() {
        return page;
    }

    public int pageCount() {
        return Math.max(1, (entries.size() + PAGE_SIZE - 1) / PAGE_SIZE);
    }

    @Override
    public boolean opaque() {
        return true;
    }

    @Override
    public void drawBackdrop(UiPainter painter) {
        drawPageBackdrop(painter);
    }

    @Override
    public boolean onKey(UiHost host, UiKeyEvent event) {
        if (event.key() == UiKey.LEFT || event.key() == UiKey.PAGE_UP) {
            changePage(-1);
            return true;
        }
        if (event.key() == UiKey.RIGHT || event.key() == UiKey.PAGE_DOWN) {
            changePage(1);
            return true;
        }
        return false;
    }

    private void changePage(int delta) {
        int next = Math.max(0, Math.min(pageCount() - 1, page + delta));
        if (next != page) {
            page = next;
            rebuild();
        }
    }

    @Override
    protected UiNode build() {
        UiHost host = host();
        UiStrings strings = host.strings();
        UiTheme theme = host.theme();
        UiViewport viewport = host.viewport();
        int totalPages = pageCount();
        page = Math.max(0, Math.min(totalPages - 1, page));
        float margin = theme.spacing().md();
        float panelWidth = Math.min(viewport.virtualWidth() - margin * 2.0f, 1200.0f);
        float panelHeight = Math.min(viewport.virtualHeight() - margin * 2.0f, 700.0f);
        boolean compact = viewport.virtualHeight() < 640.0f || viewport.virtualWidth() < 860.0f;

        UiStack root = new UiStack();
        root.align(UiAlign.CENTER, UiAlign.CENTER);
        UiPanel panel = new UiPanel(UiPanel.Surface.RAISED).border(true).shadow(true)
                .radius(UiPanel.Radius.LG).borderTone(UiTone.BORDER_STRONG)
                .padding(compact ? theme.spacing().sm() : theme.spacing().lg())
                .gap(compact ? theme.spacing().xs() : theme.spacing().sm());
        panel.width(panelWidth).height(Math.max(280.0f, panelHeight));
        panel.id("icons.panel");

        UiRow header = new UiRow(theme.spacing().sm()).crossAlign(UiAlign.CENTER);
        UiRow titleRow = new UiRow(theme.spacing().xs()).crossAlign(UiAlign.CENTER);
        titleRow.add(new Glyph(UiGlyph.STAR, 20.0f, 20.0f));
        titleRow.add(new UiLabel(strings.text("icon.gallery.title"), UiTextRole.HEADING).singleLine());
        header.add(titleRow);
        UiLabel count = new UiLabel(strings.format("icon.gallery.count", entries.size(), PAGE_SIZE),
                UiTextRole.CAPTION).tone(UiTone.MUTED).singleLine();
        count.grow(1.0f);
        count.align(TextAlignment.RIGHT);
        header.add(count);
        UiButton close = UiButton.icon("", strings.text("common.close"), this::close).glyph(UiGlyph.CLOSE);
        close.id("icons.close");
        header.add(close);
        panel.add(header);
        if (!compact) {
            panel.add(new UiLabel(strings.text("icon.gallery.subtitle"), UiTextRole.CAPTION)
                    .tone(UiTone.MUTED).singleLine());
        }

        UiScrollView scroll = new UiScrollView();
        scroll.grow(1.0f);
        scroll.id("icons.scroll");
        if (entries.isEmpty()) {
            UiColumn empty = new UiColumn();
            empty.padding(theme.spacing().lg());
            empty.add(new UiLabel(strings.text("icon.gallery.empty"), UiTextRole.BODY).tone(UiTone.MUTED));
            scroll.setContent(empty);
        } else {
            int columns = viewport.virtualWidth() >= 1150.0f ? 8
                    : viewport.virtualWidth() >= 860.0f ? 6
                    : viewport.virtualWidth() >= 600.0f ? 4 : 3;
            UiGrid grid = new UiGrid(columns, compact ? theme.spacing().xs() : 6.0f);
            int from = page * PAGE_SIZE;
            int to = Math.min(entries.size(), from + PAGE_SIZE);
            for (int index = from; index < to; index++) {
                Entry entry = entries.get(index);
                grid.add(card(entry, theme));
            }
            UiColumn content = new UiColumn().crossAlign(UiAlign.STRETCH);
            content.add(grid);
            scroll.setContent(content);
        }
        panel.add(scroll);

        UiRow footer = new UiRow(theme.spacing().sm()).crossAlign(UiAlign.CENTER);
        UiButton prev = UiButton.secondary(strings.text("icon.gallery.prev"), () -> changePage(-1))
                .glyph(UiGlyph.BACK);
        prev.id("icons.prev").enabled(page > 0);
        footer.add(prev);
        UiLabel pageLabel = new UiLabel(strings.format("icon.gallery.page", page + 1, totalPages),
                UiTextRole.CAPTION).tone(UiTone.MUTED).singleLine();
        pageLabel.grow(1.0f);
        pageLabel.align(TextAlignment.CENTER);
        footer.add(pageLabel);
        UiButton next = UiButton.secondary(strings.text("icon.gallery.next"), () -> changePage(1))
                .glyph(UiGlyph.PLAY);
        next.id("icons.next").enabled(page + 1 < totalPages);
        footer.add(next);
        panel.add(footer);
        root.add(panel);
        return root;
    }

    private UiNode card(Entry entry, UiTheme theme) {
        UiPanel card = new UiPanel(UiPanel.Surface.SUNKEN).border(true).radius(UiPanel.Radius.SM)
                .padding(theme.spacing().xs()).gap(theme.spacing().xxs()).crossAlign(UiAlign.CENTER);
        card.height(72.0f);
        IconView view = new IconView(entry);
        view.size(40.0f, 40.0f);
        card.add(view);
        UiLabel name = new UiLabel(entry.label(), UiTextRole.LABEL).singleLine();
        name.align(TextAlignment.CENTER);
        card.add(name);
        return card;
    }

    private void close() {
        if (host() != null) {
            host().pop();
        }
    }

    private static final class Glyph extends UiNode {
        private final UiGlyph glyph;
        private final float width;
        private final float height;

        Glyph(UiGlyph glyph, float width, float height) {
            this.glyph = glyph;
            this.width = width;
            this.height = height;
        }

        @Override
        public UiSize measure(UiLayoutContext ctx, float availableWidth, float availableHeight) {
            return clampSize(width, height);
        }

        @Override
        public void draw(UiPainter painter) {
            UiGlyphs.draw(painter, glyph, bounds(), painter.theme().palette().accent(), 1.0f);
        }
    }

    private static final class IconView extends UiNode {
        private final Entry entry;

        IconView(Entry entry) {
            this.entry = entry;
            accessibility("img", entry.caption().isEmpty() ? entry.label()
                    : entry.label() + " \u00b7 " + entry.caption());
            tooltipTitle(entry.label());
            tooltip(entry.caption());
        }

        @Override
        public boolean focusable() {
            return true;
        }

        @Override
        public UiSize measure(UiLayoutContext ctx, float availableWidth, float availableHeight) {
            return clampSize(Math.min(40.0f, availableWidth), Math.min(40.0f, availableHeight));
        }

        @Override
        public void draw(UiPainter painter) {
            UiRect rect = bounds();
            if (rect.isEmpty()) {
                return;
            }
            UiTheme theme = painter.theme();
            painter.fillRound(rect, theme.radii().sm(), theme.palette().inputSurface(), 1.0f);
            painter.strokeRound(rect, theme.radii().sm(), theme.borders().regular(), theme.palette().border(), 0.8f);
            float inset = Math.max(1.5f, Math.min(rect.width(), rect.height()) * 0.04f);
            entry.icon().draw(painter, rect.inset(inset), 1.0f);
        }
    }
}
