package dev.modvoxel.client.ui;

import dev.modvoxel.client.text.TextField;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * 世界选择/创建界面：列出活动的世界以及平台保存目录中的保存，使用名称和种子创建新的世界，加载现有保存并在破坏性确认对话框后删除保存。内置空状态、验证、键盘/触摸和响应式面板大小调整。
 */
public final class WorldSelectScreen extends UiScreen {

    private static final int NAME_MAX = 48;
    private static final int SEED_MAX = 32;

    private final WorldAccess access;
    private final Runnable onClosed;
    private final Runnable onEnterWorld;
    private UiScrollView scrollView;
    private final TextField nameField = new TextField("worlds.name", "", "My World", NAME_MAX,
            value -> !value.isBlank() && value.trim().length() <= NAME_MAX);
    private final TextField seedField = new TextField("worlds.seed", "", "", SEED_MAX);
    private String statusMessage = "";
    private boolean statusError;

    public WorldSelectScreen(WorldAccess access, Runnable onClosed, Runnable onEnterWorld) {
        super("worlds");
        this.access = Objects.requireNonNull(access, "access");
        this.onClosed = onClosed;
        this.onEnterWorld = onEnterWorld;
    }

    public String statusMessage() {
        return statusMessage;
    }

    public boolean statusError() {
        return statusError;
    }

    public TextField nameField() {
        return nameField;
    }

    public TextField seedField() {
        return seedField;
    }

    @Override
    public String initialFocusId() {
        return "worlds.name";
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
    public void onClose() {
        if (onClosed != null) {
            onClosed.run();
        }
    }

    @Override
    public boolean onBack() {
        return false;
    }

    @Override
    protected UiNode build() {
        UiHost host = host();
        UiStrings strings = host.strings();
        UiTheme theme = host.theme();
        UiViewport viewport = host.viewport();
        float preservedScroll = scrollView == null ? 0.0f : scrollView.scrollOffset();
        float margin = theme.spacing().md();
        float panelWidth = Math.min(viewport.virtualWidth() - margin * 2.0f, 960.0f);
        float maxHeight = Math.max(240.0f, viewport.virtualHeight() - margin * 2.0f);
        float padding = viewport.virtualWidth() < 720.0f ? theme.spacing().md() : theme.spacing().lg();
        List<WorldSave> worlds = access.list();
        WorldSave current = access.current();

        UiStack root = new UiStack();
        root.align(UiAlign.CENTER, UiAlign.CENTER);
        UiPanel panel = new UiPanel(UiPanel.Surface.RAISED);
        panel.radius(UiPanel.Radius.LG).shadow(true).padding(padding).gap(theme.spacing().sm())
                .borderTone(UiTone.BORDER_STRONG);
        panel.width(panelWidth);
        panel.maxHeight(maxHeight);
        panel.id("worlds.panel");

        UiRow header = new UiRow(theme.spacing().sm()).crossAlign(UiAlign.CENTER);
        UiColumn titleColumn = new UiColumn(2.0f);
        titleColumn.grow(1.0f);
        titleColumn.add(new UiLabel(strings.text("worlds.title"), UiTextRole.HEADING).singleLine());
        titleColumn.add(new UiLabel(strings.text("worlds.subtitle"), UiTextRole.CAPTION).tone(UiTone.MUTED)
                .singleLine());
        header.add(titleColumn);
        UiButton back = UiButton.secondary(strings.text("worlds.back"), this::close).glyph(UiGlyph.CLOSE);
        back.id("worlds.back");
        header.add(back);
        panel.add(header);
        panel.add(UiSeparator.horizontal());

        UiScrollView scroll = new UiScrollView();
        scroll.grow(1.0f);
        UiColumn content = new UiColumn(theme.spacing().md()).crossAlign(UiAlign.STRETCH);
        content.padding(new UiInsets(0.0f, theme.spacing().xs(), 0.0f, 0.0f));

        if (!statusMessage.isEmpty()) {
            UiPanel notice = new UiPanel(statusError ? UiPanel.Surface.DANGER : UiPanel.Surface.SUNKEN);
            notice.radius(UiPanel.Radius.SM).border(!statusError).padding(theme.spacing().md());
            if (statusError) {
                notice.fillAlpha(0.22f).borderTone(UiTone.DANGER);
            }
            notice.add(new UiLabel(statusMessage, UiTextRole.BODY)
                    .tone(statusError ? UiTone.DANGER : UiTone.SUCCESS).wrap(true));
            content.add(notice);
        }

        if (worlds.isEmpty()) {
            UiPanel empty = new UiPanel(UiPanel.Surface.SUNKEN).border(false).radius(UiPanel.Radius.MD)
                    .padding(theme.spacing().lg()).gap(theme.spacing().xs());
            empty.add(new UiLabel(strings.text("worlds.empty.title"), UiTextRole.HEADING).singleLine());
            empty.add(new UiLabel(strings.text("worlds.empty.body"), UiTextRole.BODY).tone(UiTone.MUTED).wrap(true));
            content.add(empty);
        } else {
            for (WorldSave save : worlds) {
                content.add(buildWorldRow(save, current, strings, theme));
            }
        }

        content.add(buildCreatePanel(strings, theme));
        scroll.setContent(content);
        if (preservedScroll > 0.0f) {
            scroll.scrollToPending(preservedScroll);
        }
        scrollView = scroll;
        panel.add(scroll);

        root.add(panel);
        return root;
    }

    private UiNode buildWorldRow(WorldSave save, WorldSave current, UiStrings strings, UiTheme theme) {
        boolean active = save.current() || (current != null && save.name().equals(current.name()));
        UiPanel card = new UiPanel(UiPanel.Surface.SUNKEN).border(true).radius(UiPanel.Radius.MD)
                .padding(theme.spacing().md()).gap(theme.spacing().xs());
        if (active) {
            card.borderTone(UiTone.ACCENT);
        }
        UiRow titleRow = new UiRow(theme.spacing().xs()).crossAlign(UiAlign.CENTER);
        UiLabel nameLabel = new UiLabel(save.name(), UiTextRole.HEADING).singleLine();
        nameLabel.grow(1.0f);
        titleRow.add(nameLabel);
        if (active) {
            titleRow.add(new UiLabel(strings.text("worlds.current"), UiTextRole.CAPTION)
                    .tone(UiTone.ACCENT).singleLine());
        }
        card.add(titleRow);
        String sizeText = save.sizeBytes() <= 0L
                ? strings.text("worlds.unsaved")
                : strings.format("worlds.size.kb", Math.max(1L, save.sizeBytes() / 1024L));
        StringBuilder detail = new StringBuilder(strings.format("title.seed", save.seed()))
                .append("  \u00b7  ").append(sizeText);
        if (!save.mode().isEmpty()) {
            detail.append("  \u00b7  ").append(save.mode());
        }
        if (save.lastModifiedEpochMillis() > 0L) {
            detail.append("  \u00b7  ").append(strings.format("worlds.modified", formatModified(save.lastModifiedEpochMillis())));
        }
        card.add(new UiLabel(detail.toString(), UiTextRole.CAPTION).tone(UiTone.MUTED).wrap(true));

        UiRow actions = new UiRow(theme.spacing().xs()).crossAlign(UiAlign.CENTER).wrap(true);
        if (active) {
            UiButton play = UiButton.primary(strings.text("worlds.play"), this::enterCurrent).glyph(UiGlyph.PLAY);
            play.id("world.play." + save.name());
            actions.add(play);
        } else {
            UiButton load = UiButton.secondary(strings.text("worlds.load"), () -> loadWorld(save)).glyph(UiGlyph.RESUME);
            load.id("world.load." + save.name());
            actions.add(load);
        }
        UiButton rename = UiButton.secondary(strings.text("worlds.rename"), () -> promptRename(save, strings))
                .glyph(UiGlyph.EDIT);
        rename.id("world.rename." + save.name());
        if (active) {
            rename.enabled(false, strings.text("worlds.rename.current_reason"))
                    .tooltip(strings.text("worlds.rename.current_reason"));
        }
        actions.add(rename);
        UiButton duplicate = UiButton.secondary(strings.text("worlds.duplicate"), () -> promptDuplicate(save, strings))
                .glyph(UiGlyph.COPY);
        duplicate.id("world.duplicate." + save.name());
        actions.add(duplicate);
        UiButton delete = UiButton.danger(strings.text("worlds.delete"), () -> confirmDelete(save, strings))
                .glyph(UiGlyph.TRASH);
        delete.id("world.delete." + save.name());
        if (active) {
            delete.enabled(false, strings.text("worlds.delete.current_reason"))
                    .tooltip(strings.text("worlds.delete.current_reason"));
        }
        actions.add(delete);
        card.add(actions);
        return card;
    }

    private UiNode buildCreatePanel(UiStrings strings, UiTheme theme) {
        UiPanel card = new UiPanel(UiPanel.Surface.SURFACE).border(true).radius(UiPanel.Radius.MD)
                .padding(theme.spacing().md()).gap(theme.spacing().sm());
        card.add(new UiLabel(strings.text("worlds.create.title"), UiTextRole.LABEL).tone(UiTone.MUTED));

        UiTextFieldWidget nameWidget = new UiTextFieldWidget(nameField);
        nameWidget.id("worlds.name");
        nameWidget.onSubmit(value -> createWorld());
        card.add(new UiLabel(strings.text("worlds.name"), UiTextRole.CAPTION).tone(UiTone.MUTED).singleLine());
        card.add(nameWidget);

        UiTextFieldWidget seedWidget = new UiTextFieldWidget(seedField);
        seedWidget.id("worlds.seed");
        seedWidget.onSubmit(value -> createWorld());
        card.add(new UiLabel(strings.text("worlds.seed"), UiTextRole.CAPTION).tone(UiTone.MUTED).singleLine());
        card.add(seedWidget);
        card.add(new UiLabel(strings.text("worlds.seed.hint"), UiTextRole.CAPTION).tone(UiTone.MUTED));

        UiRow actions = new UiRow(theme.spacing().sm()).crossAlign(UiAlign.CENTER).wrap(true);
        actions.add(UiSpacer.flexible());
        UiButton create = UiButton.primary(strings.text("worlds.create"), this::createWorld);
        create.id("worlds.create");
        actions.add(create);
        card.add(actions);
        return card;
    }

    private void enterCurrent() {
        if (onEnterWorld != null) {
            onEnterWorld.run();
        }
    }

    private void close() {
        if (host() != null) {
            host().pop();
        }
    }

    private void createWorld() {
        UiStrings strings = host() == null ? UiStrings.english() : host().strings();
        String name = nameField.value().trim();
        if (name.isEmpty()) {
            fail(strings.text("worlds.name.required"));
            return;
        }
        if (name.length() > NAME_MAX) {
            fail(strings.text("worlds.name.invalid"));
            return;
        }
        WorldAccess current = access;
        for (WorldSave existing : current.list()) {
            if (existing.name().equalsIgnoreCase(name)) {
                fail(strings.text("worlds.name.exists"));
                return;
            }
        }
        String seedText = seedField.value().trim();
        long seed;
        if (seedText.isEmpty()) {
            seed = new java.security.SecureRandom().nextLong();
        } else {
            try {
                seed = Long.parseLong(seedText);
            } catch (NumberFormatException invalid) {
                fail(strings.text("worlds.seed.invalid"));
                return;
            }
        }
        WorldAccess.Result result = access.create(name, seed);
        if (!result.success()) {
            fail(result.message().isEmpty() ? strings.text("worlds.error") : result.message());
            return;
        }
        statusError = false;
        statusMessage = result.message().isEmpty()
                ? strings.format("worlds.created_named", name) : result.message();
        nameField.editor().setText("");
        seedField.editor().setText("");
        if (onEnterWorld != null) {
            onEnterWorld.run();
        } else {
            rebuild();
        }
    }

    private void loadWorld(WorldSave save) {
        UiStrings strings = host() == null ? UiStrings.english() : host().strings();
        WorldAccess.Result result = access.load(save);
        if (!result.success()) {
            fail(result.message().isEmpty() ? strings.text("worlds.error") : result.message());
            return;
        }
        statusError = false;
        statusMessage = result.message().isEmpty()
                ? strings.format("worlds.loaded", save.name()) : result.message();
        if (onEnterWorld != null) {
            onEnterWorld.run();
        } else {
            rebuild();
        }
    }

    private void confirmDelete(WorldSave save, UiStrings strings) {
        if (host() == null) {
            return;
        }
        host().pushModal(new UiConfirmDialog(
                "worlds.delete.confirm",
                "worlds.delete.confirm.title",
                strings.format("worlds.delete.confirm.body", save.name()),
                "worlds.delete.confirm.action",
                "common.cancel",
                true,
                () -> {
                    WorldAccess.Result result = access.delete(save);
                    if (!result.success()) {
                        fail(result.message().isEmpty() ? strings.text("worlds.error") : result.message());
                        return;
                    }
                    statusError = false;
                    statusMessage = result.message();
                    if (host() != null) {
                        host().toast(host().strings().text("toast.world_deleted"), UiTheme.Status.SUCCESS);
                    }
                    rebuild();
                },
                null));
    }

    private void promptRename(WorldSave save, UiStrings strings) {
        if (host() == null) {
            return;
        }
        host().pushModal(new UiTextPromptDialog(
                "worlds.rename.dialog",
                "worlds.rename.title",
                "worlds.rename.body",
                save.name(),
                strings.text("worlds.name"),
                "worlds.rename.action",
                "common.cancel",
                value -> validateWorldName(value, save.name(), strings),
                value -> {
                    WorldAccess.Result result = access.rename(save, value);
                    if (!result.success()) {
                        fail(result.message().isEmpty() ? strings.text("worlds.error") : result.message());
                        return;
                    }
                    statusError = false;
                    statusMessage = result.message().isEmpty()
                            ? strings.format("worlds.renamed", save.name(), value) : result.message();
                    if (host() != null) {
                        host().toast(host().strings().text("toast.world_renamed"), UiTheme.Status.SUCCESS);
                    }
                    rebuild();
                },
                null));
    }

    private void promptDuplicate(WorldSave save, UiStrings strings) {
        if (host() == null) {
            return;
        }
        String suggested = save.name() + " Copy";
        host().pushModal(new UiTextPromptDialog(
                "worlds.duplicate.dialog",
                "worlds.duplicate.title",
                "worlds.duplicate.body",
                suggested,
                strings.text("worlds.name"),
                "worlds.duplicate.action",
                "common.cancel",
                value -> validateWorldName(value, null, strings),
                value -> {
                    WorldAccess.Result result = access.duplicate(save, value);
                    if (!result.success()) {
                        fail(result.message().isEmpty() ? strings.text("worlds.error") : result.message());
                        return;
                    }
                    statusError = false;
                    statusMessage = result.message().isEmpty()
                            ? strings.format("worlds.duplicated", value) : result.message();
                    if (host() != null) {
                        host().toast(host().strings().text("toast.world_duplicated"), UiTheme.Status.SUCCESS);
                    }
                    rebuild();
                },
                null));
    }

    private String validateWorldName(String raw, String ignoreName, UiStrings strings) {
        String name = raw == null ? "" : raw.trim();
        if (name.isEmpty()) {
            return strings.text("worlds.name.required");
        }
        if (name.length() > NAME_MAX) {
            return strings.text("worlds.name.invalid");
        }
        if (name.contains("/") || name.contains("\\") || name.contains("..")) {
            return strings.text("worlds.name.invalid");
        }
        for (WorldSave existing : access.list()) {
            if (ignoreName != null && existing.name().equalsIgnoreCase(ignoreName)) {
                continue;
            }
            if (existing.name().equalsIgnoreCase(name)) {
                return strings.text("worlds.name.exists");
            }
        }
        return null;
    }

    private static String formatModified(long epochMillis) {
        return DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
                .withZone(ZoneId.systemDefault())
                .format(Instant.ofEpochMilli(epochMillis));
    }

    private void fail(String message) {
        statusError = true;
        statusMessage = message;
        rebuild();
    }

    static String formatSeed(long seed) {
        return String.format(Locale.ROOT, "%d", seed);
    }
}
