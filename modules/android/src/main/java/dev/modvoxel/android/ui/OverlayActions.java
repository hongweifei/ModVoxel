package dev.modvoxel.android.ui;

/** 顶级 UI 操作和模态状态路由的触摸覆盖回调。 */
public interface OverlayActions {

    /** 左上角小 UI 切换按钮。 */
    enum MenuButton {
        PAUSE("II"),
        INVENTORY("INV"),
        DEBUG("DBG"),
        QUALITY("Q");

        private final String label;

        MenuButton(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }
    }

    /** 当模态 UI（暂停、清单、符号编辑器）拥有触摸时确实如此。 */
    boolean isModalActive();

    /** 发送点击菜单按钮。 */
    void dispatch(MenuButton button);

    /**
     * 转发模态 UI 指针事件。{@code pointerId} 是 Android 指针 ID，{@code action} 是 {@link android.view.MotionEvent} 屏蔽动作，{@code x}/{@code y} 是视图像素坐标，视图尺寸为 {@code width}/{@code height}。
     */
    void onUiPointer(int action, int pointerId, float x, float y, float width, float height);
}
