package dev.modvoxel.client.ui;

/**
 * 具有标题、正文和页脚操作的模式对话框外壳。主机将模态界面和方块输入/焦点下方的稀松布渲染到下面的界面；Esc 关闭对话框。
 */
public abstract class UiModalDialog extends UiScreen {

    private final String titleKey;

    protected UiModalDialog(String id, String titleKey) {
        super(id, true);
        this.titleKey = java.util.Objects.requireNonNull(titleKey, "titleKey");
    }

    /** 正文内容生成器（接收本地化字符串和当前主题）。 */
    protected abstract UiNode buildBody(UiStrings strings, UiTheme theme);

    /** 将页脚操作附加到提供的行。 */
    protected abstract void addFooterActions(UiRow footer, UiStrings strings);

    protected float dialogWidth(UiHost host) {
        return Math.min(460.0f, Math.max(280.0f, host.viewport().virtualWidth() - 32.0f));
    }

    protected String titleText(UiStrings strings) {
        return strings.text(titleKey);
    }

    @Override
    public String initialFocusId() {
        return "dialog.cancel";
    }

    @Override
    protected UiNode build() {
        UiHost host = host();
        UiStrings strings = host.strings();
        UiTheme theme = host.theme();
        UiStack root = new UiStack();
        root.align(UiAlign.CENTER, UiAlign.CENTER);
        root.padding(UiInsets.all(theme.spacing().lg()));
        UiPanel panel = new UiPanel(UiPanel.Surface.RAISED);
        panel.radius(UiPanel.Radius.LG);
        panel.shadow(true).padding(theme.spacing().lg()).gap(theme.spacing().md());
        panel.width(dialogWidth(host));
        panel.maxHeight(Math.max(180.0f,
                host.viewport().virtualHeight() - theme.spacing().lg() * 2.0f));
        panel.id(id() + ".panel");
        panel.add(new UiLabel(titleText(strings), UiTextRole.HEADING).id(id() + ".title"));
        UiNode body = buildBody(strings, theme);
        if (body != null) {
            panel.add(body);
        }
        panel.add(UiSeparator.horizontal());
        UiRow footer = new UiRow(theme.spacing().sm());
        footer.wrap(true).mainAlign(UiAlign.END).crossAlign(UiAlign.CENTER);
        addFooterActions(footer, strings);
        panel.add(footer);
        root.add(panel);
        return root;
    }
}
