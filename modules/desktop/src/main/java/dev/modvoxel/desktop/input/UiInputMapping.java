package dev.modvoxel.desktop.input;

import dev.modvoxel.client.ui.UiKey;
import dev.modvoxel.client.ui.UiKeyEvent;
import org.lwjgl.glfw.GLFW;

import java.util.Locale;

/**
 * 将 GLFW 键代码映射到平台中立的 UI 键模型/键绑定名称并返回。由桌面输入桥和玩家控制器共享，因此设置 &gt; 控件重新绑定对 UI 和游戏操作均生效。
 */
public final class UiInputMapping {

    private UiInputMapping() {
    }

    public static UiKey toUiKey(int glfwKey) {
        return switch (glfwKey) {
            case GLFW.GLFW_KEY_TAB -> UiKey.TAB;
            case GLFW.GLFW_KEY_ESCAPE -> UiKey.ESCAPE;
            case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER -> UiKey.ENTER;
            case GLFW.GLFW_KEY_SPACE -> UiKey.SPACE;
            case GLFW.GLFW_KEY_UP -> UiKey.UP;
            case GLFW.GLFW_KEY_DOWN -> UiKey.DOWN;
            case GLFW.GLFW_KEY_LEFT -> UiKey.LEFT;
            case GLFW.GLFW_KEY_RIGHT -> UiKey.RIGHT;
            case GLFW.GLFW_KEY_BACKSPACE -> UiKey.BACKSPACE;
            case GLFW.GLFW_KEY_DELETE -> UiKey.DELETE;
            case GLFW.GLFW_KEY_HOME -> UiKey.HOME;
            case GLFW.GLFW_KEY_END -> UiKey.END;
            case GLFW.GLFW_KEY_PAGE_UP -> UiKey.PAGE_UP;
            case GLFW.GLFW_KEY_PAGE_DOWN -> UiKey.PAGE_DOWN;
            default -> UiKey.OTHER;
        };
    }

    /** GLFW 键的规范键绑定名称（例如 {@code W}、{@code F3}、{@code LEFT_SHIFT}）。 */
    public static String keyName(int glfwKey) {
        if (glfwKey >= GLFW.GLFW_KEY_A && glfwKey <= GLFW.GLFW_KEY_Z) {
            return Character.toString((char) ('A' + (glfwKey - GLFW.GLFW_KEY_A)));
        }
        if (glfwKey >= GLFW.GLFW_KEY_0 && glfwKey <= GLFW.GLFW_KEY_9) {
            return Character.toString((char) ('0' + (glfwKey - GLFW.GLFW_KEY_0)));
        }
        if (glfwKey >= GLFW.GLFW_KEY_F1 && glfwKey <= GLFW.GLFW_KEY_F12) {
            return "F" + (glfwKey - GLFW.GLFW_KEY_F1 + 1);
        }
        if (glfwKey >= GLFW.GLFW_KEY_KP_0 && glfwKey <= GLFW.GLFW_KEY_KP_9) {
            return "KP_" + (glfwKey - GLFW.GLFW_KEY_KP_0);
        }
        return switch (glfwKey) {
            case GLFW.GLFW_KEY_SPACE -> "SPACE";
            case GLFW.GLFW_KEY_TAB -> "TAB";
            case GLFW.GLFW_KEY_ESCAPE -> "ESCAPE";
            case GLFW.GLFW_KEY_ENTER -> "ENTER";
            case GLFW.GLFW_KEY_BACKSPACE -> "BACKSPACE";
            case GLFW.GLFW_KEY_DELETE -> "DELETE";
            case GLFW.GLFW_KEY_INSERT -> "INSERT";
            case GLFW.GLFW_KEY_HOME -> "HOME";
            case GLFW.GLFW_KEY_END -> "END";
            case GLFW.GLFW_KEY_PAGE_UP -> "PAGE_UP";
            case GLFW.GLFW_KEY_PAGE_DOWN -> "PAGE_DOWN";
            case GLFW.GLFW_KEY_UP -> "UP";
            case GLFW.GLFW_KEY_DOWN -> "DOWN";
            case GLFW.GLFW_KEY_LEFT -> "LEFT";
            case GLFW.GLFW_KEY_RIGHT -> "RIGHT";
            case GLFW.GLFW_KEY_LEFT_SHIFT -> "LEFT_SHIFT";
            case GLFW.GLFW_KEY_RIGHT_SHIFT -> "RIGHT_SHIFT";
            case GLFW.GLFW_KEY_LEFT_CONTROL -> "LEFT_CONTROL";
            case GLFW.GLFW_KEY_RIGHT_CONTROL -> "RIGHT_CONTROL";
            case GLFW.GLFW_KEY_LEFT_ALT -> "LEFT_ALT";
            case GLFW.GLFW_KEY_RIGHT_ALT -> "RIGHT_ALT";
            case GLFW.GLFW_KEY_COMMA -> "COMMA";
            case GLFW.GLFW_KEY_PERIOD -> "PERIOD";
            case GLFW.GLFW_KEY_SLASH -> "SLASH";
            case GLFW.GLFW_KEY_BACKSLASH -> "BACKSLASH";
            case GLFW.GLFW_KEY_MINUS -> "MINUS";
            case GLFW.GLFW_KEY_EQUAL -> "EQUAL";
            case GLFW.GLFW_KEY_SEMICOLON -> "SEMICOLON";
            case GLFW.GLFW_KEY_APOSTROPHE -> "APOSTROPHE";
            case GLFW.GLFW_KEY_GRAVE_ACCENT -> "GRAVE_ACCENT";
            case GLFW.GLFW_KEY_LEFT_BRACKET -> "LEFT_BRACKET";
            case GLFW.GLFW_KEY_RIGHT_BRACKET -> "RIGHT_BRACKET";
            case -1 -> "";
            default -> "KEY_" + glfwKey;
        };
    }

    /** 将键绑定名称解析为 GLFW 键代码，或在未知时解析为 {@code -1}。 */
    public static int toGlfw(String keyName) {
        if (keyName == null || keyName.isBlank()) {
            return -1;
        }
        String normalized = keyName.trim().toUpperCase(Locale.ROOT);
        if (normalized.length() == 1) {
            char c = normalized.charAt(0);
            if (c >= 'A' && c <= 'Z') {
                return GLFW.GLFW_KEY_A + (c - 'A');
            }
            if (c >= '0' && c <= '9') {
                return GLFW.GLFW_KEY_0 + (c - '0');
            }
        }
        if (normalized.startsWith("F") && normalized.length() <= 3) {
            try {
                int number = Integer.parseInt(normalized.substring(1));
                if (number >= 1 && number <= 12) {
                    return GLFW.GLFW_KEY_F1 + (number - 1);
                }
            } catch (NumberFormatException ignored) {
                // 落入命名键
            }
        }
        return switch (normalized) {
            case "SPACE" -> GLFW.GLFW_KEY_SPACE;
            case "TAB" -> GLFW.GLFW_KEY_TAB;
            case "ESCAPE" -> GLFW.GLFW_KEY_ESCAPE;
            case "ENTER" -> GLFW.GLFW_KEY_ENTER;
            case "BACKSPACE" -> GLFW.GLFW_KEY_BACKSPACE;
            case "DELETE" -> GLFW.GLFW_KEY_DELETE;
            case "INSERT" -> GLFW.GLFW_KEY_INSERT;
            case "HOME" -> GLFW.GLFW_KEY_HOME;
            case "END" -> GLFW.GLFW_KEY_END;
            case "PAGE_UP" -> GLFW.GLFW_KEY_PAGE_UP;
            case "PAGE_DOWN" -> GLFW.GLFW_KEY_PAGE_DOWN;
            case "UP" -> GLFW.GLFW_KEY_UP;
            case "DOWN" -> GLFW.GLFW_KEY_DOWN;
            case "LEFT" -> GLFW.GLFW_KEY_LEFT;
            case "RIGHT" -> GLFW.GLFW_KEY_RIGHT;
            case "LEFT_SHIFT", "SHIFT" -> GLFW.GLFW_KEY_LEFT_SHIFT;
            case "RIGHT_SHIFT" -> GLFW.GLFW_KEY_RIGHT_SHIFT;
            case "LEFT_CONTROL", "CONTROL" -> GLFW.GLFW_KEY_LEFT_CONTROL;
            case "RIGHT_CONTROL" -> GLFW.GLFW_KEY_RIGHT_CONTROL;
            case "LEFT_ALT", "ALT" -> GLFW.GLFW_KEY_LEFT_ALT;
            case "RIGHT_ALT" -> GLFW.GLFW_KEY_RIGHT_ALT;
            case "COMMA" -> GLFW.GLFW_KEY_COMMA;
            case "PERIOD" -> GLFW.GLFW_KEY_PERIOD;
            case "SLASH" -> GLFW.GLFW_KEY_SLASH;
            case "BACKSLASH" -> GLFW.GLFW_KEY_BACKSLASH;
            case "MINUS" -> GLFW.GLFW_KEY_MINUS;
            case "EQUAL" -> GLFW.GLFW_KEY_EQUAL;
            case "SEMICOLON" -> GLFW.GLFW_KEY_SEMICOLON;
            case "APOSTROPHE" -> GLFW.GLFW_KEY_APOSTROPHE;
            case "GRAVE_ACCENT" -> GLFW.GLFW_KEY_GRAVE_ACCENT;
            case "LEFT_BRACKET" -> GLFW.GLFW_KEY_LEFT_BRACKET;
            case "RIGHT_BRACKET" -> GLFW.GLFW_KEY_RIGHT_BRACKET;
            default -> {
                if (normalized.startsWith("KP_") && normalized.length() == 4
                        && Character.isDigit(normalized.charAt(3))) {
                    yield GLFW.GLFW_KEY_KP_0 + (normalized.charAt(3) - '0');
                }
                yield -1;
            }
        };
    }

    /** 使用给定修饰符状态为 GLFW 按键构建 UI 键事件。 */
    public static UiKeyEvent keyEvent(int glfwKey, boolean shift, boolean ctrl, boolean alt, boolean repeat) {
        UiKeyEvent base = UiKeyEvent.of(toUiKey(glfwKey), shift, ctrl, alt);
        String raw = keyName(glfwKey);
        UiKeyEvent named = new UiKeyEvent(base.key(), raw, shift, ctrl, alt, repeat, 0);
        return named;
    }
}
