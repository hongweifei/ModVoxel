package dev.modvoxel.client.ui;

import dev.modvoxel.client.text.TextAlignment;
import dev.modvoxel.client.text.TextField;

import java.util.List;
import java.util.Objects;

/**
 * 聊天和命令输入覆盖：系统/玩家消息的回滚、带有 IME 挂钩的 Unicode 文本字段（主机将平台文本事件转发到聚焦字段）、命令建议和从 {@link ChatModel#commands()} 开始的 Tab 补全，以及发送。Esc
 * 关闭叠加层并通过 close 回调恢复游戏输入状态。
 */
public final class ChatScreen extends UiScreen {

    private final ChatModel model;
    private final Runnable onClosed;
    private TextField inputField;
    private int historyIndex = -1;
    private String historyDraft = "";
    private String lastLanguage = "";
    private boolean dirtyLog = true;

    public ChatScreen(ChatModel model, Runnable onClosed) {
        super("chat");
        this.model = Objects.requireNonNull(model, "model");
        this.onClosed = onClosed;
        this.inputField = new TextField("chat.input", "", "Type a message or /command\u2026", 256);
    }

    public ChatModel model() {
        return model;
    }

    public TextField inputField() {
        return inputField;
    }

    @Override
    public String initialFocusId() {
        return "chat.input";
    }

    @Override
    public void drawBackdrop(UiPainter painter) {
        drawScrim(painter, 0.55f);
    }

    @Override
    public void onClose() {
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
        if (!strings.languageCode().equals(lastLanguage)) {
            lastLanguage = strings.languageCode();
            // 占位符遵循活动区域设置，而提交的文本在重建后仍然存在。
            inputField = new TextField("chat.input", inputField.value(), strings.text("chat.placeholder"), 256);
        }
        float margin = theme.spacing().md();
        float panelWidth = Math.min(viewport.virtualWidth() - margin * 2.0f, 820.0f);
        float panelHeight = Math.min(viewport.virtualHeight() * 0.62f, 380.0f);

        UiColumn root = new UiColumn(0.0f);
        root.padding(UiInsets.all(margin));
        root.crossAlign(UiAlign.CENTER);
        root.add(UiSpacer.flexible());

        UiPanel panel = new UiPanel(UiPanel.Surface.OVERLAY);
        panel.radius(UiPanel.Radius.LG).shadow(true).padding(theme.spacing().md()).gap(theme.spacing().sm());
        panel.width(panelWidth).height(Math.max(200.0f, panelHeight));
        panel.id("chat.panel");

        UiRow header = new UiRow(theme.spacing().sm()).crossAlign(UiAlign.CENTER);
        header.add(new UiLabel(strings.text("chat.title"), UiTextRole.LABEL).tone(UiTone.ACCENT).singleLine());
        header.add(UiSpacer.flexible());
        int commandCount = model.commands().size();
        header.add(new UiLabel(strings.text("chat.commands") + ": " + commandCount, UiTextRole.CAPTION)
                .tone(UiTone.MUTED).singleLine());
        UiButton close = UiButton.ghost(strings.text("common.close"), this::close);
        close.id("chat.close");
        header.add(close);
        panel.add(header);

        UiScrollView log = new UiScrollView();
        log.grow(1.0f);
        UiColumn lines = new UiColumn(theme.spacing().xs()).crossAlign(UiAlign.STRETCH);
        List<ChatModel.Message> messages = model.messages();
        if (messages.isEmpty()) {
            lines.add(new UiLabel(strings.text("chat.empty"), UiTextRole.BODY).tone(UiTone.MUTED).wrap(true));
        } else {
            for (ChatModel.Message message : messages) {
                String rendered = message.system()
                        ? message.text()
                        : message.author() + ": " + message.text();
                UiTone tone = switch (message.tone()) {
                    case DANGER -> UiTone.DANGER;
                    case SUCCESS -> UiTone.SUCCESS;
                    case WARNING -> UiTone.WARNING;
                    case INFO -> UiTone.FOCUS;
                    default -> UiTone.DEFAULT;
                };
                UiLabel line = new UiLabel(rendered, UiTextRole.BODY).tone(tone).wrap(true);
                lines.add(line);
            }
        }
        log.setContent(lines);
        if (dirtyLog) {
            dirtyLog = false;
            log.pinToBottom();
        }
        panel.add(log);

        String input = inputField.value();
        List<String> suggestions = model.suggestions(input);
        if (input.trim().startsWith("/")) {
            if (suggestions.isEmpty()) {
                panel.add(new UiLabel(strings.text("chat.no_commands"), UiTextRole.CAPTION)
                        .tone(UiTone.MUTED).singleLine());
            } else {
                UiRow suggestionRow = new UiRow(theme.spacing().xs()).wrap(true).crossAlign(UiAlign.CENTER);
                StringBuilder described = new StringBuilder();
                for (String command : suggestions) {
                    UiButton chip = UiButton.ghost("/" + command, () -> {
                        inputField.editor().setText("/" + command + " ");
                        inputField.editor().moveToEnd(false);
                        rebuild();
                    });
                    chip.id("chat.suggestion." + command);
                    chip.minWidth(0.0f);
                    model.commandDescription(command).ifPresent(desc -> {
                        chip.tooltip(desc);
                        if (described.length() < 90) {
                            if (described.length() > 0) {
                                described.append("  \u00b7  ");
                            }
                            described.append('/').append(command).append(" \u2014 ").append(desc);
                        }
                    });
                    suggestionRow.add(chip);
                }
                panel.add(suggestionRow);
                if (described.length() > 0) {
                    panel.add(new UiLabel(described.toString(), UiTextRole.CAPTION).tone(UiTone.MUTED)
                            .singleLine().align(TextAlignment.LEFT));
                }
            }
        }

        UiRow inputRow = new UiRow(theme.spacing().sm()).crossAlign(UiAlign.CENTER);
        UiTextFieldWidget widget = new UiTextFieldWidget(inputField);
        widget.id("chat.input");
        widget.grow(1.0f);
        widget.onSubmit(value -> send());
        widget.onValueChanged(this::rebuild);
        inputRow.add(widget);
        UiButton send = UiButton.primary(strings.text("chat.send"), this::send);
        send.id("chat.send");
        inputRow.add(send);
        panel.add(inputRow);

        panel.add(new UiLabel(strings.text("chat.hint"), UiTextRole.CAPTION).tone(UiTone.MUTED)
                .singleLine().align(TextAlignment.LEFT));

        root.add(panel);
        return root;
    }

    private void close() {
        if (host() != null) {
            host().pop();
        }
    }

    private void send() {
        String raw = inputField.value();
        if (raw.isBlank()) {
            return;
        }
        UiStrings strings = host() == null ? UiStrings.english() : host().strings();
        model.submit(raw, strings, strings.text("chat.you"));
        inputField.editor().setText("");
        historyIndex = -1;
        historyDraft = "";
        dirtyLog = true;
        rebuild();
    }

    @Override
    public boolean onKey(UiHost host, UiKeyEvent event) {
        if (event.key() == UiKey.TAB) {
            String completed = model.complete(inputField.value());
            if (!completed.equals(inputField.value())) {
                inputField.editor().setText(completed);
                inputField.editor().moveToEnd(false);
                rebuild();
                return true;
            }
        }
        if (event.key() == UiKey.UP || event.key() == UiKey.DOWN) {
            List<String> history = model.sentHistory();
            if (history.isEmpty()) {
                return false;
            }
            if (event.key() == UiKey.UP) {
                if (historyIndex == -1) {
                    historyDraft = inputField.value();
                    historyIndex = history.size() - 1;
                } else if (historyIndex > 0) {
                    historyIndex--;
                }
                inputField.editor().setText(history.get(historyIndex));
                inputField.editor().moveToEnd(false);
                rebuild();
                return true;
            }
            if (historyIndex == -1) {
                return false;
            }
            historyIndex++;
            if (historyIndex >= history.size()) {
                historyIndex = -1;
                inputField.editor().setText(historyDraft);
            } else {
                inputField.editor().setText(history.get(historyIndex));
            }
            inputField.editor().moveToEnd(false);
            rebuild();
            return true;
        }
        return false;
    }

    @Override
    public boolean onBack() {
        return false;
    }
}
