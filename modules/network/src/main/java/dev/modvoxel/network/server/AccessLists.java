package dev.modvoxel.network.server;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * 服务端访问控制的持久化：op 列表、封禁列表、白名单与白名单开关。
 *
 * <p>保存文件存在时写入相邻的 {@code ops.txt}、{@code banned-players.txt}、{@code whitelist.txt}
 * 与 {@code whitelist-enabled.txt}。名称按 Minecraft 规则大小写不敏感，存储为小写。</p>
 */
final class AccessLists {

    private final LinkedHashSet<String> operators = new LinkedHashSet<>();
    private final LinkedHashSet<String> banned = new LinkedHashSet<>();
    private final LinkedHashSet<String> whitelist = new LinkedHashSet<>();
    private boolean whitelistEnabled;
    private Path saveFile;

    void load(Path saveFile) throws IOException {
        this.saveFile = saveFile;
        if (saveFile == null) {
            return;
        }
        operators.clear();
        banned.clear();
        whitelist.clear();
        whitelistEnabled = false;
        Path directory = saveFile.toAbsolutePath().getParent();
        readNames(directory.resolve("ops.txt"), operators);
        readNames(directory.resolve("banned-players.txt"), banned);
        readNames(directory.resolve("whitelist.txt"), whitelist);
        Path enabled = directory.resolve("whitelist-enabled.txt");
        if (Files.exists(enabled)) {
            String text = Files.readString(enabled, StandardCharsets.UTF_8).strip().toLowerCase(Locale.ROOT);
            if (!text.isEmpty()) {
                if (!text.equals("true") && !text.equals("false")) {
                    throw new IOException("Invalid whitelist-enabled value '" + text + "'");
                }
                whitelistEnabled = Boolean.parseBoolean(text);
            }
        }
    }

    private static void readNames(Path file, Set<String> target) throws IOException {
        if (!Files.exists(file)) {
            return;
        }
        for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
            String name = line.strip();
            if (name.isEmpty() || name.startsWith("#")) {
                continue;
            }
            String normalized = PlayerNames.normalize(name);
            if (!PlayerNames.isValid(normalized)) {
                throw new IOException("Invalid player name in " + file.getFileName() + ": '" + name + "'");
            }
            target.add(normalized);
        }
    }

    void save() throws IOException {
        if (saveFile == null) {
            return;
        }
        Path directory = saveFile.toAbsolutePath().getParent();
        Files.createDirectories(directory);
        writeNames(directory.resolve("ops.txt"), operators);
        writeNames(directory.resolve("banned-players.txt"), banned);
        writeNames(directory.resolve("whitelist.txt"), whitelist);
        Files.writeString(directory.resolve("whitelist-enabled.txt"),
                Boolean.toString(whitelistEnabled) + System.lineSeparator(), StandardCharsets.UTF_8);
    }

    private static void writeNames(Path file, Set<String> names) throws IOException {
        List<String> lines = new ArrayList<>();
        for (String name : names) {
            lines.add(name);
        }
        Files.write(file, lines, StandardCharsets.UTF_8);
    }

    static String normalizeName(String name) {
        return name.toLowerCase(Locale.ROOT);
    }

    boolean isOperator(String name) {
        return operators.contains(normalizeName(name));
    }

    boolean setOperator(String name, boolean value) {
        String key = normalizeName(name);
        return value ? operators.add(key) : operators.remove(key);
    }

    Set<String> operators() {
        return Collections.unmodifiableSet(new LinkedHashSet<>(operators));
    }

    boolean isBanned(String name) {
        return banned.contains(normalizeName(name));
    }

    boolean setBanned(String name, boolean value) {
        String key = normalizeName(name);
        return value ? banned.add(key) : banned.remove(key);
    }

    Set<String> banned() {
        return Collections.unmodifiableSet(new LinkedHashSet<>(banned));
    }

    boolean isWhitelisted(String name) {
        return whitelist.contains(normalizeName(name));
    }

    boolean setWhitelisted(String name, boolean value) {
        String key = normalizeName(name);
        return value ? whitelist.add(key) : whitelist.remove(key);
    }

    Set<String> whitelist() {
        return Collections.unmodifiableSet(new LinkedHashSet<>(whitelist));
    }

    boolean whitelistEnabled() {
        return whitelistEnabled;
    }

    void setWhitelistEnabled(boolean enabled) {
        this.whitelistEnabled = enabled;
    }
}
