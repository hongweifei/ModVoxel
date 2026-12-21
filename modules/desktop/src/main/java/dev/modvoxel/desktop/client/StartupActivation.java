package dev.modvoxel.desktop.client;

import java.util.Objects;

/**
 * 新窗口的有限启动激活策略。当窗口准备好显示时请求激活一次，并在第一个帧出现后确认一次：如果窗口仍然未聚焦，则再次显示/聚焦并请求用户注意。后续的帧永远不会重新请求焦点，因此用户自己的窗口开关永远不会被覆盖。
 */
final class StartupActivation {

    interface WindowOps {
        void show();

        void focus();

        void requestAttention();

        boolean isFocused();
    }

    private final WindowOps ops;
    private boolean startupRequested;
    private boolean presentationConfirmed;

    StartupActivation(WindowOps ops) {
        this.ops = Objects.requireNonNull(ops, "ops");
    }

    /** 显示窗口并请求焦点一次。 */
    void activate() {
        if (startupRequested) {
            return;
        }
        startupRequested = true;
        ops.show();
        ops.focus();
    }

    /**
     * 确认第一个帧已呈现。如果窗口仍然未获得焦点，则执行一次有界重新聚焦和注意请求；重复调用是无操作的。
     */
    void confirmPresented() {
        if (presentationConfirmed) {
            return;
        }
        presentationConfirmed = true;
        if (!startupRequested) {
            startupRequested = true;
            ops.show();
        }
        if (!ops.isFocused()) {
            ops.show();
            ops.focus();
            ops.requestAttention();
        }
    }
}
