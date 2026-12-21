package dev.modvoxel.engine.command;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * 可扩展命令注册表：名称/别名分派、引号与反斜杠分词、权限检查、统一错误反馈和参数补全。
 */
public final class CommandDispatcher {

    private final Map<String, Command> commands = new LinkedHashMap<>();
    private final Map<String, Command> lookup = new LinkedHashMap<>();

    public void register(Command command) {
        Objects.requireNonNull(command, "command");
        String name = command.name().toLowerCase(Locale.ROOT);
        if (name.isBlank() || name.startsWith("/") || name.indexOf(' ') >= 0) {
            throw new IllegalArgumentException("Invalid command name '" + command.name() + "'");
        }
        if (lookup.containsKey(name)) {
            throw new IllegalArgumentException("Duplicate command or alias '" + name + "'");
        }
        lookup.put(name, command);
        for (String alias : command.aliases()) {
            String normalized = alias.toLowerCase(Locale.ROOT);
            if (normalized.isBlank() || normalized.indexOf(' ') >= 0 || lookup.containsKey(normalized)) {
                throw new IllegalArgumentException("Invalid or duplicate command alias '" + alias + "'");
            }
            lookup.put(normalized, command);
        }
        commands.put(name, command);
    }

    public Collection<Command> commands() {
        return Collections.unmodifiableCollection(commands.values());
    }

    /** 执行一条命令（带或不带前导 {@code /}）。返回是否成功。 */
    public boolean execute(CommandSource source, String rawLine) {
        Objects.requireNonNull(source, "source");
        Objects.requireNonNull(rawLine, "rawLine");
        String line = rawLine.strip();
        if (line.isEmpty()) {
            source.feedback(false, "Empty command");
            return false;
        }
        if (!line.startsWith("/")) {
            line = "/" + line;
        }
        List<String> tokens;
        try {
            tokens = tokenize(line.substring(1));
        } catch (CommandException invalid) {
            source.feedback(false, invalid.getMessage());
            return false;
        }
        if (tokens.isEmpty()) {
            source.feedback(false, "Empty command");
            return false;
        }
        String name = tokens.get(0).toLowerCase(Locale.ROOT);
        Command command = lookup.get(name);
        if (command == null) {
            source.feedback(false, "Unknown command '" + tokens.get(0) + "'. Use /help for a list of commands.");
            return false;
        }
        if (!source.hasPermission(command.permissionLevel())) {
            source.feedback(false, "You do not have permission to use '/" + command.name()
                    + "' (required level " + command.permissionLevel() + ").");
            return false;
        }
        List<String> arguments = tokens.subList(1, tokens.size());
        try {
            command.execute(new CommandContext(source, line, arguments));
            return true;
        } catch (CommandException failure) {
            source.feedback(false, failure.getMessage());
            return false;
        } catch (RuntimeException failure) {
            source.feedback(false, "Command '/" + command.name() + "' failed: " + failure.getMessage());
            return false;
        }
    }

    /** 返回与 {@code rawInput} 匹配的命令/参数补全结果。 */
    public SuggestionResult suggest(CommandSource source, String rawInput) {
        Objects.requireNonNull(source, "source");
        String input = rawInput == null ? "" : rawInput.stripLeading();
        if (!input.startsWith("/")) {
            return new SuggestionResult("", List.of());
        }
        String body = input.substring(1);
        int lastSpace = lastWhitespace(body);
        if (lastSpace < 0) {
            String partial = body.toLowerCase(Locale.ROOT);
            List<String> matches = new ArrayList<>();
            for (Map.Entry<String, Command> entry : lookup.entrySet()) {
                if (entry.getKey().startsWith(partial)) {
                    Command command = entry.getValue();
                    if (!source.hasPermission(command.permissionLevel())) {
                        continue;
                    }
                    matches.add(entry.getKey());
                }
            }
            matches.sort(String::compareTo);
            return new SuggestionResult("/", matches);
        }
        String commandToken = body.substring(0, firstWhitespace(body)).toLowerCase(Locale.ROOT);
        Command command = lookup.get(commandToken);
        if (command == null || !source.hasPermission(command.permissionLevel())) {
            return new SuggestionResult(input, List.of());
        }
        boolean trailingSpace = Character.isWhitespace(body.charAt(body.length() - 1));
        String after = trailingSpace ? "" : body.substring(lastSpace + 1);
        String fixed = trailingSpace ? input : input.substring(0, input.length() - after.length());
        List<String> previous;
        try {
            String argsPart = body.substring(firstWhitespace(body)).strip();
            List<String> all = argsPart.isEmpty() ? List.of() : tokenize(argsPart);
            if (all.isEmpty()) {
                previous = List.of();
            } else if (trailingSpace) {
                previous = List.copyOf(all);
            } else {
                previous = all.subList(0, all.size() - 1);
            }
        } catch (CommandException invalid) {
            previous = List.of();
        }
        List<String> suggestions = command.suggest(source, previous, after);
        List<String> filtered = new ArrayList<>();
        for (String suggestion : suggestions) {
            if (suggestion != null && suggestion.toLowerCase(Locale.ROOT)
                    .startsWith(after.toLowerCase(Locale.ROOT))) {
                filtered.add(suggestion);
            }
        }
        filtered.sort(String::compareTo);
        return new SuggestionResult(fixed, filtered);
    }

    /** 供帮助命令使用：精确查找。 */
    public Optional<Command> command(String name) {
        if (name == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(lookup.get(name.toLowerCase(Locale.ROOT).replaceFirst("^/", "")));
    }

    private static int firstWhitespace(String text) {
        for (int index = 0; index < text.length(); index++) {
            if (Character.isWhitespace(text.charAt(index))) {
                return index;
            }
        }
        return text.length();
    }

    private static int lastWhitespace(String text) {
        for (int index = text.length() - 1; index >= 0; index--) {
            if (Character.isWhitespace(text.charAt(index))) {
                return index;
            }
        }
        return -1;
    }

    /** 分词时支持双引号包裹与反斜杠转义。 */
    public static List<String> tokenize(String text) throws CommandException {
        List<String> tokens = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean quoted = false;
        boolean hasToken = false;
        for (int index = 0; index < text.length(); index++) {
            char ch = text.charAt(index);
            if (ch == '\\' && quoted) {
                if (index + 1 >= text.length()) {
                    throw new CommandException("Trailing backslash in command");
                }
                current.append(text.charAt(++index));
                hasToken = true;
            } else if (ch == '"') {
                quoted = !quoted;
                hasToken = true;
            } else if (Character.isWhitespace(ch) && !quoted) {
                if (hasToken) {
                    tokens.add(current.toString());
                    current.setLength(0);
                    hasToken = false;
                }
            } else {
                current.append(ch);
                hasToken = true;
            }
        }
        if (quoted) {
            throw new CommandException("Unterminated quoted argument");
        }
        if (hasToken) {
            tokens.add(current.toString());
        }
        return tokens;
    }

    public record SuggestionResult(String prefix, List<String> suggestions) {
        public SuggestionResult {
            Objects.requireNonNull(prefix, "prefix");
            suggestions = List.copyOf(Objects.requireNonNull(suggestions, "suggestions"));
        }
    }
}
