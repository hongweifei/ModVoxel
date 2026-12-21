package dev.modvoxel.client.ui;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * 基于操作的键绑定映射，具有确定性默认值和运行时覆盖。密钥存储为平台密钥名称（{@code "W"}、{@code "SPACE"}、{@code "F3"}、……）；桌面层将这些名称映射到 GLFW 键码（参见
 * {@code UiInputMapping}），Android/触摸层将它们映射到触摸控件。操作分为“设置”>“控制”界面的移动/交互/界面类别。
 */
public final class UiKeybindings {

    /** 一项可重新绑定的动作。 */
    public record Binding(String id, String nameKey, String defaultKey, String categoryKey) {
        public Binding {
            Objects.requireNonNull(id, "id");
            Objects.requireNonNull(nameKey, "nameKey");
            Objects.requireNonNull(defaultKey, "defaultKey");
            Objects.requireNonNull(categoryKey, "categoryKey");
        }
    }

    public static final String FORWARD = "move.forward";
    public static final String BACK = "move.back";
    public static final String LEFT = "move.left";
    public static final String RIGHT = "move.right";
    public static final String JUMP = "move.jump";
    public static final String SNEAK = "move.sneak";
    public static final String SPRINT = "move.sprint";
    public static final String INVENTORY = "interact.inventory";
    public static final String FLY = "interact.fly";
    public static final String DEBUG = "ui.debug";
    public static final String CHAT = "ui.chat";
    public static final String COMMAND = "ui.command";
    public static final String PAUSE = "ui.pause";

    /** 有序的、不可变的绑定表。 */
    public static final List<Binding> BINDINGS = List.of(
            new Binding(FORWARD, "controls.forward", "W", "settings.controls.movement"),
            new Binding(BACK, "controls.back", "S", "settings.controls.movement"),
            new Binding(LEFT, "controls.left", "A", "settings.controls.movement"),
            new Binding(RIGHT, "controls.right", "D", "settings.controls.movement"),
            new Binding(JUMP, "controls.jump", "SPACE", "settings.controls.movement"),
            new Binding(SNEAK, "controls.sneak", "LEFT_SHIFT", "settings.controls.movement"),
            new Binding(SPRINT, "controls.sprint", "LEFT_CONTROL", "settings.controls.movement"),
            new Binding(INVENTORY, "controls.inventory", "E", "settings.controls.interaction"),
            new Binding(FLY, "controls.fly", "F", "settings.controls.interaction"),
            new Binding(DEBUG, "controls.debug", "F3", "settings.controls.ui"),
            new Binding(CHAT, "controls.chat", "T", "settings.controls.ui"),
            new Binding(COMMAND, "controls.command", "SLASH", "settings.controls.ui"),
            new Binding(PAUSE, "controls.pause", "ESCAPE", "settings.controls.ui"));

    private final Map<String, String> overrides = new LinkedHashMap<>();

    public static Binding binding(String actionId) {
        Objects.requireNonNull(actionId, "actionId");
        for (Binding binding : BINDINGS) {
            if (binding.id().equals(actionId)) {
                return binding;
            }
        }
        throw new IllegalArgumentException("Unknown keybinding action: " + actionId);
    }

    /** 操作的当前键名称（覆盖或默认）。 */
    public String key(String actionId) {
        Binding binding = binding(actionId);
        return overrides.getOrDefault(actionId, binding.defaultKey());
    }

    /** 人类可读的键名称标签（{@code LEFT_SHIFT} -> {@code LEFT SHIFT}）。 */
    public static String displayName(String keyName) {
        return keyName == null ? "" : keyName.replace('_', ' ');
    }

    /**
     * 返回已绑定到 {@code keyName} 的另一个操作（如果有）。由设置界面用于在重新绑定之前显示键绑定冲突。
     */
    public Optional<Binding> conflictingAction(String actionId, String keyName) {
        binding(actionId);
        String normalized = normalize(keyName);
        if (normalized.isEmpty()) {
            return Optional.empty();
        }
        for (Binding candidate : BINDINGS) {
            if (!candidate.id().equals(actionId) && key(candidate.id()).equals(normalized)) {
                return Optional.of(candidate);
            }
        }
        return Optional.empty();
    }

    /** 重新绑定一个动作；拒绝同一操作映射中的空白名称和重复键。 */
    public void rebind(String actionId, String keyName) {
        Binding binding = binding(actionId);
        String normalized = normalize(keyName);
        if (normalized.isEmpty()) {
            throw new IllegalArgumentException("Key name must not be blank");
        }
        if (normalized.equals(binding.defaultKey())) {
            overrides.remove(actionId);
        } else {
            overrides.put(actionId, normalized);
        }
    }

    public void resetDefaults() {
        overrides.clear();
    }

    public boolean isDefault() {
        return overrides.isEmpty();
    }

    public Map<String, String> overrides() {
        return Map.copyOf(overrides);
    }

    private static String normalize(String keyName) {
        return keyName == null ? "" : keyName.trim().toUpperCase(Locale.ROOT);
    }
}
