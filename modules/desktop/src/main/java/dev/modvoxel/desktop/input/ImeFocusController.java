package dev.modvoxel.desktop.input;

/**
 * 纯策略决定 GLFW 的 IME 模式是否应处于活动状态。
 *
 * <p>仅当真实文本字段请求文本输入<em>且</em>窗口处于焦点状态时，才启用 IME。窗口焦点丢失会暂时禁用 IME
 * 但会记住请求，因此焦点重新获得会​​恢复它；游戏中的任何内容（Shift、WASD、热键）都可以请求文本输入。这是所有权规则，可防止中文/日文/韩文 IME 在没有打开文本字段时拦截游戏按键。</p>
 */
public final class ImeFocusController {

    private boolean requested;
    private boolean windowFocused = true;
    private boolean active;

    /** 记录当前文本字段焦点请求；当有效模式改变时返回 true。 */
    public boolean sync(boolean textFieldFocused) {
        this.requested = textFieldFocused;
        return apply();
    }

    /** 更新窗口焦点；当有效模式改变时返回 true。 */
    public boolean onWindowFocus(boolean focused) {
        this.windowFocused = focused;
        return apply();
    }

    private boolean apply() {
        boolean next = requested && windowFocused;
        if (next == active) {
            return false;
        }
        active = next;
        return true;
    }

    /** 有效 GLFW_IME 模式。 */
    public boolean active() {
        return active;
    }

    /**
     * 当 GLFW/Windows 报告 IME 活动时为真，尽管没有文本字段拥有输入。呼叫者关闭该模式；这永远不会启用输入。
     */
    public boolean shouldDisableIme(boolean currentImeMode) {
        return currentImeMode && !active;
    }

    /** 文本字段当前是否需要文本输入（与窗口焦点无关）。 */
    public boolean requested() {
        return requested;
    }

    public boolean windowFocused() {
        return windowFocused;
    }
}
