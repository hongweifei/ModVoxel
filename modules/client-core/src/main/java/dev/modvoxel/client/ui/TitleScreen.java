package dev.modvoxel.client.ui;

import dev.modvoxel.client.text.TextAlignment;

import java.util.Objects;

/**
 * 主菜单：徽章+字标标题，带有右对齐的语言/主题快速切换、垂直居中的操作菜单和摘要卡，以及固定在安全区域底部的页脚。全视口背景是主题感知的（暗/亮/高对比度），由平滑的天空渐变、小太阳或月亮、黑暗主题中的稀疏星星、阶梯状体素云和遥远的块状山脊组成。紧凑/肖像视口切换到居中单列菜单，没有字幕或侧卡，因此每个操作都保持可见。
 */
public final class TitleScreen extends UiScreen {

    private final String worldName;
    private final long seed;
    private final int modCount;
    private final String version;
    private final Runnable onPlay;
    private final Runnable onWorlds;
    private final Runnable onSettings;
    private final Runnable onQuit;
    private final Runnable onCycleLanguage;
    private final Runnable onCycleTheme;

    public TitleScreen(
            String worldName,
            long seed,
            int modCount,
            String version,
            Runnable onPlay,
            Runnable onWorlds,
            Runnable onSettings,
            Runnable onQuit) {
        this(worldName, seed, modCount, version, onPlay, onWorlds, onSettings, onQuit, null, null);
    }

    public TitleScreen(
            String worldName,
            long seed,
            int modCount,
            String version,
            Runnable onPlay,
            Runnable onWorlds,
            Runnable onSettings,
            Runnable onQuit,
            Runnable onCycleLanguage,
            Runnable onCycleTheme) {
        super("title");
        this.worldName = worldName == null ? "" : worldName;
        this.seed = seed;
        this.modCount = Math.max(0, modCount);
        this.version = version == null ? "" : version;
        this.onPlay = onPlay;
        this.onWorlds = onWorlds;
        this.onSettings = onSettings;
        this.onQuit = onQuit;
        this.onCycleLanguage = onCycleLanguage;
        this.onCycleTheme = onCycleTheme;
    }

    @Override
    public boolean closable() {
        return false;
    }

    @Override
    public boolean opaque() {
        return true;
    }

    @Override
    public String initialFocusId() {
        return "title.play";
    }

    @Override
    protected UiNode build() {
        UiHost host = host();
        UiStrings strings = host.strings();
        UiTheme theme = host.theme();
        UiViewport viewport = host.viewport();
        boolean compact = viewport.breakpoint() == UiViewport.Breakpoint.COMPACT;
        boolean shortViewport = viewport.virtualHeight() < 430.0f;
        boolean narrow = viewport.virtualWidth() < 1100.0f;
        float verticalPadBase = shortViewport ? theme.spacing().sm() : theme.spacing().xl();
        float safePad = verticalPadBase
                + Math.max(viewport.safeRect().y(), viewport.virtualHeight() - viewport.safeRect().y1());
        float horizontalPad = (shortViewport ? theme.spacing().md() : theme.spacing().xl())
                + Math.max(viewport.safeRect().x(), viewport.virtualWidth() - viewport.safeRect().x1());
        float contentWidth = Math.min(1120.0f, Math.max(280.0f, viewport.virtualWidth() - horizontalPad * 2.0f));
        float menuWidth = compact
                ? Math.min(contentWidth, 420.0f)
                : Math.min(shortViewport ? 340.0f : 380.0f,
                Math.max(280.0f, Math.min(contentWidth, contentWidth * 0.44f)));

        UiColumn outer = new UiColumn(0.0f);
        outer.padding(new UiInsets(safePad, horizontalPad, safePad, horizontalPad));
        outer.crossAlign(UiAlign.CENTER);

        UiColumn page = new UiColumn(shortViewport ? theme.spacing().xs() : theme.spacing().md());
        page.width(contentWidth);
        page.grow(1.0f);
        page.crossAlign(UiAlign.STRETCH);

        // 标题：品牌位于左侧，快速切换与内容边缘右对齐。
        UiRow header = new UiRow(theme.spacing().sm()).crossAlign(UiAlign.CENTER);
        UiRow brand = new UiRow(theme.spacing().sm()).crossAlign(UiAlign.CENTER);
        brand.grow(1.0f);
        float emblemSize = shortViewport ? 38.0f : (compact ? 48.0f : 58.0f);
        LogoEmblem emblem = new LogoEmblem();
        emblem.size(emblemSize, emblemSize);
        brand.add(emblem);
        UiColumn brandText = new UiColumn(2.0f);
        brandText.grow(1.0f);
        UiLabel wordmark = new UiLabel(strings.text("app.title"),
                shortViewport ? UiTextRole.TITLE : UiTextRole.DISPLAY);
        wordmark.tone(UiTone.ACCENT).wrap(false).id("title.wordmark");
        brandText.add(wordmark);
        if (!shortViewport) {
            brandText.add(new UiLabel(strings.format("title.version", version, strings.text("title.ui")),
                    UiTextRole.CAPTION).tone(UiTone.MUTED).singleLine());
        }
        if (!shortViewport && !compact) {
            brandText.add(new UiLabel(strings.text("title.tagline"), UiTextRole.BODY)
                    .tone(UiTone.MUTED).singleLine());
        }
        brand.add(brandText);
        header.add(brand);

        UiRow toggles = new UiRow(theme.spacing().xs()).crossAlign(UiAlign.CENTER);
        UiButton language = UiButton.icon("", strings.text("title.language.tip"),
                onCycleLanguage != null ? onCycleLanguage : () -> cycleLanguage(host)).glyph(UiGlyph.LANGUAGE);
        language.id("title.language").tooltipTitle(strings.text("title.language.tip"))
                .tooltip(strings.text("title.language.current") + ": "
                        + UiStrings.language(host.strings().languageCode()).nativeName());
        toggles.add(language);
        UiButton themeToggle = UiButton.icon("", strings.text("title.theme.tip"),
                onCycleTheme != null ? onCycleTheme : () -> cycleTheme(host)).glyph(UiGlyph.STAR);
        themeToggle.id("title.theme").tooltipTitle(strings.text("title.theme.tip"))
                .tooltip(strings.text("title.theme.current") + ": " + host.theme().id());
        toggles.add(themeToggle);
        header.add(toggles);
        page.add(header);

        UiColumn stage = new UiColumn(theme.spacing().sm()).crossAlign(UiAlign.STRETCH);
        stage.grow(1.0f);
        stage.mainAlign(UiAlign.CENTER);

        UiRow body = new UiRow(theme.spacing().lg()).crossAlign(UiAlign.START);
        body.mainAlign(compact ? UiAlign.CENTER : UiAlign.START);
        UiColumn menu = new UiColumn(shortViewport ? theme.spacing().xxs() : theme.spacing().xs());
        menu.width(menuWidth);
        menu.crossAlign(UiAlign.STRETCH);
        String playLabel = strings.text(worldName.isEmpty() ? "title.singleplayer" : "title.continue");
        UiButton play = UiButton.primary(playLabel, onPlay).glyph(UiGlyph.PLAY);
        play.id("title.play").accessibility("button", strings.text("title.continue"));
        if (!shortViewport) {
            play.subtitle(worldName.isEmpty() ? strings.text("title.play.subtitle.new")
                    : strings.text("title.play.subtitle.current"));
        }
        menu.add(play);

        UiButton worlds = UiButton.secondary(strings.text("title.world_select"), onWorlds).glyph(UiGlyph.WORLDS);
        worlds.id("title.worlds");
        if (!shortViewport) {
            worlds.subtitle(strings.text("title.worlds.subtitle"));
        }
        menu.add(worlds);

        UiButton multiplayer = UiButton.secondary(strings.text("title.multiplayer"), null).glyph(UiGlyph.MULTIPLAYER);
        multiplayer.id("title.multiplayer")
                .enabled(false, strings.text("title.multiplayer.reason"))
                .tooltipTitle(strings.text("title.multiplayer"))
                .tooltip(strings.text("title.multiplayer.reason"));
        if (!shortViewport) {
            multiplayer.subtitle(strings.text("title.multiplayer.reason"));
        }
        menu.add(multiplayer);

        UiButton settings = UiButton.secondary(strings.text("title.settings"), onSettings).glyph(UiGlyph.SETTINGS);
        settings.id("title.settings");
        if (!shortViewport) {
            settings.subtitle(strings.text("title.settings.subtitle"));
        }
        menu.add(settings);

        UiButton quit = UiButton.secondary(strings.text("title.quit"), onQuit).glyph(UiGlyph.QUIT);
        quit.id("title.quit");
        if (!shortViewport) {
            quit.subtitle(strings.text("title.quit.subtitle"));
        }
        menu.add(quit);
        body.add(menu);

        if (!shortViewport && !compact) {
            UiColumn side = new UiColumn(theme.spacing().sm()).crossAlign(UiAlign.STRETCH);
            side.width(Math.max(260.0f, contentWidth - menuWidth - theme.spacing().lg()));
            side.add(buildWorldCard(strings, theme));
            if (!narrow) {
                side.add(buildNewsCard(strings, theme));
                side.add(buildModsCard(strings, theme));
            }
            body.add(side);
        }
        stage.add(body);
        page.add(stage);

        UiRow footer = new UiRow(theme.spacing().sm()).crossAlign(UiAlign.CENTER);
        String summary = worldName.isEmpty()
                ? strings.format("title.seed", seed)
                : worldName + "  \u00b7  " + strings.format("title.seed", seed);
        footer.add(new UiLabel(summary, UiTextRole.CAPTION).tone(UiTone.MUTED).singleLine());
        footer.add(new UiLabel(strings.format("title.mods_loaded", modCount), UiTextRole.CAPTION)
                .tone(UiTone.MUTED).singleLine());
        footer.add(UiSpacer.flexible());
        if (!shortViewport && !compact) {
            footer.add(new UiLabel(strings.text("title.hints"), UiTextRole.CAPTION)
                    .tone(UiTone.MUTED).singleLine());
        }
        page.add(footer);

        outer.add(page);
        return outer;
    }

    private UiNode buildWorldCard(UiStrings strings, UiTheme theme) {
        UiPanel card = new UiPanel(UiPanel.Surface.OVERLAY).border(true).borderTone(UiTone.BORDER_STRONG)
                .radius(UiPanel.Radius.MD).padding(theme.spacing().md()).gap(theme.spacing().xs());
        card.id("title.world_card");
        UiRow title = new UiRow(theme.spacing().xs()).crossAlign(UiAlign.CENTER);
        title.add(new CardGlyph(UiGlyph.WORLDS, 16.0f));
        title.add(new UiLabel(strings.text("title.world_card.title"), UiTextRole.CAPTION).tone(UiTone.ACCENT)
                .singleLine());
        card.add(title);
        card.add(new UiLabel(worldName.isEmpty() ? strings.text("title.singleplayer") : worldName,
                UiTextRole.HEADING).singleLine());
        card.add(worldInfoRow(strings.text("title.world_card.seed"), Long.toString(seed), theme));
        card.add(worldInfoRow(strings.text("title.world_card.mods"), Integer.toString(modCount), theme));
        card.add(new UiLabel(strings.text("title.world_card.detail"), UiTextRole.CAPTION)
                .tone(UiTone.MUTED).wrap(true));
        return card;
    }

    private UiNode worldInfoRow(String key, String value, UiTheme theme) {
        UiRow row = new UiRow(theme.spacing().sm()).crossAlign(UiAlign.CENTER);
        UiLabel keyLabel = new UiLabel(key, UiTextRole.CAPTION).tone(UiTone.MUTED).singleLine();
        keyLabel.grow(1.0f);
        row.add(keyLabel);
        row.add(new UiLabel(value, UiTextRole.BODY).singleLine());
        return row;
    }

    private UiNode buildNewsCard(UiStrings strings, UiTheme theme) {
        UiPanel card = new UiPanel(UiPanel.Surface.SUNKEN).border(true).radius(UiPanel.Radius.MD)
                .padding(theme.spacing().md()).gap(theme.spacing().xs());
        card.id("title.news_card");
        UiRow title = new UiRow(theme.spacing().xs()).crossAlign(UiAlign.CENTER);
        title.add(new CardGlyph(UiGlyph.STAR, 16.0f));
        title.add(new UiLabel(strings.text("title.news.title"), UiTextRole.CAPTION).tone(UiTone.ACCENT)
                .singleLine());
        card.add(title);
        for (int index = 1; index <= 4; index++) {
            UiRow line = new UiRow(theme.spacing().xs()).crossAlign(UiAlign.START);
            UiLabel dot = new UiLabel("\u2022", UiTextRole.BODY).tone(UiTone.ACCENT).singleLine();
            line.add(dot);
            UiLabel text = new UiLabel(strings.text("title.news.line" + index), UiTextRole.CAPTION)
                    .tone(UiTone.DEFAULT).wrap(true);
            text.grow(1.0f);
            line.add(text);
            card.add(line);
        }
        return card;
    }

    private UiNode buildModsCard(UiStrings strings, UiTheme theme) {
        UiRow row = new UiRow(theme.spacing().sm()).crossAlign(UiAlign.CENTER);
        row.add(new CardGlyph(UiGlyph.MODS, 18.0f));
        UiColumn text = new UiColumn(0.0f);
        text.grow(1.0f);
        text.add(new UiLabel(strings.format("title.mods_loaded", modCount), UiTextRole.BODY).singleLine());
        text.add(new UiLabel(strings.text("title.mods.detail"), UiTextRole.CAPTION).tone(UiTone.MUTED)
                .wrap(true));
        row.add(text);
        UiPanel card = new UiPanel(UiPanel.Surface.OVERLAY).border(true).borderTone(UiTone.BORDER_STRONG)
                .radius(UiPanel.Radius.MD).padding(theme.spacing().sm());
        card.id("title.mods_card");
        card.add(row);
        return card;
    }

    private static void cycleLanguage(UiHost host) {
        String next = UiStrings.ENGLISH.equals(host.strings().languageCode())
                ? UiStrings.SIMPLIFIED_CHINESE : UiStrings.ENGLISH;
        host.setStrings(UiStrings.of(next));
    }

    private static void cycleTheme(UiHost host) {
        String current = host.theme().id();
        if (UiTheme.DARK.id().equals(current)) {
            host.setTheme(UiTheme.LIGHT);
        } else if (UiTheme.LIGHT.id().equals(current)) {
            host.setTheme(UiTheme.HIGH_CONTRAST);
        } else {
            host.setTheme(UiTheme.DARK);
        }
    }

    @Override
    public void drawBackdrop(UiPainter painter) {
        UiTheme theme = painter.theme();
        UiViewport viewport = painter.viewport();
        UiTheme.Palette palette = theme.palette();
        float width = viewport.virtualWidth();
        float height = viewport.virtualHeight();
        float time = painter.reducedMotion() ? 0.0f : painter.timeSeconds();
        UiRect canvas = viewport.canvas();

        boolean dark = theme.dark();
        boolean hc = theme.highContrast();
        int skyTop;
        int skyBottom;
        int horizonGlow;
        int farRidge;
        int nearRidge;
        int farRidge2;
        int cloudColor;
        int footerFade;
        if (hc) {
            skyTop = palette.surface();
            skyBottom = palette.surface();
            horizonGlow = palette.accent();
            farRidge = palette.surfaceRaised();
            farRidge2 = palette.surfaceSunken();
            nearRidge = palette.surfaceSunken();
            cloudColor = palette.text();
            footerFade = palette.surfaceSunken();
        } else if (dark) {
            skyTop = UiColors.mix(palette.surfaceSunken(), palette.focus(), 0.10f);
            skyBottom = UiColors.mix(palette.surface(), palette.accent(), 0.12f);
            horizonGlow = UiColors.mix(palette.accent(), palette.surface(), 0.62f);
            farRidge = UiColors.mix(palette.surfaceRaised(), palette.scrim(), 0.34f);
            farRidge2 = UiColors.mix(palette.surfaceSunken(), palette.scrim(), 0.22f);
            nearRidge = UiColors.mix(palette.surfaceSunken(), palette.scrim(), 0.42f);
            cloudColor = UiColors.mix(palette.surfaceRaised(), palette.text(), 0.26f);
            footerFade = palette.scrim();
        } else {
            skyTop = UiColors.mix(palette.focus(), palette.surfaceRaised(), 0.66f);
            skyBottom = UiColors.mix(palette.accent(), palette.surfaceRaised(), 0.86f);
            horizonGlow = UiColors.mix(palette.warning(), palette.surfaceRaised(), 0.48f);
            farRidge = UiColors.mix(palette.focus(), palette.surfaceSunken(), 0.76f);
            farRidge2 = UiColors.mix(palette.accent(), palette.surfaceSunken(), 0.62f);
            nearRidge = UiColors.mix(palette.accentPressed(), palette.surfaceSunken(), 0.48f);
            cloudColor = palette.surfaceRaised();
            footerFade = palette.surfaceSunken();
        }

        painter.gradient(canvas, skyTop, skyBottom, 1.0f, 1.0f);
        if (!hc) {
            UiRect glow = new UiRect(0.0f, height * 0.42f, width, height * 0.34f);
            painter.gradient(glow, horizonGlow, skyBottom, dark ? 0.22f : 0.30f, 0.0f);
        }

        // 右上方附近的小型太阳/月亮构图；从来没有一个巨大的光盘。
        float sunRadius = Math.max(14.0f, Math.min(width, height) * 0.052f);
        float sunX = width * 0.78f;
        float sunY = height * 0.26f;
        int sunColor = hc ? palette.accent()
                : (dark ? UiColors.mix(palette.warning(), palette.surfaceRaised(), 0.35f)
                : UiColors.mix(palette.warning(), palette.surfaceRaised(), 0.72f));
        painter.circle(sunX, sunY, sunRadius * (dark ? 1.9f : 1.65f), horizonGlow,
                dark ? 0.10f : (hc ? 0.18f : 0.22f), 32);
        painter.circle(sunX, sunY, sunRadius, sunColor, dark ? 0.80f : (hc ? 0.85f : 0.95f), 32);

        // 仅在非高对比度黑暗主题中出现稀疏星星。
        if (dark && !hc) {
            for (int index = 0; index < 30; index++) {
                float sx = hash01(index * 17 + 3) * width;
                float sy = hash01(index * 29 + 7) * height * 0.46f;
                float size = 1.4f + hash01(index * 13 + 5) * 1.6f;
                float twinkle = painter.reducedMotion() ? 0.50f
                        : 0.28f + 0.32f * (float) Math.sin(time * 1.3f + index * 1.7f);
                painter.fill(new UiRect(sx, sy, size, size), palette.text(), twinkle);
            }
        }

        // 确定性阶梯体素云；运动减少时静态。
        int[] cloudCounts = {5, 4, 3};
        for (int layer = 0; layer < 3; layer++) {
            float cloudY = height * (0.15f + layer * 0.11f);
            float speed = 6.0f + layer * 5.0f;
            float alpha = hc ? 0.10f : (dark ? 0.07f + layer * 0.035f : 0.28f + layer * 0.10f);
            for (int index = 0; index < cloudCounts[layer]; index++) {
                float span = width + 340.0f;
                float baseX = hash01(layer * 31 + index * 17 + 1) * span;
                float x = (baseX - time * speed) % span;
                if (x < -340.0f) {
                    x += span;
                }
                float w = 120.0f + hash01(layer * 7 + index * 11) * 170.0f;
                float h = 12.0f + layer * 5.0f;
                painter.fill(new UiRect(x, cloudY, w, h), cloudColor, alpha);
                painter.fill(new UiRect(x + w * 0.16f, cloudY - h * 0.55f, w * 0.46f, h * 0.55f),
                        cloudColor, alpha);
                painter.fill(new UiRect(x + w * 0.54f, cloudY - h * 0.28f, w * 0.28f, h * 0.28f),
                        cloudColor, alpha);
            }
        }

        // 阶梯式体素地平线脊（内容后面的轮廓），绝不是全高的墙。
        drawRidge(painter, width, height, 0.72f, 13, 0.055f, farRidge, dark ? 0.32f : (hc ? 0.45f : 0.50f), 11);
        drawRidge(painter, width, height, 0.81f, 17, 0.070f, farRidge2, dark ? 0.46f : (hc ? 0.70f : 0.66f), 23);
        drawRidge(painter, width, height, 0.90f, 21, 0.085f, nearRidge, dark ? 0.62f : (hc ? 0.90f : 0.80f), 31);

        // 平滑的页脚淡入主题表面，使页脚文本保持可读。
        painter.gradient(new UiRect(0.0f, height * 0.64f, width, height * 0.36f),
                footerFade, footerFade, 0.0f, hc ? 0.70f : 0.88f);
    }

    private static void drawRidge(UiPainter painter, float width, float height, float baseline,
            int columns, float maxHeightFraction, int color, float alpha, int salt) {
        float columnWidth = width / columns;
        float baselineY = height * baseline;
        for (int column = -1; column <= columns; column++) {
            float h01 = hash01(column * 37 + salt);
            float blocks = 1.0f + (float) Math.floor(h01 * 3.0f);
            float blockHeight = height * maxHeightFraction * (0.45f + hash01(column * 19 + salt * 3) * 0.55f);
            float x = column * columnWidth;
            for (int level = 0; level < blocks; level++) {
                float inset = level * columnWidth * 0.12f;
                painter.fill(new UiRect(x + inset, baselineY - (level + 1) * blockHeight,
                        columnWidth * 0.96f - inset * 2.0f, blockHeight + 0.5f), color, alpha);
            }
        }
        painter.fill(new UiRect(0.0f, baselineY, width, height - baselineY), color, alpha);
    }

    private static float hash01(int value) {
        int x = value * 0x9E3779B9;
        x ^= x >>> 16;
        x *= 0x7FEB352D;
        x ^= x >>> 15;
        x *= 0x846CA68B;
        x ^= x >>> 16;
        return (x & 0xFFFFFF) / (float) 0xFFFFFF;
    }

    @Override
    public boolean onKey(UiHost host, UiKeyEvent event) {
        if (event.key() == UiKey.ESCAPE) {
            if (onQuit != null) {
                onQuit.run();
            }
            return true;
        }
        return false;
    }

    private static final class CardGlyph extends UiNode {
        private final UiGlyph glyph;

        CardGlyph(UiGlyph glyph, float size) {
            this.glyph = glyph;
            size(size, size);
        }

        @Override
        public UiSize measure(UiLayoutContext ctx, float availableWidth, float availableHeight) {
            float w = hasFixedWidth() ? preferredWidth() : 16.0f;
            float h = hasFixedHeight() ? preferredHeight() : 16.0f;
            return clampSize(Math.min(w, availableWidth), Math.min(h, availableHeight));
        }

        @Override
        public void draw(UiPainter painter) {
            UiGlyphs.draw(painter, glyph, bounds(), painter.theme().palette().accent(), 1.0f);
        }
    }

    private static final class LogoEmblem extends UiNode {
        LogoEmblem() {
            accessibility("img", "ModVoxel emblem");
        }

        @Override
        public UiSize measure(UiLayoutContext ctx, float availableWidth, float availableHeight) {
            float w = hasFixedWidth() ? preferredWidth() : 58.0f;
            float h = hasFixedHeight() ? preferredHeight() : 58.0f;
            return clampSize(Math.min(w, availableWidth), Math.min(h, availableHeight));
        }

        @Override
        public void draw(UiPainter painter) {
            UiRect rect = bounds();
            if (rect.isEmpty()) {
                return;
            }
            UiTheme theme = painter.theme();
            UiTheme.Palette palette = theme.palette();
            float unit = Math.min(rect.width(), rect.height()) / 58.0f;
            float cx = rect.centerX();
            float cy = rect.centerY();
            painter.circle(cx, cy, 28.0f * unit, palette.accent(), 0.14f, 24);
            float s = 19.0f * unit;
            float top = cy - s * 0.95f;
            float midY = cy - s * 0.15f;
            float bottom = cy + s * 1.3f;
            float left = cx - s;
            float right = cx + s;
            int topColor = UiColors.mix(palette.accent(), palette.surfaceRaised(), 0.42f);
            int leftColor = UiColors.mix(palette.accent(), palette.accentPressed(), 0.45f);
            int rightColor = UiColors.mix(palette.accent(), palette.accentPressed(), 0.82f);
            painter.fillQuad(cx, top, right, midY, cx, cy + s * 0.65f, left, midY, topColor, 1.0f);
            painter.fillQuad(left, midY, cx, cy + s * 0.65f, cx, bottom, left, cy + s * 0.75f, leftColor, 1.0f);
            painter.fillQuad(cx, cy + s * 0.65f, right, midY, right, cy + s * 0.75f, cx, bottom, rightColor, 1.0f);
            painter.fillQuad(cx, cy - s * 0.28f, cx + s * 0.42f, cy, cx, cy + s * 0.3f, cx - s * 0.42f, cy,
                    palette.surfaceRaised(), 0.24f);
            painter.fillQuad(cx, cy - s * 0.05f, cx + s * 0.2f, cy + s * 0.12f, cx, cy + s * 0.3f, cx - s * 0.2f,
                    cy + s * 0.12f, palette.scrim(), 0.42f);
            float t = painter.reducedMotion() ? 0.0f : painter.timeSeconds();
            for (int index = 0; index < 4; index++) {
                double angle = t * 0.8 + index * Math.PI * 0.5;
                float sx = cx + (float) Math.cos(angle) * 26.0f * unit;
                float sy = cy + (float) Math.sin(angle) * 15.0f * unit - 2.0f * unit;
                painter.circle(sx, sy, 2.2f * unit, palette.focus(), 0.85f, 10);
            }
        }
    }
}
