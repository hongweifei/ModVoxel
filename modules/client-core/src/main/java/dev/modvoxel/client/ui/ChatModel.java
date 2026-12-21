package dev.modvoxel.client.ui;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * 平台中立的聊天日志和命令注册表桥。命令由平台注册（当前版本中没有捆绑任何命令，因此 {@code /help} 报告“未注册命令”，不会虚构命令）。常规消息会记录在本地，用于历史记录/回滚。
 */
public final class ChatModel {

    /** 一条聊天线。 */
    public record Message(String author, String text, UiTheme.Status tone, boolean system) {
        public Message {
            author = author == null ? "" : author;
            text = text == null ? "" : text;
            tone = tone == null ? UiTheme.Status.NEUTRAL : tone;
        }
    }

    private static final int MAX_MESSAGES = 200;

    /** 平台聊天命令桥：执行斜杠命令并提供参数建议。 */
    public interface CommandBridge {
        void execute(String line, UiStrings strings, java.util.function.Consumer<Message> sink);

        List<String> suggestions(String input);
    }

    private final List<Message> messages = new ArrayList<>();
    private CommandBridge commandBridge;
    private final List<String> commands = new ArrayList<>();
    private final java.util.Map<String, String> descriptions = new java.util.LinkedHashMap<>();
    private final List<String> sentHistory = new ArrayList<>();
    private static final int MAX_HISTORY = 100;

    public List<Message> messages() {
        return Collections.unmodifiableList(messages);
    }

    /** 注册的命令名称不带前导斜杠，确定性排序。 */
    public List<String> commands() {
        return commands.stream().sorted().toList();
    }

    /** 注册命令名称（带或不带前导斜杠）。重复的名称将被忽略。 */
    public void registerCommand(String name) {
        registerCommand(name, "");
    }

    /** 注册一个命令，并带有建议和 {@code /help} 中显示的简短描述。 */
    public void registerCommand(String name, String description) {
        if (name == null) {
            return;
        }
        String normalized = name.trim();
        if (normalized.startsWith("/")) {
            normalized = normalized.substring(1);
        }
        if (normalized.isEmpty() || normalized.chars().anyMatch(Character::isWhitespace)) {
            throw new IllegalArgumentException("Command names must be single tokens, got '" + name + "'");
        }
        String lower = normalized.toLowerCase(Locale.ROOT);
        if (!commands.contains(lower)) {
            commands.add(lower);
            commands.sort(String::compareTo);
        }
        if (description != null && !description.isBlank()) {
            descriptions.put(lower, description.trim());
        }
    }

    /** 为命令注册的描述（如果有）。 */
    public java.util.Optional<String> commandDescription(String command) {
        if (command == null) {
            return java.util.Optional.empty();
        }
        String normalized = command.trim();
        if (normalized.startsWith("/")) {
            normalized = normalized.substring(1);
        }
        return java.util.Optional.ofNullable(descriptions.get(normalized.toLowerCase(Locale.ROOT)));
    }

    public void clearCommands() {
        commands.clear();
        descriptions.clear();
    }

    public void setCommandBridge(CommandBridge bridge) {
        this.commandBridge = bridge;
    }

    public void clearCommandBridge() {
        this.commandBridge = null;
    }

    /** 先前提交的非空行，最旧的在前（在聊天输入中可使用 Ctrl/滚轮导航）。 */
    public List<String> sentHistory() {
        return Collections.unmodifiableList(sentHistory);
    }

    public void clearHistory() {
        sentHistory.clear();
    }

    public void addSystem(String text) {
        add(new Message("", text, UiTheme.Status.INFO, true));
    }

    public void addError(String text) {
        add(new Message("", text, UiTheme.Status.DANGER, true));
    }

    public void addPlayer(String author, String text) {
        add(new Message(author, text, UiTheme.Status.NEUTRAL, false));
    }

    public void add(Message message) {
        Objects.requireNonNull(message, "message");
        messages.add(message);
        while (messages.size() > MAX_MESSAGES) {
            messages.remove(0);
        }
    }

    public void clearMessages() {
        messages.clear();
    }

    /**
     * 处理提交的行：斜杠命令通过注册表桥发送，普通行变成本地玩家消息。返回附加的行。
     */
    public List<String> submit(String raw, UiStrings strings, String playerName) {
        if (raw == null) {
            return List.of();
        }
        String text = raw.trim();
        if (text.isEmpty()) {
            return List.of();
        }
        if (!text.startsWith("/")) {
            recordHistory(text);
            addPlayer(playerName, text);
            return List.of();
        }
        if (commandBridge != null) {
            recordHistory(text);
            List<String> lines = new ArrayList<>();
            commandBridge.execute(text, strings, message -> {
                add(message);
                lines.add(message.text());
            });
            return lines;
        }
        recordHistory(text);
        String body = text.substring(1).trim();
        String command = body;
        int space = body.indexOf(' ');
        if (space >= 0) {
            command = body.substring(0, space);
        }
        String normalized = command.toLowerCase(Locale.ROOT);
        if (normalized.equals("help")) {
            List<String> registered = commands();
            if (registered.isEmpty()) {
                String message = strings.text("chat.no_commands");
                addSystem(message);
                return List.of(message);
            }
            List<String> lines = new ArrayList<>();
            for (String name : registered) {
                String description = descriptions.get(name);
                String line = "/" + name + (description == null || description.isEmpty() ? "" : " \u2014 " + description);
                addSystem(line);
                lines.add(line);
            }
            return lines;
        }
        String message = strings.format("chat.unknown_command", normalized);
        addError(message);
        return List.of(message);
    }

    private void recordHistory(String line) {
        if (line == null || line.isBlank()) {
            return;
        }
        if (!sentHistory.isEmpty() && sentHistory.get(sentHistory.size() - 1).equals(line)) {
            return;
        }
        sentHistory.add(line);
        while (sentHistory.size() > MAX_HISTORY) {
            sentHistory.remove(0);
        }
    }

    /** 与键入的前缀匹配的命令（以“/”开头的输入），已排序。 */
    public List<String> suggestions(String input) {
        if (input == null) {
            return List.of();
        }
        String trimmed = input.trim();
        if (!trimmed.startsWith("/")) {
            return List.of();
        }
        if (commandBridge != null) {
            List<String> bridged = commandBridge.suggestions(trimmed);
            if (!bridged.isEmpty()) {
                return bridged;
            }
        }
        String prefix = trimmed.substring(1).toLowerCase(Locale.ROOT);
        if (prefix.contains(" ")) {
            return List.of();
        }
        List<String> matches = new ArrayList<>();
        for (String command : commands()) {
            if (command.startsWith(prefix)) {
                matches.add(command);
            }
        }
        return matches;
    }

    /** 应用制表符完成：完全匹配唯一候选者，否则最长的公共前缀。 */
    public String complete(String input) {
        List<String> matches = suggestions(input);
        if (matches.isEmpty()) {
            return input;
        }
        if (matches.size() == 1) {
            return "/" + matches.get(0) + " ";
        }
        String prefix = matches.get(0);
        for (int index = 1; index < matches.size(); index++) {
            String candidate = matches.get(index);
            int length = 0;
            while (length < prefix.length() && length < candidate.length()
                    && prefix.charAt(length) == candidate.charAt(length)) {
                length++;
            }
            prefix = prefix.substring(0, length);
        }
        return prefix.isEmpty() ? input : "/" + prefix;
    }
}
